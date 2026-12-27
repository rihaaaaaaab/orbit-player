# Orbit Player: soutenance guide

A practical guide to present and defend the project: what to say, what to show, where each Java
concept lives in the code, and the questions you are likely to get.

---

## 1. The pitch (say this first, about 1 minute)

> "Orbit Player is a desktop music player in Java 21 and JavaFX, inspired by Spotify but built as a
> desktop widget: a borderless transparent window with a dark space background, the album cover in a
> circle at the center, and a radial visualizer around it that reacts to the music in real time.
> Lyrics sit on the left, a mini-player at the bottom left, and a panel on the right lets you browse
> the top tracks, search songs with the Deezer API, and manage playlists stored in a MySQL database,
> with a play queue, shuffle, repeat and a like button. Each person has their own account: a real
> login (passwords are salted and hashed with PBKDF2, never stored), a profile with their playlists,
> liked songs and followed artists.
> The goal was to show clean object-oriented design, design patterns, collections and streams,
> multithreading, HTTP and JSON, JDBC with full CRUD, custom exceptions and unit tests, with only
> three libraries besides JavaFX: Jackson, the MySQL driver and JUnit."

**Why not Spotify?** Spotify's API gives metadata and no audio file, and full playback needs its own
SDK and a Premium account. Without the raw audio, JavaFX cannot compute the spectrum, so the
visualizer would be impossible. Deezer gives a plain MP3 link for a 30-second preview, which JavaFX can play.

---

## 2. Live demo script (about 6 minutes)

Before you start: internet on, MySQL service running (section 9).

| Step | What you do | What to say |
|---|---|---|
| 0 | Click **Create account**: type an email, a display name, a password twice, press Enter | "This is a real login. The password is never stored: I store a salted PBKDF2 hash. The check runs on a background thread, so the window never freezes." Then log out and log in again to show it works. |
| 1 | `.\mvnw.cmd javafx:run` | "One Maven command. The window is borderless and transparent (`StageStyle.TRANSPARENT`). I can drag it anywhere." Drag it. |
| 2 | Point at the top tracks list | "On startup the app loads Deezer's current top tracks in the background, and creates a default playlist in MySQL on the first run." |
| 3 | Double-click a track | "The controller asks the `AudioPlayer` interface to play the preview URL. JavaFX sends the spectrum 60 times per second; the canvas draws it." Point at the bars, the cover and the lyrics on the left. |
| 4 | Press Next, Previous, Shuffle, Repeat | "The list I double-clicked became the queue. `PlayQueue` is plain Java with its own unit tests; the controller only connects it to the player. When a song ends, an end listener asks the queue for the next one." |
| 5 | Press the heart | "It adds the song to a Liked Songs playlist in MySQL. The heart state is looked up in the background whenever a song starts." |
| 6 | Type `daft punk` + Enter in the search box | "The search runs on a background thread (a JavaFX `Service`), so the window never freezes." |
| 7 | Drag the progress bar, move the volume | "These are callbacks from the view to the controller. The view knows nothing about audio." |
| 8 | Click the central circle or press Space | "Pause/play. The bars fall back down because the player sends a spectrum of zeros." |
| 9 | Playlists tab: `+ New`, then `Rename`, then `Delete` (on a test playlist) | "That is full CRUD: create, read, update, delete, all through the DAO. The UI never sees SQL." |
| 10 | Search tab, select a song, `Add to playlist`; then Playlists tab and double-click it | "The database does not store the preview link because it expires. The controller asks Deezer for a fresh one by id." |
| 11 | `Open MP3...` and pick a local MP3 that has a `.lrc` next to it | "For a full local song the lyrics are time-synced: the current line is white and large and follows the music. For online songs I show the same lyrics as plain scrollable text, because a 30-second preview is cut from the middle of the song." |
| 12 | Press the **♡** next to a song in the list, and the **+** next to another one (a menu lists your playlists) | "Each row has a heart and a plus, like Spotify. The heart fills a Liked Songs playlist in MySQL; the plus adds the song to the playlist I choose. Both run in the background." |
| 12a | In the search box choose **Artists** or **Albums** under the field, then search | "These chips are an enum, `SearchType`. Each constant builds its own Deezer query (`artist:\"...\"`), so the controller does not need an `if`." |
| 12a2 | Press **+** on a song, choose **Add to queue** / **Play next**, open the **Queue** tab, double-click a song, press the cross, then **Clear queue** | "The Queue tab shows what `PlayQueue.upcoming()` returns. Adding, removing and jumping are methods of `PlayQueue`, a plain Java class with unit tests." |
| 12a3 | Click the **◐ Bars** button (top left) several times | "Strategy pattern: four classes implement `VisualizerStyle` (Bars, Wave, Dots, Pulse). Same call `style.draw(...)`, four drawings. The choice is saved in my profile." |
| 12b | Click your round avatar (top right): the profile page opens | "Profile page like Spotify: header with avatar and name, my Liked Songs (double-click plays them, the heart removes), my playlists, and the artists I follow." Press **Follow current artist**, click an artist card (it searches them). In the **•••** menu: Edit profile, Change password (asks the old one), **Theme** (5 accent colors, saved per user), **Edit profile** (also opened by clicking the big avatar: choose a real photo, remove it, change the name), Log out, Delete account. Show **Recently played** and **Your listening** (plays, different songs, top artists as bars): "These numbers come from a `play_history` table; MySQL does the counting with `GROUP BY`." |
| 13 | Log in with a second account | "Playlists belong to a user (`user_id`), so this account sees none of the first one's playlists. Two users can even have a playlist with the same name." |
| 14 | (Optional) Stop MySQL and restart the app | "The login screen says the database is unavailable. Accounts and playlists need MySQL; search and playback work only after login, because login comes first." (Be honest: this is a change from the earlier version.) |

**Demo safety tips**
- Prepare a local `song.mp3` and a `song.lrc` (same name, same folder) in advance. Example `.lrc`:
  ```
  [00:01.00] First line
  [00:05.00] Second line
  [00:09.00] Third line
  ```
- If the network is slow, say "the request is running in the background" and keep talking: that is the point of the threading design.
- Do not use other windows during the demo: the app captures the space bar for play/pause.

---

## 3. Architecture in one picture

