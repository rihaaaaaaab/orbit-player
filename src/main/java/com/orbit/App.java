package com.orbit;

import com.orbit.audio.AudioPlayer;
import com.orbit.audio.MediaAudioPlayer;
import com.orbit.controller.LibraryController;
import com.orbit.controller.PlayerController;
import com.orbit.auth.AuthService;
import com.orbit.controller.LoginController;
import com.orbit.controller.ProfileController;
import com.orbit.dao.HistoryDao;
import com.orbit.dao.MySqlHistoryDao;
import com.orbit.dao.MySqlPlaylistDao;
import com.orbit.dao.MySqlUserDao;
import com.orbit.dao.UserDao;
import com.orbit.dao.PlaylistDao;
import com.orbit.db.Database;
import com.orbit.lyrics.LyricsFinder;
import com.orbit.service.DeezerMusicSource;
import com.orbit.service.LrcLibService;
import com.orbit.service.MusicSource;
import com.orbit.model.User;
import com.orbit.view.LoginView;
import com.orbit.view.MainView;
import com.orbit.view.WindowDragHandler;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * Application entry point. It creates every object and connects them (the "composition root").
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>Inheritance:</b> we extend {@link Application} and override {@code start}, which
 *       JavaFX calls on its own thread (the "JavaFX Application Thread").</li>
 *   <li><b>Dependency injection:</b> this is the only place that says "use Deezer, use MySQL".
 *       Everything else receives interfaces.</li>
 * </ul>
 *
 * <p>The window shows the login screen first. After a successful login the player screen is
 * built for that user; "Log out" throws it away and shows the login screen again.
 *
 * <p>Usage: {@code mvn javafx:run}, optionally with a file to play at once:
 * {@code mvn javafx:run "-Djavafx.args=C:\music\song.mp3"}.
 */
public class App extends Application {

    // What is on screen right now (null when the login screen is shown).
    private AudioPlayer player;
    private PlayerController playerController;
    private MainView mainView;

    private Stage stage;
    private Scene scene;
    private AuthService authService;
    private UserDao userDao;
    private PlaylistDao playlistDao;
    private HistoryDao historyDao;
    private MusicSource musicSource;
    private LyricsFinder lyricsFinder;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        // TRANSPARENT = no title bar, no borders, and the scene background can be see-through.
        stage.initStyle(StageStyle.TRANSPARENT);

        // Objects that do not depend on who is logged in are created once (interfaces on the
        // left, implementations on the right).
        musicSource = new DeezerMusicSource();
        lyricsFinder = new LyricsFinder(new LrcLibService());
        playlistDao = new MySqlPlaylistDao(Database.getInstance());
        userDao = new MySqlUserDao(Database.getInstance());
        historyDao = new MySqlHistoryDao(Database.getInstance());
        authService = new AuthService(userDao);

        // The scene is created once; we only swap its root: login screen <-> player screen.
        scene = new Scene(new LoginView(), MainView.WIDTH, MainView.HEIGHT);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(getClass().getResource("/orbit.css").toExternalForm());
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.SPACE && playerController != null && !isTyping(scene.getFocusOwner())) {
                playerController.togglePlay();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                Platform.exit();
            }
        });
        stage.setScene(scene);
        stage.setTitle("Orbit Player");

        showLogin();
        stage.show();
    }

    /** Shows the login screen. Also used after "Log out" and after "Delete account". */
    private void showLogin() {
        LoginView loginView = new LoginView();
        new LoginController(loginView, authService, userDao, this::showPlayer);
        WindowDragHandler.install(loginView, stage);
        scene.setRoot(loginView);
        loginView.focusEmail();
    }

    /** Builds the whole player screen for this user (a fresh one each time someone logs in). */
    private void showPlayer(User user) {
        MainView view = new MainView();
        mainView = view;
        WindowDragHandler.install(view, stage);

        player = new MediaAudioPlayer();
        playerController = new PlayerController(player, view, musicSource, lyricsFinder);
        LibraryController libraryController = new LibraryController(
                view, musicSource, playlistDao, user, playerController, () -> askForFile(stage));
        ProfileController profileController = new ProfileController(view, user, authService, userDao, playlistDao,
                historyDao, playerController, libraryController, this::logout);
        profileController.start(); // theme + visualizer look of this user

        scene.setRoot(view);
        view.getLibraryPanel().focusSearch();
        libraryController.start();

        // A file given on the command line is played immediately.
        List<String> args = getParameters().getRaw();
        if (!args.isEmpty()) {
            playerController.openLocal(Path.of(args.get(0)));
        }
    }

    /** Stops the music and the animation, throws the player screen away, shows the login screen. */
    private void logout() {
        releasePlayerScreen();
        showLogin();
    }

    private void releasePlayerScreen() {
        if (player != null) {
            player.dispose(); // free the native audio resources
            player = null;
        }
        if (mainView != null) {
            mainView.getVisualizer().stopAnimation();
            mainView = null;
        }
        playerController = null;
    }

    /** The space bar must type a space in a text field, not pause the music. */
    private static boolean isTyping(Node focused) {
        return focused instanceof TextInputControl || focused instanceof ComboBoxBase;
    }

    private Path askForFile(Stage owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose an MP3 file");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Audio files", "*.mp3", "*.wav", "*.m4a"));
        File selected = chooser.showOpenDialog(owner);
        return selected == null ? null : selected.toPath();
    }

    @Override
    public void stop() {
        releasePlayerScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
