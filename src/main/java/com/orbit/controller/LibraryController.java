package com.orbit.controller;

import com.orbit.dao.PlaylistDao;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Playlist;
import com.orbit.model.Track;
import com.orbit.model.User;
import com.orbit.service.Background;
import com.orbit.service.MusicSource;
import com.orbit.service.TrackSearchService;
import com.orbit.view.LibraryActions;
import com.orbit.view.LibraryPanel;
import com.orbit.view.MainView;
import com.orbit.view.MiniPlayer;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Handles what the library panel asks for: searching online, managing playlists in MySQL,
 * opening a local file. It works for ONE logged-in {@link User}: every playlist it reads or
 * creates belongs to that user.
 *
 * <p><b>Patterns / concepts:</b>
 * <ul>
 *   <li><b>MVC Controller</b> implementing the view's {@link LibraryActions} interface.</li>
 *   <li><b>DAO</b> is used through the {@link PlaylistDao} interface: this class contains no SQL.</li>
 *   <li><b>Threads:</b> every database call and every search runs off the JavaFX thread
 *       ({@link Background} or the {@link TrackSearchService} {@code Service}).</li>
 *   <li><b>Graceful degradation:</b> if MySQL is not available, the error is shown in a message
 *       and the rest of the app (search, playback, lyrics) keeps working.</li>
 * </ul>
 */
public class LibraryController implements LibraryActions {

    private static final String DEFAULT_PLAYLIST = "Favorites";
    static final String LIKED_PLAYLIST = "Liked Songs"; // package-private: ProfileController counts the likes

    private final MainView view;
    private final MusicSource musicSource;
    private final LibraryPanel panel;
    private final PlaylistDao playlistDao;
    private final int userId;                 // whose playlists we show: every DAO call is scoped to it
    private final PlayerController playerController;
    private final Supplier<Path> fileChooser; // asks the user for an MP3; null if cancelled
    private final TrackSearchService searchService;

    public LibraryController(MainView view, MusicSource source, PlaylistDao playlistDao, User user,
                             PlayerController playerController, Supplier<Path> fileChooser) {
        this.view = view;
        this.musicSource = source;
        this.panel = view.getLibraryPanel();
        this.playlistDao = playlistDao;
        this.userId = user.id();
        this.playerController = playerController;
        this.fileChooser = fileChooser;

        this.searchService = new TrackSearchService(source);
        searchService.setOnSucceeded(e -> {
            List<Track> results = searchService.getValue();
            panel.showSearchResults(results);
            view.showMessage(results.isEmpty() ? "No result" : results.size() + " results (double-click to play)");
        });
        searchService.setOnFailed(e ->
                view.showMessage("Search failed: " + searchService.getException().getMessage()));

        panel.setActions(this);

        // The heart in the mini-player, and its state when the song changes.
        view.getMiniPlayer().setOnLike(() -> toggleLike(playerController.getCurrentTrack()));
        playerController.addOnTrackStarted(this::updateLikeState);
        playerController.setOnQueueChanged(panel::showQueue); // the Queue tab follows the real queue
    }

    /**
     * Fills the screen when the app opens: the current top tracks (so there is something to
     * play right away) and the playlists from MySQL (creating the tables and a default
     * "Favorites" playlist on the first run).
     */
    public void start() {
        Background.run(
                musicSource::topTracks,
                tracks -> {
                    panel.showSearchResults(tracks);
                    view.showMessage("Top tracks right now: double-click one to play it");
                },
                error -> view.showMessage("Could not load the top tracks: " + error.getMessage()));
        refreshPlaylists(-1, true);
        refreshLikedIds();
    }

    // ----- LibraryActions -----

    @Override
    public void onSearch(String query) {
        view.showMessage("Searching...");
        searchService.queryProperty().set(query);
        searchService.restart(); // cancels a running search, then starts a new one
    }

    @Override
    public void onTrackChosen(Track track, List<Track> context) {
        playerController.playFromList(track, context); // the list becomes the play queue
    }

    @Override
    public void onOpenFile() {
        Path file = fileChooser.get();
        if (file != null) {
            playerController.openLocal(file);
        }
    }

    @Override
    public void onAddToQueue(Track track, boolean playNext) {
        playerController.addToQueue(track, playNext);
    }

    @Override
    public void onQueueJump(Track track) {
        playerController.jumpTo(track);
    }

    @Override
    public void onQueueRemove(Track track) {
        playerController.removeFromQueue(track);
    }

    @Override
    public void onClearQueue() {
        playerController.clearQueue();
    }

    @Override
    public void onToggleLike(Track track) {
        toggleLike(track);
    }

    /** Shows a playlist chosen on the profile page: Playlists tab, that playlist selected. */
    public void openPlaylist(Playlist playlist) {
        panel.showPlaylistsTab();
        refreshPlaylists(playlist.getId(), false);
    }

    /** Called when "Liked Songs" was changed from outside the library (the profile page). */
    public void onLikesChanged() {
        updateLikeState(playerController.getCurrentTrack());
        refreshLikedIds();
        refreshPlaylists(-1, false);
    }

    @Override
    public void onAddToPlaylist(Playlist playlist, Track track) {
        if (playlist == null) {
            view.showMessage("Choose or create a playlist first");
            return;
        }
        if (track == null) {
            view.showMessage("Select a track in the list first");
            return;
        }
        Background.run(
                () -> {
                    playlistDao.addTrack(playlist.getId(), track);
                    return null; // Callable must return something
                },
                done -> view.showMessage("Added to \"" + playlist.getName() + "\""),
                error -> view.showMessage(error.getMessage()));
    }