```
            +------------------------- App (composition root) --------------------------+
            |  creates the objects and connects them (dependency injection)             |
            +--------------------------------------------------------------------------+
            App swaps the screen:  LoginView --(login ok)--> MainView --(log out)--> LoginView

  VIEW (JavaFX, no logic)         CONTROLLER                    MODEL / SERVICES
  -----------------------         ----------                    ----------------
  MainView                        PlayerController  ----------> AudioPlayer (interface)
   |- VisualizerCanvas  <--Observer-- spectrum ------------------- MediaAudioPlayer (JavaFX MediaPlayer)
   |- LyricsPane                       |  uses PlayQueue          LyricsFinder -> LyricsSource (interface)
   |- MiniPlayer                       |                                         LrcLibService (HTTP + Jackson)
   |- ProfilePanel -- ProfileActions -> ProfileController -----> AuthService -> PasswordHasher
   |                                           |                              UserDao (interface)
   |                                           |                                MySqlUserDao (JDBC)
   |- LibraryPanel -- LibraryActions -> LibraryController -----> MusicSource (interface)
                                                    |                            DeezerMusicSource (HTTP + Jackson)
                                                    +-----------> PlaylistDao (interface)
                                                                              MySqlPlaylistDao (JDBC)  -> MySQL

  LoginView -- LoginActions -> LoginController --> AuthService --> UserDao
```

How to explain it simply: **the view shows, the controller decides, the services do the work.**
Each arrow goes through an interface, so any piece can be replaced (a fake player in a test, another
music catalog, another database) without touching the others.

### Packages (`com.orbit`)

| Package | Role | Main classes |
|---|---|---|
| `model` | Immutable data and the play queue | `Track`, `Playlist`, `User`, `UserSettings`, `Theme`, `SearchType`, `ListeningStats`, `ProfileData`, `Lyrics`, `LyricLine`, `PlayQueue` |
| `view` | Screen only | `LoginView`, `MainView`, `ProfilePanel`, `Avatar`, `VisualizerCanvas`, `LyricsPane`, `MiniPlayer`, `LibraryPanel` |
| `controller` | Connects view and services | `LoginController`, `PlayerController`, `LibraryController`, `ProfileController` |
| `auth` | Rules of accounts and password hashing | `AuthService`, `PasswordHasher` |
| `audio` | Playing sound and spectrum | `AudioPlayer`, `MediaAudioPlayer`, `SpectrumListener` |
| `visualizer` | How the spectrum looks (Strategy) | `VisualizerStyle`, `RadialBarsStyle`, `WaveStyle`, `DotsStyle`, `PulseRingsStyle` |
| `service` | Network and background work | `MusicSource`, `DeezerMusicSource`, `LrcLibService`, `Background` |
| `lyrics` | Lyrics logic | `LrcParser`, `LyricsFinder`, `TitleCleaner` |
| `dao`, `db` | Database | `PlaylistDao`, `MySqlPlaylistDao`, `UserDao`, `MySqlUserDao`, `HistoryDao`, `MySqlHistoryDao`, `Database` |
| `exception` | Our own errors | `AudioException`, `ApiException`, `DataAccessException`, `AuthException` |

---

## 4. Requirement checklist: where is each concept?

| Required concept | Where to show it | One-sentence explanation |
|---|---|---|
| **Interfaces** | `AudioPlayer`, `MusicSource`, `LyricsSource`, `PlaylistDao`, `UserDao`, `VisualizerStyle`, `LibraryActions`, `LoginActions`, `ProfileActions` | A contract without code; callers depend on the contract, not on the class. |
| **Inheritance** | `VisualizerCanvas extends Canvas`, `MainView extends StackPane`, `App extends Application`, `TrackSearchService extends Service` | We reuse a JavaFX class and add behavior. |
| **Polymorphism** | `style.draw(...)` in `VisualizerCanvas` | The same call draws differently depending on the `VisualizerStyle` object. |
| **Encapsulation** | Private fields everywhere; `Track` has no setters | Outside code can only use what we choose to expose. |
| **Immutability** | `Track`, `Lyrics`, `Playlist`, the records | An object that never changes can be shared safely between threads and classes. |
| **Records / modern Java** | `PlaybackPosition`, `LyricLine`, `User`, `UserDao.Account`, `ProfileController.Snapshot`, the Jackson DTOs, `instanceof` pattern matching, text blocks in tests | Less boilerplate for data classes. |
| **Enum with behavior** | `PlayQueue.RepeatMode` (`next()` cycles off, all, one), `SearchType` (each constant overrides `toQuery`), `Theme` (fields: label and color, `fromName` with a safe default) | An enum can carry methods and data, not just constants. |
| **equals / hashCode** | `Track` (same online id = same song) | Needed to find the current song in a list (`List.indexOf`); `hashCode` must agree with `equals`. |
| **MVC** | `view` / `controller` / `model` packages | UI, decisions and data are separated. |
| **Observer** | `SpectrumListener`, `addPositionListener`, `addPlayingListener`, `addTrackListener`, `addEndListener` | The player announces events; it does not know who listens. |
| **Singleton** | `Database.getInstance()` | One shared source of connection settings. |
| **Strategy** | `VisualizerStyle` (4 implementations, switched at runtime), `MusicSource` | Swap the algorithm (look / catalog) without changing the user of it. |
| **DAO** | `PlaylistDao` + `MySqlPlaylistDao`, `UserDao` + `MySqlUserDao` | All SQL lives in one class behind an interface. |
| **CRUD** | `PlaylistDao.create`, `findAll` / `findTracks`, `rename`, `delete` (plus add/remove track) | Create, Read, Update, Delete, reachable from the UI (`+ New`, the list, `Rename`, `Delete`). |
| **Collections** | `List`, `CopyOnWriteArrayList` (listeners), `ObservableList` (the lists on screen), `Map` (ID3 tags), the two lists in `PlayQueue` | Right collection for the job. |
| **Streams** | `Lyrics` constructor (sort) and `plainText` (join), `LrcParser.parse` (`flatMap`), `DeezerMusicSource.parseSearch` (`filter`/`map`), `LrcLibService.parseBestOfSearch` (`min` with a comparator), `LibraryController.findLikedPlaylist` | Declarative data processing. |
| **Multithreading** | `Background` (`Task` + `ExecutorService`), `TrackSearchService` (`Service`) | Slow work off the UI thread, result back on the UI thread. |
| **HttpClient** | `DeezerMusicSource.get`, `LrcLibService.send` | Java 11+ HTTP client with timeouts. |
| **Jackson** | DTO records in `DeezerMusicSource`, `LrcLibService` | JSON text mapped to Java objects. |
| **JDBC + MySQL** | `MySqlPlaylistDao`, `MySqlUserDao`, `Database`, `schema.sql` | `PreparedStatement`, try-with-resources, foreign keys with cascade delete, a small schema migration (`Database.upgradeOldPlaylistTable`). |
| **Files and images** | `AvatarImages`, `EditProfileDialog` | `FileChooser`, `ImageIO`, `BufferedImage` crop + resize, bytes stored in a `MEDIUMBLOB` column (`setBytes` / `getBytes`). |
| **SQL aggregation** | `MySqlHistoryDao.stats`, `findRecent` | `COUNT`, `COUNT(DISTINCT)`, `GROUP BY`, `ORDER BY ... DESC`, `LIMIT` with prepared parameters. |
| **CSS theming** | `orbit.css` (`-orbit-accent`), `MainView.applyTheme` | One looked-up color variable changes every button, tab and the profile header. |
| **Security** | `PasswordHasher`, `AuthService` | PBKDF2 + random salt, constant-time comparison, same error for unknown user and wrong password, password asked again before deleting. |
| **Regular expressions** | `LrcParser`, `TitleCleaner`, `AuthService.EMAIL_RULE` | Validate or extract text with a pattern. |
| **Custom exceptions** | `AudioException`, `ApiException`, `DataAccessException`, `AuthException` | Technical errors translated into meaningful ones at each layer border. |
| **JUnit 5** | `src/test/java` | 130 tests (98 run anywhere, 32 need MySQL), see section 8. |
| **Functional programming** | Lambdas and method references in `PlayerController`, `@FunctionalInterface` on `SpectrumListener`, `ConnectionProvider`, `LyricsSource` | Behavior passed as a value. |
| **`default` methods** | `AudioPlayer.load(Path)`, `LibraryActions` | Interfaces can carry ready-made code. |
| **Generics** | `Background.run<T>`, `Service<List<Track>>` | One helper works for any result type. |

