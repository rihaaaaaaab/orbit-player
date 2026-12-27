package com.orbit.controller;

import com.orbit.audio.MediaAudioPlayer;
import com.orbit.dao.MySqlPlaylistDao;
import com.orbit.dao.MySqlUserDao;
import com.orbit.db.ConnectionProvider;
import com.orbit.lyrics.LyricsFinder;
import com.orbit.model.Playlist;
import com.orbit.model.Track;
import com.orbit.model.User;
import com.orbit.service.MusicSource;
import com.orbit.view.MainView;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Integration test of the playlist feature: the REAL controller, the REAL view (built on the
 * JavaFX thread) and the REAL MySQL DAO (database "orbit_test"). Only the music catalog is
 * fake. It starts the JavaFX toolkit by itself, so nobody has to click anything.
 *
 * <p>Skipped automatically when MySQL or a display is not available.
 */
class LibraryControllerTest {

    private static final String URL =
            "jdbc:mysql://localhost:3306/orbit_test?createDatabaseIfNotExist=true&connectTimeout=5000";

    private static ConnectionProvider connections;
    private static MySqlPlaylistDao dao;
    private static MySqlUserDao userDao;
    private static User user; // the logged-in user of every test
    private static MainView view;
    private static LibraryController controller;

    private static final Track SONG = Track.remote("42", "Test Song", "Test Band", null, "https://x/p.mp3", 200);

    @BeforeAll
    static void setUp() throws Exception {
        connections = () -> DriverManager.getConnection(URL, "root", "");
        try (Connection ignored = connections.getConnection()) {
            // MySQL is reachable
        } catch (SQLException e) {
            assumeTrue(false, "MySQL not reachable: " + e.getMessage());
        }
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // the toolkit is already running: fine
        } catch (UnsupportedOperationException noDisplay) {
            assumeTrue(false, "no display available for JavaFX");
        }