    @Override
    public void onRemoveFromPlaylist(Playlist playlist, Track track) {
        if (playlist == null || track == null) {
            view.showMessage("Select a track to remove");
            return;
        }
        Background.run(
                () -> {
                    playlistDao.removeTrack(playlist.getId(), track.getId());
                    return playlistDao.findTracks(playlist.getId());
                },
                panel::showPlaylistTracks,
                error -> view.showMessage(error.getMessage()));
    }

    @Override
    public void onPlaylistSelected(Playlist playlist) {
        Background.run(
                () -> playlistDao.findTracks(playlist.getId()),
                panel::showPlaylistTracks,
                error -> view.showMessage(error.getMessage()));
    }

    @Override
    public void onRenamePlaylist(Playlist playlist, String newName) {
        Background.run(
                () -> {
                    playlistDao.rename(playlist.getId(), newName);
                    return null;
                },
                done -> refreshPlaylists(playlist.getId(), false),
                error -> view.showMessage(error.getMessage()));
    }

    @Override
    public void onCreatePlaylist(String name) {
        Background.run(
                () -> playlistDao.create(userId, name),
                created -> refreshPlaylists(created.getId(), false),
                error -> view.showMessage(error.getMessage()));
    }

    @Override
    public void onDeletePlaylist(Playlist playlist) {
        Background.run(
                () -> {
                    playlistDao.delete(playlist.getId());
                    return null;
                },
                done -> refreshPlaylists(-1, false),
                error -> view.showMessage(error.getMessage()));
    }

    // ----- Likes (the heart): a special playlist called "Liked Songs" -----

    /** Adds the song to "Liked Songs", or removes it if it is already there. */
    public void toggleLike(Track track) {
        if (track == null || !track.isRemote()) {
            view.showMessage("Play an online song to like it");
            return;
        }
        Background.run(
                () -> {
                    Playlist liked = findLikedPlaylist().orElse(null);
                    if (liked == null) {
                        liked = playlistDao.create(userId, LIKED_PLAYLIST);
                    }
                    boolean alreadyLiked = containsTrack(playlistDao.findTracks(liked.getId()), track);
                    if (alreadyLiked) {
                        playlistDao.removeTrack(liked.getId(), track.getId());
                    } else {
                        playlistDao.addTrack(liked.getId(), track);
                    }
                    return !alreadyLiked;
                },
                nowLiked -> {
                    miniPlayer().showLiked(nowLiked);
                    refreshLikedIds(); // the hearts in the list rows
                    view.showMessage(nowLiked ? "Added to Liked Songs" : "Removed from Liked Songs");
                    refreshPlaylists(-1, false); // "Liked Songs" may be new, and its content changed
                },
                error -> view.showMessage(error.getMessage()));
    }

    /** Updates the heart when a new song starts (asks the database in the background). */
    private void updateLikeState(Track track) {
        if (track == null || !track.isRemote()) {
            miniPlayer().showLiked(false);
            return;
        }
        Background.run(
                () -> findLikedPlaylist().isPresent()
                        && containsTrack(playlistDao.findTracks(findLikedPlaylist().get().getId()), track),
                liked -> {
                    if (track.equals(playerController.getCurrentTrack())) { // still the same song?
                        miniPlayer().showLiked(liked);
                    }
                },
                error -> miniPlayer().showLiked(false)); // no database: just show an empty heart
    }

    /** Loads the ids of the liked songs in the background and gives them to the panel (filled hearts). */
    private void refreshLikedIds() {
        Background.run(
                () -> {
                    Optional<Playlist> liked = findLikedPlaylist();
                    Set<String> ids = new HashSet<>();
                    if (liked.isPresent()) {
                        for (Track track : playlistDao.findTracks(liked.get().getId())) {
                            ids.add(track.getId());
                        }
                    }
                    return ids;
                },
                panel::setLikedIds,
                error -> panel.setLikedIds(Set.of())); // no database: just empty hearts
    }

    private Optional<Playlist> findLikedPlaylist() throws DataAccessException {
        return playlistDao.findAll(userId).stream()
                .filter(playlist -> LIKED_PLAYLIST.equals(playlist.getName()))
                .findFirst();
    }

    private static boolean containsTrack(List<Track> tracks, Track wanted) {
        return tracks.stream().anyMatch(track -> track.getId().equals(wanted.getId()));
    }

    private MiniPlayer miniPlayer() {
        return view.getMiniPlayer();
    }

    // ----- Helpers -----

    private void refreshPlaylists(int selectId, boolean initDatabase) {
        Background.run(
                () -> {
                    if (initDatabase) {
                        playlistDao.init(); // CREATE TABLE IF NOT EXISTS ...
                        if (playlistDao.findAll(userId).isEmpty()) {
                            playlistDao.create(userId, DEFAULT_PLAYLIST); // first run: start with one playlist
                        }
                    }
                    return playlistDao.findAll(userId);
                },
                playlists -> {
                    // At startup, select the first playlist so its content is visible at once.
                    int toSelect = selectId < 0 && initDatabase && !playlists.isEmpty()
                            ? playlists.get(0).getId()
                            : selectId;
                    panel.showPlaylists(playlists, toSelect);
                    Playlist selected = panel.getSelectedPlaylist();
                    if (selected != null) {
                        onPlaylistSelected(selected);
                    } else {
                        panel.showPlaylistTracks(List.of());
                    }
                },
                error -> view.showMessage("Playlists unavailable (is MySQL running? see config.properties): "
                        + error.getMessage()));
    }
}