---

## 5. The design patterns in detail

### Observer: `SpectrumListener` (the heart of the visualizer)
- **Problem:** the player produces spectrum data 60 times per second; several parts may want it.
- **Solution:** `MediaAudioPlayer` keeps a `List<SpectrumListener>` and calls each one. The canvas implements `SpectrumListener` and registers with `player.addSpectrumListener(...)` (done in `PlayerController`).
- **Why it matters:** the player does not import any UI class. You could add a second listener (for example a VU meter) without touching the player.
- Same idea for position (progress bar and lyrics), playing state (play/pause icons), track info (title, cover) and end of song (autoplay).

### Strategy: `VisualizerStyle` and `MusicSource`
- `VisualizerCanvas` holds a `VisualizerStyle` and calls `style.draw(...)`. `RadialBarsStyle` is one strategy; a wave or ring style would be another class, and `setStyle(...)` switches at runtime.
- `MusicSource` is the same idea for catalogs: `DeezerMusicSource` today, any other tomorrow, and the controllers do not change.

### Singleton: `Database`
- Private constructor, a `static final` instance, public `getInstance()`. It reads `config.properties` once.
- **Honest critique (good to say before they ask):** a Singleton is global state and makes testing harder. To limit that, the DAO does not call `Database.getInstance()` itself: it receives a `ConnectionProvider`, so tests pass a lambda that connects to the `orbit_test` database.

### DAO: `PlaylistDao` and `MySqlPlaylistDao`
- The controller calls `playlistDao.addTrack(...)`; it never sees SQL. All JDBC is in `MySqlPlaylistDao`. Moving to another database means writing one new class.
- Every statement is a `PreparedStatement` (no SQL injection) inside try-with-resources (connections are always closed).
- `SQLException` is translated to `DataAccessException` with a readable message ("A playlist named X already exists").

### DAO also for users: `UserDao` and `MySqlUserDao`
- Same recipe as playlists. Because `AuthService` only knows the `UserDao` **interface**, the unit tests give it a small fake that keeps accounts in a `HashMap`: the account rules are tested in milliseconds, with no database.

### MVC
- **Model:** `Track`, `Lyrics`, `Playlist`, `PlayQueue` (data and rules about data).
- **View:** `MainView` and friends. They contain no decisions. `LibraryPanel` reports intentions through the `LibraryActions` interface ("the user wants to search X").
- **Controller:** `PlayerController` and `LibraryController` react to the view and call services.

---

## 6. Walkthroughs (explain these out loud)

### A. "What happens when I double-click a song?"
1. `LibraryPanel` detects the double-click and calls `actions.onTrackChosen(track, list)`: the whole list is passed so it can become the queue.
2. `LibraryController` forwards to `PlayerController.playFromList(...)`, which fills the `PlayQueue` and calls `playTrack`.
3. If the track has a preview link, `startRemote` calls `player.load(URI)` then `player.play()`. If it came from the database (no link), `Background.run` asks Deezer for a fresh one first.
4. `MediaAudioPlayer` creates a JavaFX `MediaPlayer` and registers an `AudioSpectrumListener`.
5. 60 times per second JavaFX gives 48 values in decibels. `SpectrumNormalizer` converts them to 0..1 and `fireSpectrum` notifies listeners.
6. `VisualizerCanvas.onSpectrum` just stores the numbers. An `AnimationTimer` redraws each frame, smoothing the values (fast rise, slow fall) and asking `RadialBarsStyle` to draw the bars.
7. When the song ends, `MediaAudioPlayer` notifies its end listeners and `PlayerController.onSongEnded` asks the queue for the next song (or replays the same one with repeat-one).

### B. "How are the lyrics found and synced?"
1. `PlayerController.requestLyrics` starts a background task. The title is cleaned first (`TitleCleaner`: "Song (feat. X)" becomes "Song") because lyrics databases do not have those suffixes.
2. `LyricsFinder` looks for `song.lrc` next to `song.mp3`; if absent it asks `LrcLibService` (exact lookup by title, artist, duration, then a search keeping the closest duration). Synced lyrics are preferred; plain text is the fallback.
3. `LrcParser` turns `[00:12.50] text` into `LyricLine(12.5, "text")` using a regular expression, and `Lyrics` sorts them.
4. On every position update, `Lyrics.indexAt(seconds)` finds the current line with a **binary search** (O(log n)). `LyricsPane` only redraws when the index changes.
5. For online songs (30-second previews cut from the middle of the song) timing cannot match, so the controller turns the text into plain lyrics shown in a scrollable pane.

### C. "How do you avoid freezing the window?"
- JavaFX draws on one thread. `Background.run` wraps the work in a `Task` executed by a thread pool; `setOnSucceeded` / `setOnFailed` run back on the JavaFX thread, so callbacks can update the UI safely.
- `TrackSearchService` is a `Service`: calling `restart()` cancels an old search and starts a new one.
- **Stale answers:** if you choose another song while lyrics are loading, the old answer must not overwrite the screen. `PlayerController` has counters (`lyricsRequestId`, `playbackRequestId`); an answer is ignored if its number is no longer current.

### D. "How does the heart work?"
`LibraryController.toggleLike` runs in the background: it finds (or creates) the playlist named "Liked Songs", checks if the song is already in it, then adds or removes it with the same DAO methods as any other playlist. The result comes back on the JavaFX thread and updates the heart and the playlist list. When a new song starts, `updateLikeState` checks the same playlist to draw the right heart.

