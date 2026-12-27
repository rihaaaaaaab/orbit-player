package com.orbit.dao;

import com.orbit.db.ConnectionProvider;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Playlist;
import com.orbit.model.Track;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link PlaylistDao} implemented with plain JDBC on MySQL.
 *
 * <p><b>Java / JDBC concepts:</b>
 * <ul>
 *   <li>{@link PreparedStatement} with {@code ?} parameters: the values are sent
 *       separately from the SQL text, which prevents SQL injection.</li>
 *   <li><b>try-with-resources:</b> the Connection, Statement and ResultSet are closed
 *       automatically, even when an exception happens.</li>
 *   <li><b>Exception translation:</b> every {@link SQLException} becomes a
 *       {@link DataAccessException} with a readable message.</li>
 * </ul>
 */
public class MySqlPlaylistDao implements PlaylistDao {

    private final ConnectionProvider connections;

    public MySqlPlaylistDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    @Override
    public void init() throws DataAccessException {
        Database.initSchema(connections);
    }

    @Override
    public Playlist create(int userId, String name) throws DataAccessException {
        String sql = "INSERT INTO playlist (user_id, name) VALUES (?, ?)";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setString(2, name);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return new Playlist(keys.getInt(1), name);
            }
        } catch (SQLIntegrityConstraintViolationException e) { // must come before SQLException
            throw new DataAccessException("A playlist named \"" + name + "\" already exists", e);
        } catch (SQLException e) {
            throw new DataAccessException("Could not create the playlist: " + e.getMessage(), e);
        }
    }

    @Override
    public void rename(int playlistId, String newName) throws DataAccessException {
        String sql = "UPDATE playlist SET name = ? WHERE id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newName);
            statement.setInt(2, playlistId);
            statement.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new DataAccessException("A playlist named \"" + newName + "\" already exists", e);
        } catch (SQLException e) {
            throw new DataAccessException("Could not rename the playlist: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Playlist> findAll(int userId) throws DataAccessException {
        String sql = "SELECT id, name FROM playlist WHERE user_id = ? ORDER BY name";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                List<Playlist> playlists = new ArrayList<>();
                while (rows.next()) {
                    playlists.add(new Playlist(rows.getInt("id"), rows.getString("name")));
                }
                return playlists;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the playlists: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Track> findTracks(int playlistId) throws DataAccessException {
        String sql = "SELECT track_id, title, artist, cover_url, duration_seconds "
                + "FROM playlist_track WHERE playlist_id = ? ORDER BY sort_order";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, playlistId);
            try (ResultSet rows = statement.executeQuery()) {
                List<Track> tracks = new ArrayList<>();
                while (rows.next()) {
                    // previewUrl = null: the link expired long ago, the player asks for a fresh one
                    tracks.add(Track.remote(rows.getString("track_id"), rows.getString("title"),
                            rows.getString("artist"), rows.getString("cover_url"), null,
                            rows.getInt("duration_seconds")));
                }
                return tracks;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the playlist: " + e.getMessage(), e);
        }
    }

    @Override
    public void addTrack(int playlistId, Track track) throws DataAccessException {
        if (!track.isRemote()) {
            throw new DataAccessException("Only online tracks can be added to a playlist");
        }
        // sort_order = (highest order in this playlist) + 1, computed by MySQL itself
        String sql = "INSERT INTO playlist_track "
                + "(playlist_id, track_id, title, artist, cover_url, duration_seconds, sort_order) "
                + "SELECT ?, ?, ?, ?, ?, ?, COALESCE(MAX(sort_order), 0) + 1 "
                + "FROM playlist_track WHERE playlist_id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, playlistId);
            statement.setString(2, track.getId());
            statement.setString(3, track.getTitle());
            statement.setString(4, track.getArtist());
            statement.setString(5, track.getCoverUrl());
            statement.setInt(6, track.getDurationSeconds());
            statement.setInt(7, playlistId);
            statement.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new DataAccessException("This track is already in the playlist", e);
        } catch (SQLException e) {
            throw new DataAccessException("Could not add the track: " + e.getMessage(), e);
        }
    }

    @Override
    public void removeTrack(int playlistId, String trackId) throws DataAccessException {
        String sql = "DELETE FROM playlist_track WHERE playlist_id = ? AND track_id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, playlistId);
            statement.setString(2, trackId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not remove the track: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(int playlistId) throws DataAccessException {
        String sql = "DELETE FROM playlist WHERE id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, playlistId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete the playlist: " + e.getMessage(), e);
        }
    }
}
