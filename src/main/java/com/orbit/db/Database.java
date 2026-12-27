package com.orbit.db;

import com.orbit.exception.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Properties;

/**
 * Knows how to reach the MySQL server. There is exactly ONE instance in the application.
 *
 * <p><b>Pattern:</b> Singleton: private constructor + a static final instance + a public
 * {@link #getInstance()}. Why one? The connection settings are read once from
 * {@code config.properties} and shared by everyone, instead of being re-read everywhere.
 *
 * <p><b>Java concepts:</b> {@link Properties} (key=value config files), try-with-resources,
 * JDBC {@link DriverManager}, reading a resource from the classpath.
 *
 * <p>The password is never written in the code: it comes from {@code config.properties}
 * (ignored by git). See {@code config.example.properties}.
 */
public final class Database implements ConnectionProvider {

    private static final String CONFIG_FILE = "config.properties";
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/orbit?createDatabaseIfNotExist=true&connectTimeout=5000";

    private static final Database INSTANCE = new Database(); // created once, when the class loads

    private final String url;
    private final String user;
    private final String password;

    private Database() {
        Properties config = new Properties();
        Path file = Path.of(CONFIG_FILE);
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                config.load(reader);
            } catch (IOException e) {
                System.err.println("Could not read " + CONFIG_FILE + ": " + e.getMessage());
            }
        }
        this.url = config.getProperty("db.url", DEFAULT_URL);
        this.user = config.getProperty("db.user", "root");
        this.password = config.getProperty("db.password", "");
    }

    public static Database getInstance() {
        return INSTANCE;
    }

    /** Opens a NEW connection. The caller closes it (try-with-resources). */
    @Override
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Creates the tables if they do not exist yet, by running {@code schema.sql}.
     * Safe to call at every start ("CREATE TABLE IF NOT EXISTS").
     */
    public static void initSchema(ConnectionProvider connections) throws DataAccessException {
        String script = readSchemaScript();
        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            // One statement per ';'. Comment lines were removed by readSchemaScript().
            for (String sql : script.split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }
            upgradeOldUserTable(connection, statement);
            upgradeSettingsColumns(connection, statement);
            upgradeAvatarColumn(connection, statement);
            upgradeOldPlaylistTable(connection, statement);
        } catch (SQLException e) {
            throw new DataAccessException("Cannot create the tables (is MySQL running? "
                    + "check config.properties): " + e.getMessage(), e);
        }
    }

    /**
     * "CREATE TABLE IF NOT EXISTS" does nothing when the table already exists, so a database
     * created by the first version of the app (playlists without an owner) would stay old.
     * This small <b>migration</b> adds the {@code user_id} column once, and replaces the
     * "name is unique" rule by "name is unique for each user".
     */
    private static void upgradeOldPlaylistTable(Connection connection, Statement statement) throws SQLException {
        // Ask MySQL which columns exist (JDBC metadata). The catalog = the current database,
        // otherwise we could see the "playlist" table of another database (orbit_test).
        try (ResultSet columns = connection.getMetaData()
                .getColumns(connection.getCatalog(), null, "playlist", "user_id")) {
            if (columns.next()) {
                return; // already up to date
            }
        }
        statement.execute("ALTER TABLE playlist ADD COLUMN user_id INT NULL");
        statement.execute("ALTER TABLE playlist DROP INDEX name"); // the old UNIQUE(name)
        statement.execute("ALTER TABLE playlist ADD UNIQUE KEY uq_playlist_user_name (user_id, name)");
        statement.execute("ALTER TABLE playlist ADD CONSTRAINT fk_playlist_user "
                + "FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE");
    }

    /** The profile picture column was added later: add it once to an existing table. */
    private static void upgradeAvatarColumn(Connection connection, Statement statement) throws SQLException {
        try (ResultSet columns = connection.getMetaData()
                .getColumns(connection.getCatalog(), null, "app_user", "avatar")) {
            if (columns.next()) {
                return;
            }
        }
        statement.execute("ALTER TABLE app_user ADD COLUMN avatar MEDIUMBLOB NULL");
    }

    /** Settings (theme, visualizer) were added after the first accounts: add the two columns once. */
    private static void upgradeSettingsColumns(Connection connection, Statement statement) throws SQLException {
        try (ResultSet columns = connection.getMetaData()
                .getColumns(connection.getCatalog(), null, "app_user", "theme")) {
            if (columns.next()) {
                return;
            }
        }
        statement.execute("ALTER TABLE app_user ADD COLUMN theme VARCHAR(20) NOT NULL DEFAULT 'VIOLET'");
        statement.execute("ALTER TABLE app_user ADD COLUMN visualizer VARCHAR(20) NOT NULL DEFAULT 'Bars'");
    }

    /** Accounts first used a "username" column; they now log in with an email, so rename it once. */
    private static void upgradeOldUserTable(Connection connection, Statement statement) throws SQLException {
        try (ResultSet columns = connection.getMetaData()
                .getColumns(connection.getCatalog(), null, "app_user", "username")) {
            if (!columns.next()) {
                return; // new column name already (or table just created)
            }
        }
        statement.execute("ALTER TABLE app_user CHANGE username email VARCHAR(100) NOT NULL");
    }

    private static String readSchemaScript() throws DataAccessException {
        try (InputStream in = Database.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new DataAccessException("schema.sql not found in the application resources");
            }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Arrays.stream(text.split("\\R"))              // split into lines
                    .filter(line -> !line.strip().startsWith("--")) // drop SQL comments
                    .reduce("", (all, line) -> all + line + "\n");
        } catch (IOException e) {
            throw new DataAccessException("Cannot read schema.sql", e);
        }
    }
}