### E. "What happens when I log in?"
1. `LoginView` (only a form) calls `actions.onLogin(email, password)`. `LoginController` receives it.
2. The controller disables the form and calls `Background.run`. On the worker thread it makes sure the tables exist (`userDao.init()`, once), then `AuthService.login(...)`.
3. `AuthService` lower-cases the email, asks `UserDao.findByEmail`, and `PasswordHasher.verify` hashes the typed password with the **same salt and iteration count** stored in the database and compares the two hashes in constant time.
4. Wrong password or unknown email: an `AuthException("Wrong email or password")` (same text for both, so the form cannot be used to discover which emails have an account). The failure callback shows it in red on the JavaFX thread.
5. Success: the callback gives the `User` to `App.showPlayer`, which builds a fresh `MainView`, `PlayerController`, `LibraryController` and `ProfileController` for that user and does `scene.setRoot(view)`.

### F. "How are passwords protected?"
- Registration: `PasswordHasher.hash` makes a random 16-byte **salt** with `SecureRandom`, runs **PBKDF2-HMAC-SHA256** for 120,000 rounds, and stores `pbkdf2$120000$salt$hash`. The password itself is never stored, logged or returned (`User` has no password field).
- Why salt: two users with the same password get different hashes; precomputed tables are useless.
- Why 120,000 rounds: each guess costs about 0.1 s for an attacker too. A plain SHA-256 would allow billions of guesses per second.
- Why the rounds are inside the stored text: we can raise the number later and old accounts still verify.
- SQL injection: every query is a `PreparedStatement` (a test types `x' OR '1'='1` as email and gets nothing).
- Honest limits: no "forgot password" (the app does not send mail), no lock after many failed attempts, MySQL traffic is not encrypted on localhost. Good answers for a desktop student project; say how you would add them.

### G. "How do playlists belong to a user?"
- `playlist.user_id` is a foreign key to `app_user(id)` with `ON DELETE CASCADE`: deleting an account deletes its playlists, their tracks and its followed artists, in one SQL statement.
- Every `PlaylistDao` method that lists or creates takes a `userId`; `LibraryController` is built with the logged-in `User` and passes `user.id()`. The name is unique **per user** (`UNIQUE (user_id, name)`).
- Old databases: `Database.upgradeOldPlaylistTable` checks with JDBC metadata whether `user_id` exists and, if not, alters the table once. The first account created adopts the playlists that had no owner.

### H. "What happens at Log out?"
`ProfileController` calls the `Runnable` given by `App`. `App.logout` disposes the audio player (native resources), stops the visualizer's `AnimationTimer` (otherwise it would run forever on a screen nobody sees), drops the player screen and shows a new `LoginView`. No static state remains, so the next user starts clean.

---

## 7. Design decisions you can defend

| Decision | Reason |
|---|---|
| Deezer instead of Spotify/Jamendo | Plain MP3 URL (needed for the spectrum), no API key, huge catalog. Jamendo's catalog was too small in my tests. |
| MySQL instead of SQLite | Required by the project; a real server shows JDBC, connection config and failure handling. |
| Only Jackson + MySQL driver + JUnit | Everything else is plain Java/JavaFX, so the code shown is my Java. |
| `ConnectionProvider` interface | Lets the DAO tests use a separate test database. |
| Preview link not stored in the DB | It expires; we store the Deezer id and ask for a fresh link. |
| Likes are a normal playlist | No new table or DAO: the heart reuses the playlist code. |
| Queue logic in `PlayQueue`, not in the controller | It is plain Java without JavaFX, so it has 12 fast unit tests. |
| Parsing separated from networking | `parseSearch` / `parseExact` are static and tested with sample JSON, no internet needed. |
| Window 1100x640 | With Windows scaling at 150%, a bigger window overflowed a 1080p screen. |
| Checked custom exceptions | The compiler forces callers to deal with I/O failures; each layer translates low-level errors. |
| `config.properties` ignored by git | No password in the repository. |
| PBKDF2 from the JDK, no BCrypt library | Rule "avoid any other external library"; PBKDF2 is a standard and is built into Java. |
| Search filters are query text, not new API calls | Deezer's advanced syntax (`artist:"x"`) returns playable songs; no new parsing code and `SearchType` is unit tested. |
| Queue edits live in `PlayQueue`, not in the view | The rules (no duplicates, keep the playing song, work while shuffled) are plain Java with tests. |
| Theme = one CSS variable | Changing `-orbit-accent` on the root recolors everything that uses it; no per-widget code. |
| Profile picture stored in MySQL as a 256x256 PNG | The picture follows the account on any computer and is deleted with it (no files to manage). Cropping and shrinking first keeps it ~100 KB. |
| Statistics computed by SQL | MySQL counts and groups; Java does not load thousands of rows. |
| Login with an email (like Spotify), lower-cased and checked with a regular expression | "Rihab@Mail.com" and "rihab@mail.com" are the same account; an email is unique by nature, so there is no need to invent a username that is not taken. |
| Display name separate from the email | The login email is stable and unique; the shown name can be changed freely. |
| `AuthService` between controllers and DAO | The rules (length, case, same error message) are plain Java, so they are unit tested without a database. |
| `AuthException` separate from `DataAccessException` | "Wrong password" is a normal situation for the user; "MySQL is down" is a technical problem. They are shown differently. |
| Login screen needs MySQL | Accounts live in the database, so without it nobody can log in. (Before accounts, the app ran without MySQL.) |
| New `LoginView` / `MainView` at each login, one `Scene` | Simple and clean: nothing from the previous user survives. |

---

## 8. Tests

Run all: `mvn test`. 130 tests in total:

