package com.orbit.dao;

import com.orbit.db.ConnectionProvider;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Playlist;
import com.orbit.model.Track;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Integration test: talks to a REAL MySQL server, in a separate database ("orbit_test"),
 * so your own playlists are never touched.
 *
 * <p>It needs a {@code config.properties} file (see config.example.properties). Without it,
 * or if MySQL is not running, every test is <b>skipped</b> (not failed): that is what
 * {@code assumeTrue} does.
 */
class MySqlPlaylistDaoTest {

    private static ConnectionProvider connections;
    private static MySqlPlaylistDao dao;
    private static MySqlUserDao userDao;
    private static int userId; // the owner of the playlists used in each test

    @BeforeAll
    static void connectToTestDatabase() throws Exception {
        // Same defaults as Database: MySQL on localhost, user root, empty password.
        // A config.properties file (if present) overrides them.
        Properties config = new Properties();
        Path file = Path.of("config.properties");
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                config.load(reader);
            } catch (IOException e) {
                assumeTrue(false, "cannot read config.properties");
            }
        }
        String url = config.getProperty("test.db.url",
                "jdbc:mysql://localhost:3306/orbit_test?createDatabaseIfNotExist=true&connectTimeout=5000");
        String user = config.getProperty("db.user", "root");
        String password = config.getProperty("db.password", "");

        try (Connection ignored = DriverManager.getConnection(url, user, password)) {
            // the connection works
        } catch (SQLException e) {
            assumeTrue(false, "MySQL not reachable: " + e.getMessage());
        }
        connections = () -> DriverManager.getConnection(url, user, password);
        dao = new MySqlPlaylistDao(connections);
        userDao = new MySqlUserDao(connections);
        Database.initSchema(connections);
    }

    @BeforeEach
    void emptyTablesAndCreateOwner() throws Exception {
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM playlist_track");
            statement.executeUpdate("DELETE FROM playlist");
            statement.executeUpdate("DELETE FROM app_user");
        }
        userId = userDao.create("owner", "Owner", "hash").id();
    }

    private static Track track(String id, String title) {
        return Track.remote(id, title, "Artist", "https://img/" + id + ".jpg", "https://p/" + id, 180);
    }

    @Test
    void createdPlaylistsAreListedByName() throws Exception {
        dao.create(userId, "Zen");
        dao.create(userId, "Abba");

        List<Playlist> all = dao.findAll(userId);

        assertEquals(List.of("Abba", "Zen"), all.stream().map(Playlist::getName).toList());
    }

    @Test
    void duplicatePlaylistNameIsRejected() throws Exception {
        dao.create(userId, "Same");
        assertThrows(DataAccessException.class, () -> dao.create(userId, "Same"));
    }

    @Test
    void tracksComeBackInTheOrderTheyWereAdded() throws Exception {
        Playlist playlist = dao.create(userId, "Mix");
        dao.addTrack(playlist.getId(), track("2", "Second added first"));
        dao.addTrack(playlist.getId(), track("1", "First added second"));

        List<Track> tracks = dao.findTracks(playlist.getId());

        assertEquals(List.of("2", "1"), tracks.stream().map(Track::getId).toList());
        assertEquals("Artist", tracks.get(0).getArtist());
        assertEquals(180, tracks.get(0).getDurationSeconds());
    }

    @Test
    void sameTrackTwiceInAPlaylistIsRejected() throws Exception {
        Playlist playlist = dao.create(userId, "Mix");
        dao.addTrack(playlist.getId(), track("1", "A"));
        assertThrows(DataAccessException.class, () -> dao.addTrack(playlist.getId(), track("1", "A")));
    }

    @Test
    void removedTrackDisappears() throws Exception {
        Playlist playlist = dao.create(userId, "Mix");
        dao.addTrack(playlist.getId(), track("1", "A"));
        dao.addTrack(playlist.getId(), track("2", "B"));

        dao.removeTrack(playlist.getId(), "1");

        assertEquals(List.of("2"), dao.findTracks(playlist.getId()).stream().map(Track::getId).toList());
    }

    @Test
    void deletingAPlaylistDeletesItsTracks() throws Exception {
        Playlist playlist = dao.create(userId, "Temp");
        dao.addTrack(playlist.getId(), track("1", "A"));

        dao.delete(playlist.getId());

        assertTrue(dao.findAll(userId).isEmpty());
        assertTrue(dao.findTracks(playlist.getId()).isEmpty());
    }

    @Test
    void renamedPlaylistKeepsItsTracks() throws Exception {
        Playlist playlist = dao.create(userId, "Old name");
        dao.addTrack(playlist.getId(), track("1", "A"));

        dao.rename(playlist.getId(), "New name");

        assertEquals(List.of("New name"), dao.findAll(userId).stream().map(Playlist::getName).toList());
        assertEquals(1, dao.findTracks(playlist.getId()).size());
    }

    @Test
    void renamingToAnExistingNameIsRejected() throws Exception {
        dao.create(userId, "First");
        Playlist second = dao.create(userId, "Second");
        assertThrows(DataAccessException.class, () -> dao.rename(second.getId(), "First"));
    }

    @Test
    void localTracksCannotBeStored() throws Exception {
        Playlist playlist = dao.create(userId, "Mix");
        assertThrows(DataAccessException.class,
                () -> dao.addTrack(playlist.getId(), Track.local("Local", "Me", null)));
    }

    @Test
    void eachUserOnlySeesOwnPlaylistsAndMaySharePlaylistNames() throws Exception {
        int otherUser = userDao.create("other", "Other", "hash").id();
        dao.create(userId, "Gym");
        dao.create(otherUser, "Gym"); // same name, different owner: allowed

        assertEquals(1, dao.findAll(userId).size());
        assertEquals(1, dao.findAll(otherUser).size());
        assertNotEquals(dao.findAll(userId).get(0).getId(), dao.findAll(otherUser).get(0).getId());
    }

    @Test
    void deletingAnAccountDeletesItsPlaylists() throws Exception {
        Playlist playlist = dao.create(userId, "Mine");
        dao.addTrack(playlist.getId(), track("1", "A"));

        userDao.delete(userId);

        assertTrue(dao.findAll(userId).isEmpty());
        assertTrue(dao.findTracks(playlist.getId()).isEmpty());
    }
}
