package com.orbit.dao;

import com.orbit.db.ConnectionProvider;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Theme;
import com.orbit.model.User;
import com.orbit.model.UserSettings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Integration test on the separate "orbit_test" database. Skipped when MySQL is not reachable. */
class MySqlUserDaoTest {

    private static final String URL =
            "jdbc:mysql://localhost:3306/orbit_test?createDatabaseIfNotExist=true&connectTimeout=5000";

    private static ConnectionProvider connections;
    private static MySqlUserDao dao;

    @BeforeAll
    static void connect() throws Exception {
        connections = () -> DriverManager.getConnection(URL, "root", "");
        try (Connection ignored = connections.getConnection()) {
            // reachable
        } catch (SQLException e) {
            assumeTrue(false, "MySQL not reachable: " + e.getMessage());
        }
        Database.initSchema(connections);
        dao = new MySqlUserDao(connections);
    }

    @BeforeEach
    void emptyTables() throws SQLException {
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM playlist_track");
            statement.executeUpdate("DELETE FROM playlist");
            statement.executeUpdate("DELETE FROM app_user");
        }
    }

    @Test
    void createdAccountCanBeFoundWithItsHash() throws Exception {
        User created = dao.create("rihab", "Rihab", "hash-1");

        UserDao.Account found = dao.findByEmail("rihab").orElseThrow();

        assertEquals(created, found.user());
        assertEquals("hash-1", found.passwordHash());
        assertTrue(dao.findByEmail("nobody").isEmpty());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        dao.create("rihab", "A", "h");
        assertThrows(DataAccessException.class, () -> dao.create("rihab", "B", "h"));
    }

    @Test
    void nameAndPasswordCanBeUpdated() throws Exception {
        User user = dao.create("rihab", "Old", "h1");

        dao.updateDisplayName(user.id(), "New");
        dao.updatePasswordHash(user.id(), "h2");

        UserDao.Account found = dao.findByEmail("rihab").orElseThrow();
        assertEquals("New", found.user().displayName());
        assertEquals("h2", found.passwordHash());
    }

    @Test
    void settingsDefaultToVioletBarsAndCanBeSaved() throws Exception {
        User user = dao.create("rihab", "A", "h");
        assertEquals(UserSettings.DEFAULT, dao.findSettings(user.id()));

        dao.updateSettings(user.id(), new UserSettings(Theme.GREEN, "Wave"));

        assertEquals(new UserSettings(Theme.GREEN, "Wave"), dao.findSettings(user.id()));
    }

    @Test
    void profilePictureCanBeSavedReadAndRemoved() throws Exception {
        User user = dao.create("rihab", "A", "h");
        assertTrue(dao.findAvatar(user.id()).isEmpty());

        byte[] picture = {1, 2, 3, 4, 5};
        dao.updateAvatar(user.id(), picture);
        assertArrayEquals(picture, dao.findAvatar(user.id()).orElseThrow());

        dao.updateAvatar(user.id(), null);
        assertTrue(dao.findAvatar(user.id()).isEmpty());
    }

    @Test
    void injectionAttemptInEmailIsJustText() throws Exception {
        dao.create("rihab", "A", "h");
        assertTrue(dao.findByEmail("x' OR '1'='1").isEmpty());
    }

    @Test
    void likedArtistsAreSortedAndWithoutDuplicates() throws Exception {
        User user = dao.create("rihab", "A", "h");
        dao.likeArtist(user.id(), "Zaz");
        dao.likeArtist(user.id(), "Abba");

        assertEquals(List.of("Abba", "Zaz"), dao.findLikedArtists(user.id()));
        assertThrows(DataAccessException.class, () -> dao.likeArtist(user.id(), "Abba"));

        dao.unlikeArtist(user.id(), "Abba");
        assertEquals(List.of("Zaz"), dao.findLikedArtists(user.id()));
    }

    @Test
    void deletingTheAccountDeletesItsArtists() throws Exception {
        User user = dao.create("rihab", "A", "h");
        dao.likeArtist(user.id(), "Abba");

        dao.delete(user.id());

        assertTrue(dao.findByEmail("rihab").isEmpty());
        assertTrue(dao.findLikedArtists(user.id()).isEmpty());
    }

    @Test
    void firstAccountAdoptsPlaylistsThatHadNoOwner() throws Exception {
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO playlist (user_id, name) VALUES (NULL, 'Old playlist')");
        }

        User first = dao.create("first", "First", "h");
        User second = dao.create("second", "Second", "h");

        MySqlPlaylistDao playlists = new MySqlPlaylistDao(connections);
        assertEquals(1, playlists.findAll(first.id()).size());
        assertTrue(playlists.findAll(second.id()).isEmpty());
    }
}