| Test class | What it proves | Needs |
|---|---|---|
| `LrcParserTest` (8) | timestamps, several times per line, metadata ignored, empty lines, enhanced LRC, Windows line endings | nothing |
| `LyricsTest` (7) | binary search edge cases, sorting, immutability, plain vs synced | nothing |
| `PlayQueueTest` (19) | next / previous, repeat off-all-one, shuffle keeps every song once, end of list, empty queue, upcoming list, add to end / play next, remove, jump, clear, editing while shuffled | nothing |
| `TitleCleanerTest` (4) | "Song (feat. X)" and "Song - Radio Edit" cleaned before the lyrics search | nothing |
| `LyricsFinderTest` (3) | local `.lrc` first, online fallback (fake source), uses `@TempDir` | nothing |
| `DeezerMusicSourceTest` (5) | JSON to `Track`, filter without preview, error objects, invalid JSON | nothing |
| `LrcLibServiceTest` (7) | synced then plain fallback, instrumental, closest duration chosen, invalid JSON | nothing |
| `TrackTest` (6) | defaults, factories, equals / hashCode, immutability | nothing |
| `SpectrumNormalizerTest` (5), `PlaybackPositionTest` (5) | dB to 0..1 mapping, time formatting, record validation | nothing |
| `PasswordHasherTest` (5) | right password accepted, wrong refused, two hashes of one password differ (salt), the password is not in the stored text, garbage never accepted | nothing |
| `AuthServiceTest` (12) | register + login, case-insensitive email, hashed storage, bad emails, short password, duplicates, same message for unknown email and wrong password, change password / name, delete needs the password | nothing (fake in-memory DAO) |
| `MySqlPlaylistDaoTest` (11) | create, rename, duplicates, order, delete cascade, remove, each user sees only their playlists, deleting an account deletes its playlists | a running MySQL server |
| `SearchTypeTest` (4), `ThemeTest` (4) | query building for songs / artists / albums, quotes removed; theme lookup with fallback, CSS values, settings updated by copy | nothing |
| `MySqlHistoryDaoTest` (5) | recent songs unique and newest first, counts and rankings, limits, local files ignored, cascade delete | a running MySQL server |
| `AvatarImagesTest` (4) | result is a square PNG of the right size, the crop is centered, a text file renamed .png is refused, missing file | nothing |
| `MySqlUserDaoTest` (9) | create / find, duplicate email, updates, SQL-injection text is harmless, followed artists (sorted, no duplicates), cascade delete, first account adopts old playlists | a running MySQL server |
| `LibraryControllerTest` (7) | startup (top tracks + default "Favorites"), the whole playlist feature including the "+ New" dialog, rename, and the heart (Liked Songs); real controller, view and MySQL with a fake Deezer catalog | a running MySQL server |

The three database test classes are **integration tests**: they use a separate `orbit_test` database (so your own playlists are never touched) and are automatically
**skipped** (not failed) when MySQL is not reachable (`Assumptions.assumeTrue`).
Say what is not covered: how the screen looks and the live network calls are checked by hand, not by unit tests.

---

## 9. Setup checklist (do this the day before)

1. **Maven:** nothing to install. The project contains the Maven Wrapper: use `.\mvnw.cmd` instead of `mvn` (PowerShell/cmd) in every command below. The first run downloads Maven automatically. (If you prefer a global `mvn`, download Maven from maven.apache.org and add its `bin` folder to your PATH. `winget` has no Maven package.)
2. **MySQL:** make sure the service is running (Windows: Services > MySQL).
3. **Config:** nothing to do if MySQL runs on `localhost:3306` with user `root` and an empty password (these are the defaults). Otherwise copy `config.example.properties` to `config.properties` and set `db.user` / `db.password`. Never commit that file.
4. **Run the tests:** `mvn test`. All 130 tests should run, including the 32 MySQL tests. If the MySQL tests are skipped or fail, MySQL is not running or the credentials differ.
5. **Run the app:** `.\mvnw.cmd javafx:run`. The login screen appears; create an account (the first one adopts any playlists created before accounts existed). Then you should see the top tracks on the right and no red error message at the bottom.
6. Prepare the demo MP3 + `.lrc` pair.

---

## 10. Honest limitations (say them yourself, it shows maturity)

- **Time-synced lyrics work for local full MP3s only.** Deezer previews are 30-second clips cut from the middle of a song, so the timestamps from LRCLIB cannot match. For online songs the app shows the same lyrics as plain, scrollable text instead of wrong timing.
- No "forgot password" (we store the email for login but do not send mail), no lockout after repeated failures, no "remember me": you log in at each start.
- Streaming is limited to 30-second previews because that is what the free Deezer API offers.
- `Track` holds a JavaFX `Image` for the cover (created lazily). A stricter design would keep only the URL in the model and let the view load the image.
- The queue is not shown as a list on screen; only next / previous / shuffle / repeat.
- How the screen looks and the network calls are tested by hand, not by automated tests.
- Possible improvements: a visible queue, more visualizer styles (the Strategy makes it easy), drag and drop of MP3 files, caching of search results, a full-length source.

---

## 11. Questions the jury may ask (with short answers)

**Why an interface for the player? You only have one implementation.**
Because the controller must not depend on JavaFX's `MediaPlayer`. It also lets me test with a fake player and replace the engine later without changing the controller.

**What is the difference between an interface and an abstract class?**
An interface is a pure contract (plus optional `default` methods) and a class can implement many; an abstract class can hold state and constructors but a class can extend only one. I used interfaces because I only needed contracts.

**Checked vs unchecked exceptions? Why checked here?**
Checked exceptions (extend `Exception`) must be handled or declared; unchecked ones (`RuntimeException`) need not. Network, file and database failures are expected situations, so the compiler should force the caller to think about them.

**Why PreparedStatement?**
Values are sent separately from the SQL text, so user input cannot change the query (no SQL injection), and the driver handles escaping and types.

**What does try-with-resources do?**
It closes every resource declared in the parentheses (Connection, Statement, ResultSet) automatically, even if an exception is thrown.

**Why can't you call the network on the JavaFX thread?**
That thread also draws and handles clicks. A blocking call freezes the window until it returns.

**What is a `Task`? A `Service`?**
A `Task` is one background job whose callbacks run on the UI thread. A `Service` can create and restart Tasks; I use it for search because a new search should cancel the previous one.

**How do you stop an old answer from overwriting a new one?**
A request counter per kind of request; the result handler compares its own number to the current one and does nothing if they differ.

**Why `CopyOnWriteArrayList` for listeners?**
A listener may be added while the list is being iterated. A copy-on-write list never throws `ConcurrentModificationException` in that case; it is fine because listeners change rarely and are read often.

**What is a record?**
An immutable data class where the compiler writes constructor, getters, `equals`, `hashCode` and `toString`. I use it for `PlaybackPosition`, `LyricLine` and the JSON DTOs.

**Why binary search for lyrics?**
The current line is needed about 10 to 60 times per second. Binary search is O(log n) on a sorted list instead of scanning all lines each time.

**Is your Singleton thread-safe?**
Yes: the instance is created when the class loads (`static final`), and the JVM guarantees that happens once and safely. The trade-off is that it is created even if never used, which is fine here because the constructor is cheap.

**Why not use Hibernate/JPA?**
The assignment asks to demonstrate JDBC. Plain JDBC shows connections, prepared statements, result sets and exception handling directly. (I do not use explicit transactions: each DAO method is a single statement, so there is nothing to roll back.)

**Where is the password stored? Is it safe?**
By default MySQL's `root` user has no password on my machine, so nothing is stored. If one is needed it goes in `config.properties`, ignored by git, never in the code. For a real product I would use environment variables or a secret manager.

**What happens if MySQL is down?**
`LibraryController` catches the `DataAccessException` in the background task and shows a message. Search, playback and lyrics keep working.

