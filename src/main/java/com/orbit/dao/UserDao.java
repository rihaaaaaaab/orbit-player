package com.orbit.dao;

import com.orbit.exception.DataAccessException;
import com.orbit.model.User;
import com.orbit.model.UserSettings;

import java.util.List;
import java.util.Optional;

/**
 * Everything the app can do with stored accounts and their followed artists.
 *
 * <p><b>Pattern:</b> DAO, exactly like {@link PlaylistDao}: the rest of the application never
 * sees SQL. This interface also lets the tests use a small in-memory fake instead of MySQL.
 */
public interface UserDao {

    /** A user plus the stored password hash. Only the login code needs the hash. */
    record Account(User user, String passwordHash) {
    }

    /** Prepares the storage (creates the tables if needed). */
    void init() throws DataAccessException;

    /**
     * Creates an account (the "C" of CRUD).
     * @throws DataAccessException if the email is already taken
     */
    User create(String email, String displayName, String passwordHash) throws DataAccessException;

    /** @return the account with this email, or empty if there is none (the "R" of CRUD) */
    Optional<Account> findByEmail(String email) throws DataAccessException;

    /** Changes the name shown in the window (the "U" of CRUD). */
    void updateDisplayName(int userId, String displayName) throws DataAccessException;

    void updatePasswordHash(int userId, String passwordHash) throws DataAccessException;

    /** Deletes the account and, by cascade, its playlists, tracks and followed artists. */
    void delete(int userId) throws DataAccessException;

    // ----- Profile picture -----

    /** @return the stored picture (PNG bytes), or empty if the user has none */
    Optional<byte[]> findAvatar(int userId) throws DataAccessException;

    /** Stores a picture, or removes it when {@code pngBytes} is null. */
    void updateAvatar(int userId, byte[] pngBytes) throws DataAccessException;

    // ----- Settings -----

    /** @return the saved settings of this user (the defaults if none were saved) */
    UserSettings findSettings(int userId) throws DataAccessException;

    void updateSettings(int userId, UserSettings settings) throws DataAccessException;

    // ----- Followed ("liked") artists -----

    /** @return the artists this user follows, sorted by name */
    List<String> findLikedArtists(int userId) throws DataAccessException;

    /** @throws DataAccessException if the artist is already followed */
    void likeArtist(int userId, String artistName) throws DataAccessException;

    void unlikeArtist(int userId, String artistName) throws DataAccessException;
}
