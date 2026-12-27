package com.orbit.view;

import com.orbit.model.Playlist;
import com.orbit.model.Track;

import java.util.List;

/**
 * What the profile page can ask the application to do.
 *
 * <p><b>Pattern:</b> MVC, same idea as {@link LibraryActions} and {@link LoginActions}.
 * Passwords are passed as plain text for the time of the call only: the controller gives them
 * to {@code AuthService}, which hashes or compares them. They are never stored or logged.
 */
public interface ProfileActions {

    /**
     * The user pressed Save in the Edit profile window.
     * @param newPhoto    the picture file chosen, or null if unchanged
     * @param removePhoto true to go back to the colored initial
     */
    default void onSaveProfile(String displayName, java.nio.file.Path newPhoto, boolean removePhoto) {
    }

    default void onChangePassword(String oldPassword, String newPassword) {
    }

    /** Follow the artist of the song that is playing now. */
    default void onFollowCurrentArtist() {
    }

    default void onUnfollowArtist(String artistName) {
    }

    /** The user clicked a followed artist: search their songs. */
    default void onOpenArtist(String artistName) {
    }

    /** The user double-clicked a liked song: play it, and the liked songs become the queue. */
    default void onPlayLikedSong(Track track, List<Track> context) {
    }

    /** The user clicked a song of "Recently played": play it. */
    default void onPlayRecent(Track track, List<Track> context) {
    }

    /** The user pressed the heart of a liked song to remove it from "Liked Songs". */
    default void onUnlikeSong(Track track) {
    }

    /** The user clicked a playlist card: show it in the library panel. */
    default void onOpenPlaylist(Playlist playlist) {
    }

    /** The user picked an accent color in the "..." menu. */
    default void onChangeTheme(com.orbit.model.Theme theme) {
    }

    default void onLogout() {
    }

    default void onDeleteAccount(String password) {
    }
}
