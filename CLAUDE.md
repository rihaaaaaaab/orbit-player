# Orbit Player

Desktop music streaming app in Java with a "desktop widget" look: dark space background, circular album cover in the center surrounded by a radial audio visualizer, large white synced lyrics on the left, a mini-player at the bottom left, and a library panel (search + playlists) on the right.

This is a **university Java module project**. The goal is to demonstrate Java skills, and the author must explain every part in a presentation (soutenance). Prefer simple, readable, well-commented code over clever code. `GUIDE_SOUTENANCE.md` is the presentation guide: keep it in sync when classes are renamed or added.

## Stack
- Java 21 (JDK 24 also works), JavaFX 21 (controls + media), Maven
- Run: `mvn javafx:run` (optional file: `mvn javafx:run "-Djavafx.args=C:\path\song.mp3"`) | Tests: `mvn test`
- Deezer public API (search, covers, 30-second MP3 previews, no API key) and LRCLIB API (synced lyrics) via `java.net.http.HttpClient`. Spotify is NOT used: it gives no audio stream, so the visualizer could not work. Jamendo was tried and dropped (tiny catalog).
- Jackson (`jackson-databind`) for JSON
- **MySQL** via JDBC (`mysql-connector-j`) for accounts, playlists and followed artists. No ORM.
- JUnit 5 for tests
- Avoid any other external library.

## Architecture (MVC + services), root package `com.orbit`
- `App` – JavaFX entry point and composition root (creates and connects everything). Shows `LoginView` first; after login it builds the player screen for that user; "Log out" goes back.
- `model` – immutable data: `Track` (equals by id for online songs), `Playlist`, `Lyrics` (synced or plain), `LyricLine` (record), `PlayQueue` (next, previous, shuffle, repeat, and editing: upcoming/add/play next/remove/jump/clear; plain Java, unit tested).
- `view` – JavaFX UI built in code, no business logic: `LoginView`, `LoginActions`, `MainView`, `ProfilePanel`, `EditProfileDialog`, `Avatar`, `ProfileActions`, `VisualizerCanvas`, `LyricsPane`, `MiniPlayer`, `LibraryPanel`, `LibraryActions` (interface the view uses to report user actions), `StarField`, `WindowDragHandler`.
- `controller` – `PlayerController` (playback, cover, lyrics), `LibraryController` (search, playlists of the logged-in user; implements `LibraryActions`), `LoginController` (login/register; implements `LoginActions`), `ProfileController` (profile card: name, password, followed artists, logout, delete account; implements `ProfileActions`).
- `auth` – `AuthService` (account rules: email/password validation, register, login, change password, delete; plain Java, unit tested with a fake `UserDao`), `PasswordHasher` (PBKDF2WithHmacSHA256 from the JDK, random salt, 120,000 rounds; no extra library).
- `audio` – `AudioPlayer` interface + `MediaAudioPlayer` (JavaFX `MediaPlayer`), `SpectrumListener` (Observer), `SpectrumNormalizer`, `PlaybackPosition` (record).
- `visualizer` – `VisualizerStyle` interface (Strategy, takes the theme accent) + `RadialBarsStyle`, `WaveStyle`, `DotsStyle`, `PulseRingsStyle`; the style button cycles them and the choice is saved per user.
- `service` – `MusicSource` interface (Strategy) + `DeezerMusicSource`, `LrcLibService`, `TrackSearchService` (JavaFX `Service`), `AvatarImages` (crop/resize a chosen photo to a 256 px PNG), `Background` (runs a `Task` and returns to the FX thread).
- `lyrics` – `LrcParser`, `LyricsSource` interface, `LyricsFinder` (local .lrc first, then online), `TitleCleaner`.
- `dao` – `PlaylistDao` + `MySqlPlaylistDao`, `UserDao` + `MySqlUserDao` (accounts, settings, followed artists), `HistoryDao` + `MySqlHistoryDao` (play history and SQL statistics) (JDBC, PreparedStatement only). Playlists belong to a user (`user_id`); `PlaylistDao.create/findAll` take the user id.
- `db` – `Database` (Singleton, reads `config.properties`), `ConnectionProvider` (functional interface used by the DAO so tests can use another database).
- `exception` – `AudioException`, `ApiException`, `DataAccessException`, `AuthException` (all checked; wrap low-level exceptions at layer borders).

## Design patterns to show (and where)
MVC (view/controller/model), Observer (`SpectrumListener`, position/playing/track listeners on `AudioPlayer`), Singleton (`Database`), Strategy (`VisualizerStyle`, `MusicSource`), DAO (`PlaylistDao`, `UserDao`).

## Conventions
- Every class has a short Javadoc saying what it does and **which Java concept/pattern it illustrates**.
- Comment the "why", not the obvious "what". English for code and comments.
- Program to interfaces (`AudioPlayer`, `PlaylistDao`, `VisualizerStyle`, `MusicSource`, `LyricsSource`).
- Use Collections and Streams where natural (filtering tracks, mapping JSON to models, sorting lyrics).
- Never block the JavaFX Application Thread: network and DB work go through `Background.run` or a `Service`; results come back on the FX thread. Guard against stale answers with request counters.
- No credentials in code: MySQL URL/user/password come from `config.properties` (git-ignored; commit `config.example.properties`).
- SQL: `PreparedStatement` always, try-with-resources always.
- Parsing code is kept separate from network code (static `parse...` methods) so it is unit tested without internet.
- Tests in `src/test/java`, mirror package names (JUnit 5). `MySqlPlaylistDaoTest`, `MySqlUserDaoTest` and `LibraryControllerTest` are integration tests that are skipped when MySQL is not reachable (it uses the separate `orbit_test` database). Without `config.properties` everything defaults to localhost:3306, user `root`, empty password (the author's setup).
- Window size is 1100x640 on purpose: Windows display scaling of 150% makes bigger windows overflow a 1080p screen.

## MySQL notes
- Needs a running MySQL server (local install or Docker `mysql:8`). Schema in `src/main/resources/schema.sql`, created automatically at startup (`createDatabaseIfNotExist=true` in the URL, `CREATE TABLE IF NOT EXISTS` for tables).
- Accounts live in MySQL, so the login screen needs it: without MySQL the login screen shows "Database unavailable". `Database.upgradeOldPlaylistTable` / `upgradeOldUserTable` / `upgradeSettingsColumns` migrate a database created before accounts (adds `playlist.user_id`; the first account adopts old playlists).

## Status
Steps 1-8 are implemented (8 = accounts: login/register, profile, followed artists): visualizer, cover + mini-player, LRC parser + synced lyrics, LRCLIB, Deezer search/preview, MySQL playlists, polish + guide.
Features: Queue tab (add to queue / play next / remove / jump), search filters (songs, artists, albums), 5 accent themes and 4 visualizer styles saved per user, recently played + listening stats on the profile, real profile picture (stored as PNG bytes in `app_user.avatar`) with an Edit profile window, CRUD on playlists (create, list, rename, delete, add/remove songs), a heart that fills a "Liked Songs" playlist, play queue with next/previous/shuffle/repeat/autoplay, top tracks on startup. Known limits: time-synced lyrics only for local full MP3s (Deezer previews are 30 s clips cut from the middle of the song, so timing cannot match; online songs show plain scrollable lyrics). All 130 tests pass, including the 32 MySQL ones (DAO tests + 7 controller tests) against a real MySQL 8.4.
