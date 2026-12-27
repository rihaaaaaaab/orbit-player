package com.orbit.dao;

import com.orbit.db.ConnectionProvider;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.ListeningStats;
import com.orbit.model.ListeningStats.ArtistPlays;
import com.orbit.model.ListeningStats.SongPlays;
import com.orbit.model.Track;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link HistoryDao} on MySQL. Shows SQL aggregation from JDBC: {@code COUNT}, {@code GROUP BY},
 * {@code ORDER BY ... DESC}, {@code LIMIT}, all with {@link PreparedStatement} parameters.
 */
public class MySqlHistoryDao implements HistoryDao {

    private final ConnectionProvider connections;

    public MySqlHistoryDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public void init() throws DataAccessException {
        Database.initSchema(connections);
    }

    @Override
    public void record(int userId, Track track) throws DataAccessException {
        if (!track.isRemote()) {
            return; // local files have no id: they are not part of the history
        }
        String sql = "INSERT INTO play_history (user_id, track_id, title, artist, cover_url, duration_seconds) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, track.getId());
            statement.setString(3, track.getTitle());
            statement.setString(4, track.getArtist());
            statement.setString(5, track.getCoverUrl());
            statement.setInt(6, track.getDurationSeconds());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the play: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Track> findRecent(int userId, int limit) throws DataAccessException {
        // One row per song: group the plays of a song, order the songs by their latest play (highest id).
        String sql = "SELECT track_id, title, artist, cover_url, duration_seconds FROM play_history "
                + "WHERE user_id = ? GROUP BY track_id, title, artist, cover_url, duration_seconds "
                + "ORDER BY MAX(id) DESC LIMIT ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, limit);
            try (ResultSet rows = statement.executeQuery()) {
                List<Track> tracks = new ArrayList<>();
                while (rows.next()) {
                    tracks.add(Track.remote(rows.getString("track_id"), rows.getString("title"),
                            rows.getString("artist"), rows.getString("cover_url"), null,
                            rows.getInt("duration_seconds")));
                }
                return tracks;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the history: " + e.getMessage(), e);
        }
    }

    @Override
    public ListeningStats stats(int userId, int top) throws DataAccessException {
        try (Connection connection = connections.getConnection()) {
            int plays = 0;
            int different = 0;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COUNT(*) AS plays, COUNT(DISTINCT track_id) AS songs FROM play_history WHERE user_id = ?")) {
                statement.setInt(1, userId);
                try (ResultSet row = statement.executeQuery()) {
                    if (row.next()) {
                        plays = row.getInt("plays");
                        different = row.getInt("songs");
                    }
                }
            }
            List<ArtistPlays> artists = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT artist, COUNT(*) AS plays FROM play_history WHERE user_id = ? "
                            + "GROUP BY artist ORDER BY plays DESC, artist LIMIT ?")) {
                statement.setInt(1, userId);
                statement.setInt(2, top);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        artists.add(new ArtistPlays(rows.getString("artist"), rows.getInt("plays")));
                    }
                }
            }
            List<SongPlays> songs = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT title, artist, COUNT(*) AS plays FROM play_history WHERE user_id = ? "
                            + "GROUP BY track_id, title, artist ORDER BY plays DESC, title LIMIT ?")) {
                statement.setInt(1, userId);
                statement.setInt(2, top);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        songs.add(new SongPlays(rows.getString("title"), rows.getString("artist"), rows.getInt("plays")));
                    }
                }
            }
            return new ListeningStats(plays, different, artists, songs);
        } catch (SQLException e) {
            throw new DataAccessException("Could not compute the statistics: " + e.getMessage(), e);
        }
    }
}
