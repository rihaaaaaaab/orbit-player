package com.orbit.view;

import com.orbit.model.Theme;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Cursor;
import javafx.scene.control.Tooltip;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * The whole window content: space background, visualizer, lyrics (left), library (right),
 * mini-player (bottom left), message line and close button.
 *
 * <p><b>Pattern:</b> MVC "View". It only builds and shows things; it contains no
 * playback logic. When the user clicks the circle, it calls a {@link Runnable}
 * given by the controller (it does not know what that Runnable does).
 *
 * <p><b>Java concept:</b> {@link StackPane} stacks children on top of each other
 * (first child = at the back); {@code setAlignment} and {@code setMargin} place each one.
 */
public class MainView extends StackPane {

    public static final double WIDTH = 1100;
    public static final double HEIGHT = 640;
    private static final double CORNER_RADIUS = 40;

    private final VisualizerCanvas visualizer = new VisualizerCanvas(WIDTH, HEIGHT);
    private final MiniPlayer miniPlayer = new MiniPlayer();
    private final LyricsPane lyricsPane = new LyricsPane();
    private final LibraryPanel libraryPanel = new LibraryPanel();
    private final ProfilePanel profilePanel = new ProfilePanel();
    private final Label styleButton = new Label();
    private Consumer<String> onVisualizerChanged = name -> { };
    private String baseStyle; // the background style, to which the theme variables are added
    private final StackPane userChip = new StackPane(); // holds the avatar; rebuilt when the name changes
    private final Label messageLabel = new Label();
    private final PauseTransition messageTimer = new PauseTransition(Duration.seconds(6));
    private Runnable onTogglePlay = () -> { };
    private Runnable onOpenProfile = () -> { };

    public MainView() {
        setPrefSize(WIDTH, HEIGHT);
        applySpaceLook(this);

        Label close = new Label("✕"); // the "X" character
        close.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 18px; -fx-cursor: hand;");
        close.setOnMouseClicked(e -> Platform.exit());
        StackPane.setAlignment(close, Pos.TOP_RIGHT);
        StackPane.setMargin(close, new Insets(22, 28, 0, 0));

        // The logged-in user's round avatar (first letter of the name): a click opens the profile.
        userChip.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        userChip.setCursor(Cursor.HAND);
        userChip.setOnMouseClicked(e -> onOpenProfile.run());
        WindowDragHandler.ignoreDragOn(userChip);
        StackPane.setAlignment(userChip, Pos.TOP_RIGHT);
        StackPane.setMargin(userChip, new Insets(14, 62, 0, 0));

        // Top left: a small button that switches the look of the visualizer (Bars, Wave, Dots, Pulse).
        styleButton.getStyleClass().add("style-button");
        styleButton.setOnMouseClicked(e -> {
            String name = visualizer.cycleStyle();
            styleButton.setText("◐  " + name);
            onVisualizerChanged.accept(name);
        });
        styleButton.setText("◐  " + visualizer.getStyleName());
        WindowDragHandler.ignoreDragOn(styleButton);
        StackPane.setAlignment(styleButton, Pos.TOP_LEFT);
        StackPane.setMargin(styleButton, new Insets(22, 0, 0, 28));

        StackPane.setAlignment(lyricsPane, Pos.CENTER_LEFT);
        StackPane.setMargin(lyricsPane, new Insets(0, 0, 150, 36));

        StackPane.setAlignment(libraryPanel, Pos.CENTER_RIGHT);
        StackPane.setMargin(libraryPanel, new Insets(0, 24, 0, 0));

        StackPane.setAlignment(miniPlayer, Pos.BOTTOM_LEFT);
        StackPane.setMargin(miniPlayer, new Insets(0, 0, 28, 28));

        messageLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.75); -fx-font-size: 13px;");
        messageLabel.setMaxWidth(560);
        messageLabel.setWrapText(true);
        messageLabel.setMouseTransparent(true);
        StackPane.setAlignment(messageLabel, Pos.BOTTOM_CENTER);
        StackPane.setMargin(messageLabel, new Insets(0, 0, 14, 0));
        messageTimer.setOnFinished(e -> messageLabel.setText(""));