        dao = new MySqlPlaylistDao(connections);
        dao.init();
        userDao = new MySqlUserDao(connections);
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM app_user"); // cascades to playlists
        }
        user = userDao.create("tester", "Tester", "hash"); // one user for all tests (the controller keeps it)

        MusicSource fakeCatalog = new MusicSource() {
            @Override
            public List<Track> search(String query) {
                return List.of(SONG);
            }

            @Override
            public List<Track> topTracks() {
                return List.of(SONG);
            }

            @Override
            public Optional<Track> findById(String id) {
                return Optional.of(SONG);
            }
        };
        onFx(() -> {
            view = new MainView();
            PlayerController player = new PlayerController(new MediaAudioPlayer(), view, fakeCatalog,
                    new LyricsFinder((title, artist, duration) -> Optional.empty()));
            controller = new LibraryController(view, fakeCatalog, dao, user, player, () -> null);
            return null;
        });
    }

    @BeforeEach
    void emptyTables() throws Exception {
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM playlist_track");
            statement.executeUpdate("DELETE FROM playlist");
        }
        onFx(() -> {
            view.getLibraryPanel().showPlaylists(List.of(), -1); // clear the panel
            return null;
        });
    }

    @Test
    void startShowsTopTracksAndCreatesTheDefaultPlaylist() throws Exception {
        onFx(() -> {
            controller.start();
            return null;
        });
        waitUntil(() -> onFxQuietly(() -> view.getLibraryPanel().getSelectedPlaylist() != null));
        Playlist selected = onFx(() -> view.getLibraryPanel().getSelectedPlaylist());
        assertEquals("Favorites", selected.getName());
        assertEquals(1, dao.findAll(user.id()).size());
        assertTrue(onFx(() -> view.getLibraryPanel().hasSearchResults())); // the top tracks are listed
    }

    @Test
    void createAddReloadAndDeleteAPlaylistThroughTheController() throws Exception {
        // 1. create: stored in MySQL and selected in the panel
        onFx(() -> {
            controller.onCreatePlaylist("My Mix");
            return null;
        });
        waitUntil(() -> onFxQuietly(() -> view.getLibraryPanel().getSelectedPlaylist() != null));
        Playlist created = onFx(() -> view.getLibraryPanel().getSelectedPlaylist());
        assertEquals("My Mix", created.getName());
        assertEquals(1, dao.findAll(user.id()).size());

        // 2. add a track: it must appear in the database
        onFx(() -> {
            controller.onAddToPlaylist(created, SONG);
            return null;
        });
        waitUntil(() -> dao.findTracks(created.getId()).size() == 1);
        Track stored = dao.findTracks(created.getId()).get(0);
        assertEquals("42", stored.getId());
        assertEquals("Test Song", stored.getTitle());
        assertNull(stored.getPreviewUrl()); // the expiring link is not stored

        // 3. adding it a second time is refused (no duplicate row)
        onFx(() -> {
            controller.onAddToPlaylist(created, SONG);
            return null;
        });
        Thread.sleep(500);
        assertEquals(1, dao.findTracks(created.getId()).size());

        // 4. remove the track
        onFx(() -> {
            controller.onRemoveFromPlaylist(created, SONG);
            return null;
        });
        waitUntil(() -> dao.findTracks(created.getId()).isEmpty());

        // 5. delete the playlist: gone from MySQL and from the panel
        onFx(() -> {
            controller.onDeletePlaylist(created);
            return null;
        });
        waitUntil(() -> onFxQuietly(() -> view.getLibraryPanel().getSelectedPlaylist() == null));
        assertTrue(dao.findAll(user.id()).isEmpty());
    }

    @Test
    void addingWithoutAPlaylistWritesNothing() throws Exception {
        onFx(() -> {
            controller.onAddToPlaylist(null, SONG);
            return null;
        });
        Thread.sleep(300);
        assertTrue(dao.findAll(user.id()).isEmpty());
    }

    @Test
    void newPlaylistButtonOpensTheDialogAndCreatesThePlaylist() throws Exception {
        // A helper thread plays the user: it waits for the dialog, types a name and presses OK.
        Thread helper = new Thread(() -> {
            long end = System.currentTimeMillis() + 8000;
            while (System.currentTimeMillis() < end) {
                try {
                    boolean answered = onFx(() -> {
                        for (javafx.stage.Window window : javafx.stage.Window.getWindows()) {
                            if (!window.isShowing() || window.getScene() == null) {
                                continue;
                            }
                            javafx.scene.Node field = window.getScene().getRoot().lookup(".text-field");
                            if (field instanceof javafx.scene.control.TextField textField) {
                                textField.setText("Dialog Mix");
                                for (javafx.scene.Node n : window.getScene().getRoot().lookupAll(".button")) {
                                    if (n instanceof javafx.scene.control.Button b && b.isDefaultButton()) {
                                        b.fire();
                                        return true;
                                    }
                                }
                            }
                        }
                        return false;
                    });
                    if (answered) {
                        return;
                    }
                    Thread.sleep(100);
                } catch (Exception e) {
                    return;
                }
            }
        });
        helper.setDaemon(true);
        helper.start();

        onFx(() -> {
            for (javafx.scene.Node n : view.getLibraryPanel().lookupAll(".button")) {
                if (n instanceof javafx.scene.control.Button b && "+ New".equals(b.getText())) {
                    b.fire(); // opens the dialog and waits (showAndWait) until the helper answers
                }
            }
            return null;
        });

        waitUntil(() -> dao.findAll(user.id()).stream().anyMatch(p -> "Dialog Mix".equals(p.getName())));
    }

    @Test
    void renameAPlaylistThroughTheController() throws Exception {
        Playlist playlist = dao.create(user.id(), "Before");

        onFx(() -> {
            controller.onRenamePlaylist(playlist, "After");
            return null;
        });

        waitUntil(() -> dao.findAll(user.id()).stream().anyMatch(p -> "After".equals(p.getName())));
        assertEquals(1, dao.findAll(user.id()).size());
    }

    @Test
    void theHeartAddsAndRemovesTheSongInLikedSongs() throws Exception {
        onFx(() -> {
            controller.toggleLike(SONG);
            return null;
        });
        waitUntil(() -> dao.findAll(user.id()).stream().anyMatch(p -> "Liked Songs".equals(p.getName())));
        Playlist liked = dao.findAll(user.id()).get(0);
        waitUntil(() -> dao.findTracks(liked.getId()).size() == 1);

        onFx(() -> {
            controller.toggleLike(SONG); // second press = unlike
            return null;
        });
        waitUntil(() -> dao.findTracks(liked.getId()).isEmpty());
    }

    @Test
    void localSongsCannotBeLiked() throws Exception {
        onFx(() -> {
            controller.toggleLike(Track.local("Mine", "Me", null));
            return null;
        });
        Thread.sleep(300);
        assertTrue(dao.findAll(user.id()).isEmpty());
    }

    // ----- helpers -----

    /** Runs code on the JavaFX thread and waits for its result. */
    private static <T> T onFx(Callable<T> action) throws Exception {
        CompletableFuture<T> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                future.complete(action.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future.get(10, TimeUnit.SECONDS);
    }

    private static boolean onFxQuietly(Callable<Boolean> check) {
        try {
            return onFx(check);
        } catch (Exception e) {
            return false;
        }
    }

    /** Polls a condition for up to 8 seconds (background tasks finish "soon"). */
    private static void waitUntil(CheckedCondition condition) throws Exception {
        long end = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < end) {
            if (condition.isTrue()) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("condition not reached within 8 seconds");
    }

    @FunctionalInterface
    private interface CheckedCondition {
        boolean isTrue() throws Exception;
    }
}