**How does the visualizer get its data?**
JavaFX's `AudioSpectrumListener` returns magnitudes in dB for each frequency band (48 bands, 60 times per second). I normalize them to 0..1, smooth them in an `AnimationTimer`, and draw bars around a circle with sine and cosine.

**What is CRUD and where is it?**
Create, Read, Update, Delete. For playlists: `create`, `findAll` / `findTracks`, `rename`, `delete` in `PlaylistDao`, implemented with JDBC in `MySqlPlaylistDao` and reachable from the UI.

**Why override `equals` and `hashCode` in `Track`?**
The queue needs to find the current song in a list (`indexOf`). Two `Track` objects for the same Deezer id are the same song even if the preview link differs, so equality is by id. `hashCode` must agree with `equals`, otherwise `HashSet` and `HashMap` would break.

**How does shuffle work without losing the current song?**
`PlayQueue` keeps the original list and a played order. Shuffling copies the list, removes the current song, `Collections.shuffle`s the rest and puts the current song first. Turning shuffle off rebuilds the original order around the current song.

**Why is the queue not in the controller?**
Separation of concerns: the queue is pure logic with no JavaFX, so it is easy to test (12 tests) and the controller stays short.

**Why not store the password directly, or with SHA-256?**
Anyone who reads the database would read every password. SHA-256 is designed to be fast, so an attacker can test billions of guesses per second. PBKDF2 is deliberately slow (120,000 rounds) and uses a random salt per user.

**What is a salt?**
Random bytes added before hashing and stored next to the hash. Same password + different salt = different hash, so one cracked password reveals nothing about the others and precomputed tables do not work.

**Why the same error for a wrong email and a wrong password?**
So the form cannot be used to find out which emails have an account.

**Why `MessageDigest.isEqual` and not `equals`?**
It compares in constant time. `equals` stops at the first different byte, and the time it takes could leak information.

**How do you prevent SQL injection on the login form?**
Only `PreparedStatement`: the email is sent as a parameter, never glued into the SQL text. A test uses `x' OR '1'='1` as email and finds nothing.

**What happens to the playlists when an account is deleted?**
The foreign keys are declared `ON DELETE CASCADE`: MySQL itself deletes the playlists, their tracks and the followed artists. The app asks for the password again before deleting.

**How does the app know which playlists to show?**
`LibraryController` receives the logged-in `User` in its constructor and passes `user.id()` to every `PlaylistDao` call; the SQL has `WHERE user_id = ?`.

**How did you add a column to a database that already existed?**
`CREATE TABLE IF NOT EXISTS` does nothing on an existing table, so `Database.upgradeOldPlaylistTable` asks the JDBC metadata whether `user_id` exists and, if not, runs `ALTER TABLE` once. That is a small manual migration.

**Why is `AuthService` a separate class from `LoginController`?**
Separation of concerns: the controller deals with the screen and threads, the service holds the rules. The service has no JavaFX in it, so it is tested with a fake `UserDao`.

**Why a record for `User`?**
A user never changes after it is loaded. A record gives constructor, accessors, `equals` and `toString` for free; renaming returns a new record (`withDisplayName`).

**What would you improve first?**
Moving the cover image out of the `Track` model, a visible queue list, and for accounts: a lockout after repeated failures and a way to reset a forgotten password.

---

## 12. Cheat sheet: commands

Use `.\mvnw.cmd` in place of `mvn` if Maven is not installed on your machine.

```
mvn javafx:run                                       start the app
mvn javafx:run "-Djavafx.args=C:\music\song.mp3"     start and play a local file
mvn test                                             all tests
mvn clean test                                       rebuild from scratch, then test
```

Keyboard: **Space** play/pause (except while typing), **Esc** quit. Click the central circle to play/pause. Drag anywhere to move the window.

---

## 13. Code reference: every class and what its functions do

Read this the evening before. Order = the order the program runs. For each class: **why it exists**, then its functions.
Vocabulary: *FX thread* = the JavaFX Application Thread (the only one allowed to touch the screen). *Callback* = a function you hand over to be called later.

### 13.1 Startup and screens

**`App`** (`extends Application`): the composition root.
- `main` calls `launch`, which creates the JavaFX runtime and calls `start` on the FX thread.
- `start(stage)`: makes the window transparent and borderless, creates the objects that do not depend on the user (Deezer, LRCLIB, the two DAOs, `AuthService`), creates ONE `Scene` and shows the login screen. The key handler (Space = play/pause, Esc = quit) is installed once; Space is ignored while typing (`isTyping`) or when no player screen exists.
- `showLogin()`: new `LoginView` + `LoginController`, installs window dragging, `scene.setRoot(...)`.
- `showPlayer(user)`: called after a successful login. Builds `MainView`, a new `MediaAudioPlayer`, `PlayerController`, `LibraryController` (with the user) and `ProfileController`, swaps the root, starts the library (top tracks + playlists). Plays the file from the command line if one was given.
- `logout()` / `releasePlayerScreen()`: dispose the audio player, stop the visualizer timer, forget the player screen, show the login again. `stop()` (called by JavaFX at exit) calls `releasePlayerScreen`.
- `askForFile(stage)`: opens a `FileChooser` and returns the chosen `Path` or `null`. It is passed to `LibraryController` as a `Supplier<Path>`.

### 13.2 Accounts (new)

**`model.User`** (record `id, email, displayName`): who is logged in. `withDisplayName` returns a modified copy.

**`auth.PasswordHasher`** (static helper, private constructor)
- `hash(password)`: random salt, PBKDF2 (120,000 rounds), returns `pbkdf2$rounds$salt$hash` as text.
- `verify(password, stored)`: splits the stored text, recomputes the hash with the stored salt and rounds, compares in constant time. Returns `false` for any text that is not in our format (never throws).
- `derive` (private): the PBKDF2 call itself; wipes the password copy from memory afterwards. `encode`: bytes to Base64 text.

**`auth.AuthService`**: the rules of accounts.
- `register(email, displayName, password)`: lower-cases and checks the email (regular expression `[^@\s]+@[^@\s]+\.[^@\s]+`, at most 100 characters), checks the password length (at least 6), uses the part of the email before the @ if the display name is blank, refuses an existing email, stores the hash, returns the `User`.
- `login(email, password)`: finds the account, verifies the password, returns the `User`; otherwise `AuthException("Wrong email or password")` (same message in both cases).
- `changeDisplayName(user, name)`: refuses an empty name, updates, returns the new `User`.
- `changePassword(user, old, new)`: checks the old password first, then the rule for the new one, then stores the new hash.
- `deleteAccount(user, password)`: checks the password, deletes the account (cascade does the rest).
- Private helpers: `requirePassword`, `checkPasswordRule`, `normalizeEmail`, `cleanDisplayName`.