        getChildren().addAll(new StarField(WIDTH, HEIGHT), visualizer, lyricsPane, libraryPanel,
                miniPlayer, messageLabel, styleButton, userChip, close, profilePanel); // profilePanel last = on top

        // Click on the central circle = play/pause. isStillSincePress() is false when the
        // user was dragging the window, so dragging never toggles playback by accident.
        visualizer.setOnMouseClicked(e -> {
            if (e.isStillSincePress() && visualizer.isOnCover(e.getX(), e.getY())) {
                onTogglePlay.run();
            }
        });
    }

    /**
     * The look shared by every screen (login and player): dark space gradient and rounded
     * corners. A static helper so the two views do not copy the same code.
     */
    static void applySpaceLook(Region screen) {
        // Dark purple/blue glow in the middle fading to near-black (CSS gradient)
        screen.setStyle("-fx-background-color: radial-gradient(center 50% 50%, radius 75%, #1c1548 0%, #05050c 100%);"
                + "-fx-background-radius: " + CORNER_RADIUS + ";");

        clipRounded(screen);
    }

    /** The window is transparent, so every screen is cut to a rounded rectangle. */
    static void clipRounded(Region screen) {
        Rectangle clip = new Rectangle(WIDTH, HEIGHT);
        clip.setArcWidth(CORNER_RADIUS * 2);
        clip.setArcHeight(CORNER_RADIUS * 2);
        screen.setClip(clip);
    }

    public VisualizerCanvas getVisualizer() {
        return visualizer;
    }

    public MiniPlayer getMiniPlayer() {
        return miniPlayer;
    }

    public LyricsPane getLyricsPane() {
        return lyricsPane;
    }

    public LibraryPanel getLibraryPanel() {
        return libraryPanel;
    }

    /** What happens when the user switches the visualizer look (the controller saves the choice). */
    public void setOnVisualizerChanged(Consumer<String> action) {
        this.onVisualizerChanged = action;
    }

    /** Selects a visualizer look by name (from the saved settings). */
    public void showVisualizer(String name) {
        visualizer.setStyleByName(name);
        styleButton.setText("◐  " + visualizer.getStyleName());
    }

    /**
     * Applies an accent color to the whole screen. The CSS file uses the looked-up colors
     * {@code -orbit-accent} and {@code -orbit-accent-soft}; here we give them a value on this
     * node, and every child inherits it. The visualizer is a Canvas (not CSS), so it is told directly.
     */
    public void applyTheme(Theme theme) {
        if (baseStyle == null) {
            baseStyle = getStyle();
        }
        setStyle(baseStyle + "-orbit-accent: " + theme.hex() + "; -orbit-accent-soft: " + theme.softCss() + ";");
        visualizer.setAccent(theme.accent());
    }

    public ProfilePanel getProfilePanel() {
        return profilePanel;
    }

    /** What happens when the user clicks their name (the controller loads the data, then shows the card). */
    public void setOnOpenProfile(Runnable action) {
        this.onOpenProfile = action;
    }

    /** Shows the name of the logged-in user at the top right. */
    public void showUser(String displayName, byte[] pictureBytes) {
        userChip.getChildren().setAll(Avatar.create(displayName, 34, pictureBytes));
        Tooltip.install(userChip, new Tooltip(displayName + " (profile)"));
    }

    /** One action for both ways of toggling: the circle and the mini-player button. */
    public void setOnTogglePlay(Runnable action) {
        this.onTogglePlay = action;
        miniPlayer.setOnTogglePlay(action);
    }

    /** Shows a short message at the bottom of the window; it disappears after a few seconds. */
    public void showMessage(String message) {
        messageLabel.setText(message);
        messageTimer.playFromStart();
    }
}
