package com.orbit.dao;

import com.orbit.exception.DataAccessException;
import com.orbit.model.Playlist;
import com.orbit.model.Track;

import java.util.List;

/**
 * Everything the app can do with stored playlists.
 *
 * <p><b>Pattern:</b> DAO (Data Access Object). The rest of the application talks to this
 * interface and never sees SQL or JDBC. If we moved to another database, only the
 * implementing class would change.
 */
public interface PlaylistDao {

    /** Prepares the storage (creates the tables if needed). */
    void init() throws DataAccessException;

    /**
     * Creates a playlist owned by this user.
     * @throws DataAccessException if this user already has a playlist with this name
     */
    Playlist create(int userId, String name) throws DataAccessException;

    /** Renames a playlist (the "U" of CRUD). @throws DataAccessException if the user already has a playlist with the new name */
    void rename(int playlistId, String newName) throws DataAccessException;

    /** @return the playlists of this user only, sorted by name */
    List<Playlist> findAll(int userId) throws DataAccessException;

    /** @return the tracks of a playlist in the order they were added */
    List<Track> findTracks(int playlistId) throws DataAccessException;

    /** @throws DataAccessException if the track is already in the playlist */
    void addTrack(int playlistId, Track track) throws DataAccessException;

    void removeTrack(int playlistId, String trackId) throws DataAccessException;

    /** Deletes the playlist and (by cascade) its tracks. */
    void delete(int playlistId) throws DataAccessException;
}
