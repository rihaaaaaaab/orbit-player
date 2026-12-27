package com.orbit.dao;

import com.orbit.db.ConnectionProvider;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Theme;
import com.orbit.model.User;
import com.orbit.model.UserSettings;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * {@link UserDao} implemented with plain JDBC on MySQL (same style as {@link MySqlPlaylistDao}).
 *
 * <p><b>Java / JDBC concepts:</b> {@link PreparedStatement} only (so a email like
 * {@code ' OR 1=1 --} is just text, never SQL), try-with-resources, and translation of
 * {@link SQLException} into {@link DataAccessException}. A duplicate email or artist is
 * detected through {@link SQLIntegrityConstraintViolationException}, which MySQL throws when a
 * UNIQUE / PRIMARY KEY rule is broken.
 */
public class MySqlUserDao implements UserDao {

    private final ConnectionProvider connections;

    public MySqlUserDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    @Override
    public void init() throws DataAccessException {
        Database.initSchema(connections);
    }

    @Override
    public User create(String email, String displayName, String passwordHash) throws DataAccessException {
        String insert = "INSERT INTO app_user (email, display_name, password_hash) VALUES (?, ?, ?)";
        // Playlists created before accounts existed have no owner. The very first account
        // adopts them, so nobody loses their playlists when this feature is installed.
        String adoptOrphans = "UPDATE playlist SET user_id = ? WHERE user_id IS NULL "
                + "AND (SELECT COUNT(*) FROM app_user) = 1";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, email);
            statement.setString(2, displayName);
            statement.setString(3, passwordHash);
            statement.executeUpdate();
            int id;
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                id = keys.getInt(1);
            }
            try (PreparedStatement adopt = connection.prepareStatement(adoptOrphans)) {
                adopt.setInt(1, id);
                adopt.executeUpdate();
            }
            return new User(id, email, displayName);
        } catch (SQLIntegrityConstraintViolationException e) { // must come before SQLException
            throw new DataAccessException("An account with the email \"" + email + "\" already exists", e);
        } catch (SQLException e) {
            throw new DataAccessException("Could not create the account: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Account> findByEmail(String email) throws DataAccessException {
        String sql = "SELECT id, email, display_name, password_hash FROM app_user WHERE email = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                User user = new User(row.getInt("id"), row.getString("email"), row.getString("display_name"));
                return Optional.of(new Account(user, row.getString("password_hash")));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the account: " + e.getMessage(), e);
        }
    }

    @Override
    public void updateDisplayName(int userId, String displayName) throws DataAccessException {
        executeUpdate("UPDATE app_user SET display_name = ? WHERE id = ?", displayName, userId,
                "Could not change the name");
    }

    @Override
    public void updatePasswordHash(int userId, String passwordHash) throws DataAccessException {
        executeUpdate("UPDATE app_user SET password_hash = ? WHERE id = ?", passwordHash, userId,
                "Could not change the password");
    }

    @Override
    public void delete(int userId) throws DataAccessException {
        String sql = "DELETE FROM app_user WHERE id = ?"; // playlists, tracks, artists: ON DELETE CASCADE
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete the account: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<byte[]> findAvatar(int userId) throws DataAccessException {
        String sql = "SELECT avatar FROM app_user WHERE id = ?"; // kept out of findByEmail: it can be large
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.ofNullable(row.getBytes("avatar")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the profile picture: " + e.getMessage(), e);
        }
    }

    @Override
    public void updateAvatar(int userId, byte[] pngBytes) throws DataAccessException {
        String sql = "UPDATE app_user SET avatar = ? WHERE id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (pngBytes == null) {
                statement.setNull(1, java.sql.Types.BLOB);
            } else {
                statement.setBytes(1, pngBytes);
            }
            statement.setInt(2, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the profile picture: " + e.getMessage(), e);
        }
    }

    @Override
    public UserSettings findSettings(int userId) throws DataAccessException {
        String sql = "SELECT theme, visualizer FROM app_user WHERE id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next()
                        ? new UserSettings(Theme.fromName(row.getString("theme")), row.getString("visualizer"))
                        : UserSettings.DEFAULT;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the settings: " + e.getMessage(), e);
        }
    }

    @Override
    public void updateSettings(int userId, UserSettings settings) throws DataAccessException {
        String sql = "UPDATE app_user SET theme = ?, visualizer = ? WHERE id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, settings.theme().name());
            statement.setString(2, settings.visualizerName());
            statement.setInt(3, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the settings: " + e.getMessage(), e);
        }
    }

    @Override
    public List<String> findLikedArtists(int userId) throws DataAccessException {
        String sql = "SELECT artist_name FROM liked_artist WHERE user_id = ? ORDER BY artist_name";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                List<String> artists = new ArrayList<>();
                while (rows.next()) {
                    artists.add(rows.getString("artist_name"));
                }
                return artists;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the followed artists: " + e.getMessage(), e);
        }
    }

    @Override
    public void likeArtist(int userId, String artistName) throws DataAccessException {
        String sql = "INSERT INTO liked_artist (user_id, artist_name) VALUES (?, ?)";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, artistName);
            statement.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new DataAccessException("You already follow " + artistName, e);
        } catch (SQLException e) {
            throw new DataAccessException("Could not follow the artist: " + e.getMessage(), e);
        }
    }

    @Override
    public void unlikeArtist(int userId, String artistName) throws DataAccessException {
        String sql = "DELETE FROM liked_artist WHERE user_id = ? AND artist_name = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, artistName);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not unfollow the artist: " + e.getMessage(), e);
        }
    }

    /** Shared by the two "UPDATE app_user SET <one text column> = ? WHERE id = ?" methods. */
    private void executeUpdate(String sql, String text, int userId, String errorPrefix) throws DataAccessException {
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, text);
            statement.setInt(2, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(errorPrefix + ": " + e.getMessage(), e);
        }
    }
}
