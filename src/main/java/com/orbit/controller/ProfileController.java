package com.orbit.controller;

import com.orbit.auth.AuthService;
import com.orbit.dao.HistoryDao;
import com.orbit.dao.PlaylistDao;
import com.orbit.dao.UserDao;
import com.orbit.exception.AuthException;
import com.orbit.model.Playlist;
import com.orbit.model.ProfileData;
import com.orbit.model.SearchType;
import com.orbit.model.Track;
import com.orbit.model.Theme;
import com.orbit.model.User;
import com.orbit.model.UserSettings;
import com.orbit.service.AvatarImages;
import com.orbit.service.Background;
import com.orbit.view.MainView;
import com.orbit.view.ProfileActions;
import com.orbit.view.ProfilePanel;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Handles the profile page of the logged-in user: edit the name, change the password, show and
 * remove liked songs, open playlists, follow and unfollow artists, log out, delete the account.
 *
 * <p><b>Patterns / concepts:</b> MVC Controller implementing {@link ProfileActions}; all database
 * work goes through {@link Background}; going back to the login screen is a
 * {@link Runnable} given by {@code App}; searching an artist or opening a playlist goes through
 * the {@link LibraryController}, which owns the library panel.
 */
public class ProfileController implements ProfileActions {

    private final MainView view;
    private final ProfilePanel panel;
    private final AuthService auth;
    private final UserDao userDao;
    private final PlaylistDao playlistDao;
    private final HistoryDao historyDao;
    private final PlayerController playerController;
    private final LibraryController library; // to search an artist, open a playlist, refresh the hearts
    private final Runnable onLogout;
    private UserSettings settings = UserSettings.DEFAULT; // theme + visualizer look of this user
    private User user; // not final: a new object replaces it when the display name changes

    public ProfileController(MainView view, User user, AuthService auth, UserDao userDao, PlaylistDao playlistDao,
                             HistoryDao historyDao, PlayerController playerController, LibraryController library, Runnable onLogout) {
        this.view = view;
        this.panel = view.getProfilePanel();
        this.user = user;
        this.auth = auth;
        this.userDao = userDao;
        this.playlistDao = playlistDao;
        this.historyDao = historyDao;
        this.playerController = playerController;
        this.library = library;
        this.onLogout = onLogout;

        panel.setActions(this);
        view.setOnOpenProfile(this::open);
        playerController.addOnTrackStarted(this::recordPlay); // Observer: every started song goes in the history
        view.showUser(user.displayName(), null); // the picture arrives in start()
        view.setOnVisualizerChanged(name -> {
            settings = settings.withVisualizer(name);
            saveSettings();
        });
    }

    /** Loads the saved theme, visualizer look and picture and applies them (call once, after building). */
    public void start() {
        Background.run(
                () -> new Object[]{userDao.findSettings(user.id()), userDao.findAvatar(user.id()).orElse(null)},
                loaded -> {
                    settings = (UserSettings) loaded[0];
                    view.applyTheme(settings.theme());
                    view.showVisualizer(settings.visualizerName());
                    view.showUser(user.displayName(), (byte[]) loaded[1]);
                },
                error -> { }); // no database: keep the default look
    }

    private void saveSettings() {
        UserSettings toSave = settings;
        Background.run(
                () -> {
                    userDao.updateSettings(user.id(), toSave);
                    return null;
                },
                done -> { },
                this::showError);
    }

    private void open() {
        panel.showPanel();
        refresh();
    }

    /** Reloads everything the page shows (playlists and liked songs can change at any time). */
    private void refresh() {
        Background.run(
                () -> {
                    List<Playlist> all = playlistDao.findAll(user.id());
                    Optional<Playlist> liked = findLiked(all);
                    List<Track> likedSongs = liked.isPresent()
                            ? playlistDao.findTracks(liked.get().getId())
                            : List.of();
                    // "Liked Songs" has its own section, so it is not repeated among the playlists.
                    List<Playlist> others = all.stream()
                            .filter(playlist -> !LibraryController.LIKED_PLAYLIST.equals(playlist.getName()))
                            .toList();
                    return new ProfileData(likedSongs, historyDao.findRecent(user.id(), 8), others,
                            userDao.findLikedArtists(user.id()), historyDao.stats(user.id(), 5),
                            userDao.findAvatar(user.id()).orElse(null));
                },
                data -> {
                    view.showUser(user.displayName(), data.avatar()); // the small avatar in the corner
                    panel.showProfile(user, data);
                },
                error -> panel.showStatus(error.getMessage()));
    }

