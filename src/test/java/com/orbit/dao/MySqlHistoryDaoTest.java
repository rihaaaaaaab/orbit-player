package com.orbit.dao;

import com.orbit.db.ConnectionProvider;
import com.orbit.db.Database;
import com.orbit.model.ListeningStats;
import com.orbit.model.Track;
import com.orbit.model.User;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Integration test on the separate "orbit_test" database. Skipped when MySQL is not reachable. */
class MySqlHistoryDaoTest {

    private static final String URL =
            "jdbc:mysql://localhost:3306/orbit_test?createDatabaseIfNotExist=true&connectTimeout=5000";

    private static ConnectionProvider connections;
    private static MySqlHistoryDao history;
    private static MySqlUserDao users;
    private int userId;

    @BeforeAll
    static void connect() throws Exception {
        connections = () -> DriverManager.getConnection(URL, "root", "");
        try (Connection ignored = connections.getConnection()) {
            // reachable
        } catch (SQLException e) {
            assumeTrue(false, "MySQL not reachable: " + e.getMessage());
        }
        Database.initSchema(connections);
        history = new MySqlHistoryDao(connections);
        users = new MySqlUserDao(connections);
    }

    @BeforeEach
    void freshUser() throws Exception {
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM app_user"); // cascades to the history
        }
        User user = users.create("listener", "Listener", "h");
        userId = user.id();
    }

    private static Track song(String id, String title, String artist) {
        return Track.remote(id, title, artist, null, "https://p/" + id, 180);
    }

    @Test
    void recentSongsAreUniqueAndMostRecentFirst() throws Exception {
        history.record(userId, song("1", "A", "X"));
        history.record(userId, song("2", "B", "X"));
        history.record(userId, song("1", "A", "X")); // A again: it moves to the front

        List<Track> recent = history.findRecent(userId, 10);

        assertEquals(List.of("1", "2"), recent.stream().map(Track::getId).toList());
        assertEquals(List.of("1"), history.findRecent(userId, 1).stream().map(Track::getId).toList());
    }

    @Test
    void statsCountPlaysAndRankArtistsAndSongs() throws Exception {
        history.record(userId, song("1", "A", "Abba"));
        history.record(userId, song("1", "A", "Abba"));
        history.record(userId, song("2", "B", "Abba"));
        history.record(userId, song("3", "C", "Zaz"));

        ListeningStats stats = history.stats(userId, 5);

        assertEquals(4, stats.totalPlays());
        assertEquals(3, stats.differentSongs());
        assertEquals("Abba", stats.topArtists().get(0).name());
        assertEquals(3, stats.topArtists().get(0).plays());
        assertEquals("A", stats.topSongs().get(0).title());
        assertEquals(2, stats.topSongs().get(0).plays());
    }

    @Test
    void topListsRespectTheLimit() throws Exception {
        history.record(userId, song("1", "A", "X"));
        history.record(userId, song("2", "B", "Y"));
        history.record(userId, song("3", "C", "Z"));

        assertEquals(2, history.stats(userId, 2).topArtists().size());
    }

    @Test
    void localFilesAreNotRecordedAndNewUsersHaveNoStats() throws Exception {
        history.record(userId, Track.local("Mine", "Me", null));

        assertTrue(history.findRecent(userId, 10).isEmpty());
        assertEquals(0, history.stats(userId, 5).totalPlays());
    }

    @Test
    void deletingTheAccountDeletesTheHistory() throws Exception {
        history.record(userId, song("1", "A", "X"));

        users.delete(userId);

        assertTrue(history.findRecent(userId, 10).isEmpty());
    }
}
