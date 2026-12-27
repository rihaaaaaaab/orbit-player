package com.orbit.view;

import com.orbit.model.Playlist;
import com.orbit.model.Track;

import java.util.List;

/**
 * Everything the library panel can ask the application to do.
 *
 * <p><b>Pattern:</b> MVC. The view defines this interface; the controller implements it.
 * The view never knows about Deezer, MySQL or the player: it just says "the user wants this".
 *
 * <p><b>Java concept:</b> {@code default} methods that do nothing. A class implementing the
 * interface only overrides what it needs, and the panel can start with a harmless
 * "empty" implementation instead of a {@code null} (which would need checks everywhere).
 */
public interface LibraryActions {

    default void onSearch(String query) {
    }

    /**
     * The user double-clicked a track.
     * @param context the tracks of the list it was in: they become the play queue
     */
    default void onTrackChosen(Track track, List<Track> context) {
    }

    default void onAddToPlaylist(Playlist playlist, Track track) {
    }

    default void onRemoveFromPlaylist(Playlist playlist, Track track) {
    }

    default void onPlaylistSelected(Playlist playlist) {
    }

    default void onRenamePlaylist(Playlist playlist, String newName) {
    }

    default void onCreatePlaylist(String name) {
    }

    default void onDeletePlaylist(Playlist playlist) {
    }

    default void onOpenFile() {
    }

    /** "Add to queue" (end of the queue) or "Play next" (right after the current song). */
    default void onAddToQueue(Track track, boolean playNext) {
    }

    /** The user double-clicked a song in the Queue tab. */
    default void onQueueJump(Track track) {
    }

    default void onQueueRemove(Track track) {
    }

    default void onClearQueue() {
    }

    /** The user pressed the heart next to a song in the list. */
    default void onToggleLike(Track track) {
    }
}