    /** Saves one play in the background. A failure is ignored: the history is not worth interrupting the music. */
    private void recordPlay(Track track) {
        if (!track.isRemote()) {
            return;
        }
        Background.run(
                () -> {
                    historyDao.record(user.id(), track);
                    return null;
                },
                done -> { },
                error -> { });
    }

    private static Optional<Playlist> findLiked(List<Playlist> playlists) {
        return playlists.stream()
                .filter(playlist -> LibraryController.LIKED_PLAYLIST.equals(playlist.getName()))
                .findFirst();
    }

    // ----- ProfileActions -----

    @Override
    public void onSaveProfile(String displayName, Path newPhoto, boolean removePhoto) {
        Background.run(
                () -> {
                    User updated = user;
                    if (!displayName.equals(user.displayName())) {
                        updated = auth.changeDisplayName(user, displayName);
                    }
                    if (newPhoto != null) {
                        // Crop to a square and shrink to 256 px before storing (see AvatarImages).
                        userDao.updateAvatar(user.id(), AvatarImages.toSquarePng(newPhoto, 256));
                    } else if (removePhoto) {
                        userDao.updateAvatar(user.id(), null);
                    }
                    return updated;
                },
                updated -> {
                    user = updated;
                    refresh(); // redraws the header, the picture and the corner avatar
                    panel.showStatus("Profile saved");
                },
                this::showError);
    }

    @Override
    public void onChangePassword(String oldPassword, String newPassword) {
        Background.run(
                () -> {
                    auth.changePassword(user, oldPassword, newPassword);
                    return null;
                },
                done -> panel.showStatus("Password changed"),
                this::showError);
    }

    @Override
    public void onFollowCurrentArtist() {
        Track current = playerController.getCurrentTrack();
        if (current == null || current.getArtist() == null || current.getArtist().isBlank()) {
            panel.showStatus("Play a song first: its artist is the one you will follow");
            return;
        }
        String artist = current.getArtist().strip();
        Background.run(
                () -> {
                    userDao.likeArtist(user.id(), artist);
                    return null;
                },
                done -> {
                    panel.showStatus("You now follow " + artist);
                    refresh();
                },
                this::showError);
    }

    @Override
    public void onUnfollowArtist(String artistName) {
        Background.run(
                () -> {
                    userDao.unlikeArtist(user.id(), artistName);
                    return null;
                },
                done -> {
                    panel.showStatus("You no longer follow " + artistName);
                    refresh();
                },
                this::showError);
    }

    @Override
    public void onOpenArtist(String artistName) {
        library.onSearch(SearchType.ARTIST.toQuery(artistName)); // only this artist's songs
    }

    @Override
    public void onPlayLikedSong(Track track, List<Track> context) {
        playerController.playFromList(track, context); // the liked songs become the queue
    }

    @Override
    public void onPlayRecent(Track track, List<Track> context) {
        playerController.playFromList(track, context); // the "recently played" row becomes the queue
    }

    @Override
    public void onUnlikeSong(Track track) {
        Background.run(
                () -> {
                    Optional<Playlist> liked = findLiked(playlistDao.findAll(user.id()));
                    if (liked.isPresent()) {
                        playlistDao.removeTrack(liked.get().getId(), track.getId());
                    }
                    return null;
                },
                done -> {
                    refresh();
                    library.onLikesChanged(); // hearts in the library and in the mini-player
                    panel.showStatus("Removed from Liked Songs");
                },
                this::showError);
    }

    @Override
    public void onOpenPlaylist(Playlist playlist) {
        library.openPlaylist(playlist);
    }

    @Override
    public void onChangeTheme(Theme theme) {
        settings = settings.withTheme(theme);
        view.applyTheme(theme);
        saveSettings();
        panel.showStatus("Theme: " + theme.label());
    }

    @Override
    public void onLogout() {
        onLogout.run();
    }

    @Override
    public void onDeleteAccount(String password) {
        Background.run(
                () -> {
                    auth.deleteAccount(user, password);
                    return null;
                },
                done -> onLogout.run(), // the account is gone: back to the login screen
                this::showError);
    }

    private void showError(Throwable error) {
        // An AuthException message ("Wrong password") is meant for the user; the others too (DAO messages).
        panel.showStatus(error instanceof AuthException ? error.getMessage() : "Error: " + error.getMessage());
    }
}