**`dao.UserDao` / `dao.MySqlUserDao`**
- `init` creates the tables (via `Database.initSchema`).
- `create`: inserts the user, reads the generated id, and lets the **first** account adopt playlists that have no owner.
- `findByEmail`: returns `Optional<Account>` (user + hash).
- `updateDisplayName`, `updatePasswordHash` (share the private `executeUpdate`), `delete`.
- `findLikedArtists`, `likeArtist` (duplicate = exception "You already follow ..."), `unlikeArtist`.

**`controller.LoginController`** (implements `LoginActions`)
- `onLogin` / `onRegister`: validate the form quickly, then `runRequest`.
- `runRequest`: disables the form, runs in `Background`: creates the tables once, then calls the auth service. Success: re-enables the form, clears the password fields, calls the `onLoggedIn` callback (`App.showPlayer`). Failure: shows `readableMessage(error)` (user message for `AuthException`, "database unavailable" for `DataAccessException`).

**`view.LoginView`**: the Spotify-style form (logo, title, labeled fields, round button, link to switch mode). `setRegistering(boolean)` switches the same form between "Log in" and "Sign up" (shows or hides the display-name and confirm fields, changes texts); `submit` sends the right action to `LoginActions` (it only checks that the two passwords typed are the same); `showError` (red box), `showInfo`, `setBusy`, `clearPasswords`, `focusEmail` are called by the controller. Looks come from CSS classes (`auth-card`, `auth-field`, `auth-button`...) in `orbit.css`.

**`view.Avatar`**: `Avatar.create(name, size)` draws a round colored picture with the first letter of the name (the color comes from the name's hash, so it is stable). Used for the user and for followed artists.

**`controller.ProfileController`** (implements `ProfileActions`)
- `open` shows the card then `refresh`.
- `refresh`: in the background, loads the playlists, the liked songs and the followed artists into a `Snapshot` record, then fills the page.
- `onChangeName`, `onChangePassword`: call the auth service in the background, write the result in the card.
- `onFollowCurrentArtist`: takes the artist of the current track from `PlayerController` and stores it; `onUnfollowArtist`; `onOpenArtist` calls `LibraryController.onSearch`.
- `onPlayLikedSong` (the liked songs become the play queue), `onUnlikeSong` (removes the song from "Liked Songs", then `LibraryController.onLikesChanged` refreshes the hearts), `onOpenPlaylist` (`LibraryController.openPlaylist`).
- `onLogout`, `onDeleteAccount`: delete (after the password check) then run the logout callback.

**`view.ProfilePanel`**: the full-window profile page. `showProfile(user, likedSongs, playlists, artists)` fills it; private methods build each section (`showLikedSongs` + `songRow`, `showPlaylists`, `showArtists`); `showStatus` shows a short message pill; the `•••` `MenuButton` opens the dialogs `askNewName`, `askPasswordChange`, `askAccountDeletion` (dark, styled by `style(dialog)`).

### 13.2b New features (queue, filters, themes, history, stats)

- **`model.SearchType`** (enum): `SONG`, `ARTIST`, `ALBUM`; `toQuery(text)` builds the Deezer query; `label()` is the chip text. `LibraryPanel` makes one chip per constant and calls `actions.onSearch(type.toQuery(text))`.
- **Queue:** `PlayQueue.upcoming()`, `addToEnd`, `addNext`, `removeUpcoming`, `jumpTo`, `clearUpcoming` (all return new immutable lists internally). `PlayerController.addToQueue / removeFromQueue / jumpTo / clearQueue` call them and `fireQueueChanged()` (Observer) so `LibraryPanel.showQueue` redraws the **Queue** tab. In the "+" menu: Play next, Add to queue.
- **Visualizer styles:** `VisualizerStyle` has `name()` and `draw(..., accent)`. `VisualizerCanvas.cycleStyle()` moves to the next style of its `List<VisualizerStyle>`; `setStyleByName` restores the saved one; `setAccent` gives the theme color.
- **Themes and settings:** `model.Theme` (enum), `model.UserSettings` (record theme + visualizer name), columns `theme` and `visualizer` of `app_user`, `UserDao.findSettings / updateSettings`. `MainView.applyTheme` writes `-orbit-accent` into the root style. `ProfileController.start` loads the settings after login; `onChangeTheme` and the style button save them (`saveSettings`).
- **History and stats:** `play_history` table; `HistoryDao.record` (called by `ProfileController.recordPlay`, an Observer of "a song started"), `findRecent` (one row per song, newest first), `stats` (`ListeningStats`: total plays, different songs, top artists, top songs). `ProfilePanel.showRecent` / `showStats` draw them; the bars are plain `Region`s whose width is proportional to the plays.
- **Profile picture:** `AvatarImages.toSquarePng(file, 256)` (read with `ImageIO`, cut the centered square, scale, write PNG bytes; refuses non-pictures and files over 15 MB with a readable message). `EditProfileDialog` (a `Dialog<Result>`) shows the preview, `FileChooser`, Remove photo, name field; it returns `Result(displayName, newPhoto, removePhoto)` or nothing if cancelled. `ProfileController.onSaveProfile` does everything in one `Background.run` (rename + `userDao.updateAvatar`) then `refresh()`. `Avatar.create(name, size, bytes)` draws the picture in a circle with an `ImagePattern`, or the colored initial if there is none. The picture is read with `UserDao.findAvatar` (a separate query, so login does not load it). `Database.upgradeAvatarColumn` adds the column to an old table.
- **`Database.upgradeSettingsColumns`**: a second small migration (adds the two settings columns to an existing table).

### 13.3 Model (`com.orbit.model`)

- **`Track`**: immutable song. Two factories instead of public constructors: `Track.local(title, artist, cover)` (file on disk, no id) and `Track.remote(id, title, artist, coverUrl, previewUrl, duration)` (Deezer). `isRemote()` tells them apart. `getCover()` downloads the image lazily. `equals`/`hashCode` use the id for online songs. `hasKnownArtist()` is false for "Unknown".
- **`Playlist`**: id + name; `toString` returns the name so a `ComboBox` shows it.
- **`Lyrics`**: sorted list of `LyricLine` (copied defensively). `Lyrics.plain(text)` / `Lyrics.empty()` factories. `indexAt(seconds)` = **binary search** for the line being sung. `plainText()` joins the lines with a stream.
- **`LyricLine`** (record `time, text`).
- **`PlayQueue`**: `setTracks(list, current)` (the list on screen becomes the queue), `current`, `next` (stops at the end), `advanceOnEnd` (also applies repeat-all), `previous`, `setShuffle` (rebuilds the order with the current song first), `cycleRepeatMode` (OFF → ALL → ONE, `RepeatMode` is an enum with a `next()` method), `rebuildOrder` (private).

### 13.4 Audio (`com.orbit.audio`)

- **`AudioPlayer`** (interface): `load`, `play`, `pause`, `stop`, `seek(fraction)`, `setVolume`, `dispose`, and the `add...Listener` methods (Observer).
- **`MediaAudioPlayer`**: `load(URI)` creates a JavaFX `Media` and `MediaPlayer`, asks for 48 spectrum bands about 60 times per second, and connects four callbacks: spectrum, current time, end of media, error. `play`/`pause`/`stop` also tell listeners (`setPlaying`), and `pause`/`stop` send an all-zero spectrum so the bars fall. `seek` converts a 0..1 fraction to seconds. `buildTrack` reads the ID3 tags (title, artist, album picture) of a local file. `fire...` methods loop over the listener lists.
- **`SpectrumListener`**: the Observer interface `onSpectrum(float[])`.
- **`SpectrumNormalizer`**: `normalize(dB)` maps -60..0 dB to 0..1; `normalizeAll` does it for a whole array.
- **`PlaybackPosition`** (record `current, total`): `fraction()` for the progress bar; `format(seconds)` makes `m:ss`.

### 13.5 Controllers

- **`PlayerController`**: `openLocal(file)` (local MP3: queue cleared), `playFromList(track, list)` (list becomes queue), `playTrack` (asks Deezer for a fresh link if the track came from the database), `togglePlay`, `next`, `previous` (after 3 s of a song, "previous" restarts it), `getCurrentTrack`. Private: `startRemote` (cover, mini-player, lyrics request, then load + play), `onPosition` (updates progress and lyrics), `onSongEnded` (repeat-one, or next in queue), `onLocalTrack`, `onReady`, `requestLyrics` (background + request counter), `forDisplay` (synced lyrics of a preview become plain text), `resetForNewSong` (increments the counters so stale answers are ignored), `keyOf`.
- **`LibraryController`**: `start` (top tracks + `refreshPlaylists`), then the `LibraryActions` methods: `onSearch` (restarts the `TrackSearchService`), `onTrackChosen`, `onOpenFile`, `onToggleLike` (the heart of a row), `onAddToPlaylist`, `onRemoveFromPlaylist`, `onPlaylistSelected`, `onRenamePlaylist`, `onCreatePlaylist`, `onDeletePlaylist`. The heart: `toggleLike`, `updateLikeState`, `findLikedPlaylist`, `containsTrack`. `refreshPlaylists(selectId, initDatabase)` reloads the combo box (and creates "Favorites" on the first run).

### 13.6 Services, lyrics, visualizer

- **`Background.run(work, onSuccess, onError)`**: wraps `work` in a JavaFX `Task`, runs it in a daemon thread pool, calls the callbacks on the FX thread.
- **`TrackSearchService`** (`Service`): `queryProperty()` holds the text; `createTask()` builds a task that calls `MusicSource.search`.
- **`MusicSource`** (interface, Strategy): `search`, `topTracks`, `findById`. **`DeezerMusicSource`**: `get(url)` sends the HTTP request; `parseSearch` / `parseTrack` (static, unit tested) turn JSON into `Track`s with Jackson records and a stream (`filter` those with a preview, `map` to `Track`).
- **`LrcLibService`** (implements `LyricsSource`): `find` tries an exact lookup (`parseExact`), then a search where `parseBestOfSearch` keeps the entry whose duration is closest (`min` with a comparator). Prefers synced lyrics, falls back to plain text.
- **`LyricsFinder`**: `find(file, title, artist, duration)`: `readSiblingLrc` (a `.lrc` next to the mp3, read with `Files`), otherwise the online source.
- **`LrcParser.parse`**: regex `[mm:ss.xx]`; one line can have several timestamps (`flatMap`); metadata tags like `[ar:...]` are ignored. **`TitleCleaner.clean`**: removes "(feat. ...)", "- Radio Edit" etc. with regular expressions.
- **`VisualizerStyle`** (interface) / **`RadialBarsStyle.draw`**: for each band, an angle → `cos`/`sin` → a line from the circle outward; mirrored left/right.

### 13.7 Views (`com.orbit.view`)

- **`MainView`** (`StackPane`): stacks star field, visualizer, lyrics, library, mini-player, message line, user name chip, close cross, and (on top) the profile card. `applySpaceLook` is the shared gradient + rounded corners. `showMessage` shows a text for 6 seconds (`PauseTransition`).
- **`VisualizerCanvas`** (`Canvas`): `onSpectrum` stores the newest values; an `AnimationTimer` calls `smooth` (fast rise, slow fall) and `render` each frame; `setStyle` changes the Strategy; `isOnCover` is used for the click-to-pause; `stopAnimation` is used on logout.
- **`LyricsPane`**: `setLyrics`, `showMessage`, `showTime(seconds)` (finds the index with binary search and re-renders only when it changed), `render`, `setPlainMode`.
- **`MiniPlayer`**: `showTrack`, `showPosition`, `setPlaying`, `showLiked`, `showRepeat`, and one `setOn...` per button (callbacks given by the controller). The icons are drawn with shapes (`playIcon`, ...).
- **`LibraryPanel`**: two tabs (Search / Playlists), a `ListView` with a custom `TrackCell` (title, artist, a heart button and a "+" button that opens a menu of your playlists, or a cross in the Playlists tab), and buttons. `setLikedIds` fills the hearts. It never does the work itself: it calls `LibraryActions`. `showSearchResults`, `showPlaylists`, `showPlaylistTracks` are called by the controller.
- **`StarField`**: draws 100+ random dots once (fixed seed). **`WindowDragHandler`**: moves the borderless window while the mouse is dragged; `ignoreDragOn` excludes some nodes.

### 13.8 Database

- **`Database`** (Singleton, implements `ConnectionProvider`): reads `config.properties` once; `getConnection()` opens a new JDBC connection; `initSchema(connections)` runs `schema.sql` statement by statement, then `upgradeOldPlaylistTable` (migration).
- **`schema.sql`**: `app_user` (login `email`), `playlist` (with `user_id`), `playlist_track`, `liked_artist`. All foreign keys cascade on delete.
- **`MySqlPlaylistDao`**: `create(userId, name)`, `rename`, `findAll(userId)`, `findTracks`, `addTrack` (computes `sort_order` in the same SQL statement), `removeTrack`, `delete`. Every method: `PreparedStatement` + try-with-resources + translation of `SQLException` into `DataAccessException`.

### 13.9 Three habits that explain most of the code

1. **Never block the FX thread**: anything slow is `Background.run(work, onSuccess, onError)`.
2. **View reports, controller decides**: a view has `setOn...` or an `Actions` interface; it never imports a DAO or a service.
3. **Interfaces at the borders**: `AudioPlayer`, `MusicSource`, `PlaylistDao`, `UserDao`, `LyricsSource`, `VisualizerStyle`. That is what makes tests with fakes possible.
