package com.orbit.view;

import com.orbit.audio.PlaybackPosition;
import com.orbit.model.PlayQueue.RepeatMode;
import com.orbit.model.Track;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/**
 * Small player panel at the bottom left: cover, title, artist, like button, progress bar,
 * previous / play-pause / next, shuffle, repeat and volume.
 *
 * <p><b>Patterns / concepts:</b>
 * <ul>
 *   <li><b>MVC View:</b> it only displays and reports user actions. It does not
 *       know about audio: it gets callbacks ({@link Runnable}, {@link DoubleConsumer},
 *       {@link Consumer}) from the controller.</li>
 *   <li><b>Composition:</b> the panel is built from smaller nodes (HBox, VBox, Slider...).</li>
 *   <li><b>Encapsulation:</b> all nodes are private; other classes use the
 *       {@code show...} and {@code setOn...} methods.</li>
 * </ul>
 */
public class MiniPlayer extends VBox {

    /** A heart outline (Material Design icon path, 24x24). */
    private static final String HEART_PATH = "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3"
            + "c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5"
            + "c0 3.78-3.4 6.86-8.55 11.54L12 21.35z";

    private final StackPane coverFrame = new StackPane();
    private final ImageView coverView = new ImageView();
    private final Label title = new Label("Orbit Player");
    private final Label artist = new Label("Nothing playing");
    private final Button likeButton = new Button();
    private final Button playButton = new Button();
    private final Button previousButton = new Button();
    private final Button nextButton = new Button();
    private final ToggleButton shuffleButton = new ToggleButton("Shuffle");
    private final ToggleButton repeatButton = new ToggleButton("Repeat: off");
    private final Slider progress = new Slider(0, 1, 0);
    private final Label currentTime = new Label("0:00");
    private final Label totalTime = new Label("0:00");
    private final Slider volume = new Slider(0, 1, 0.8);

    private boolean updatingProgress; // true while WE move the slider (not the user)
    private Runnable onTogglePlay = () -> { };
    private Runnable onPrevious = () -> { };
    private Runnable onNext = () -> { };
    private Runnable onRepeat = () -> { };
    private Runnable onLike = () -> { };
    private Consumer<Boolean> onShuffle = on -> { };
    private DoubleConsumer onSeek = fraction -> { };
    private DoubleConsumer onVolume = value -> { };

    public MiniPlayer() {
        setSpacing(10);
        setPadding(new Insets(14));
        setPrefWidth(360);
        setMaxWidth(360);
        setMaxHeight(USE_PREF_SIZE);
        setStyle("-fx-background-color: rgba(10,8,30,0.65);"
                + "-fx-background-radius: 18;"
                + "-fx-border-color: rgba(255,255,255,0.12); -fx-border-radius: 18;");

        getChildren().addAll(buildTopRow(), buildProgressRow(), buildControlsRow(), buildVolumeRow());

        // Slider -> controller. The flag stops the loop "player moves slider -> slider seeks player".
        progress.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingProgress) {
                onSeek.accept(newValue.doubleValue());
            }
        });
        volume.valueProperty().addListener((obs, oldValue, newValue) -> onVolume.accept(newValue.doubleValue()));
        playButton.setOnAction(e -> onTogglePlay.run());
        previousButton.setOnAction(e -> onPrevious.run());
        nextButton.setOnAction(e -> onNext.run());
        likeButton.setOnAction(e -> onLike.run());
        shuffleButton.setOnAction(e -> onShuffle.accept(shuffleButton.isSelected()));
        repeatButton.setOnAction(e -> onRepeat.run()); // the controller then calls showRepeat(...)
        setPlaying(false); // start with the "play" icon
        showLiked(false);

        bindFilledTrack(progress);
        bindFilledTrack(volume);
        // Dragging a slider or a button must not move the window. Also: no keyboard focus,
        // so the space bar keeps meaning "play/pause" for the whole window.
        Node[] controls = {progress, volume, playButton, previousButton, nextButton,
                shuffleButton, repeatButton, likeButton};
        WindowDragHandler.ignoreDragOn(controls);
        for (Node control : controls) {
            control.setFocusTraversable(false);
        }
    }

    // ----- Layout -----

    private HBox buildTopRow() {
        coverFrame.setPrefSize(56, 56);
        coverFrame.setMinSize(56, 56);
        coverFrame.setMaxSize(56, 56);
        coverFrame.setStyle("-fx-background-color: #2a2060; -fx-background-radius: 28;");
        coverFrame.setClip(new Circle(28, 28, 28)); // round cover
        coverView.setFitWidth(56);
        coverView.setFitHeight(56);
        coverFrame.getChildren().add(coverView);

        title.setStyle("-fx-text-fill: white; -fx-font-size: 15px; -fx-font-weight: bold;");
        artist.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 12px;");
        VBox texts = new VBox(3, title, artist);
        texts.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(texts, Priority.ALWAYS);

        likeButton.setStyle("-fx-background-color: transparent; -fx-cursor: hand; -fx-padding: 4;");

        HBox row = new HBox(12, coverFrame, texts, likeButton);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox buildProgressRow() {
        String timeStyle = "-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 11px;";
        currentTime.setStyle(timeStyle);
        totalTime.setStyle(timeStyle);
        HBox.setHgrow(progress, Priority.ALWAYS);
        HBox row = new HBox(8, currentTime, progress, totalTime);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private HBox buildControlsRow() {
        shuffleButton.getStyleClass().add("mini-toggle");
        repeatButton.getStyleClass().add("mini-toggle");

        String roundStyle = "-fx-background-color: transparent; -fx-cursor: hand; -fx-padding: 8;";
        previousButton.setGraphic(previousIcon());
        previousButton.setStyle(roundStyle);
        nextButton.setGraphic(nextIcon());
        nextButton.setStyle(roundStyle);
        playButton.setStyle("-fx-background-color: rgba(255,255,255,0.15); -fx-background-radius: 20;"
                + "-fx-cursor: hand; -fx-min-width: 40; -fx-min-height: 40;");

        HBox row = new HBox(8, shuffleButton, previousButton, playButton, nextButton, repeatButton);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private HBox buildVolumeRow() {
        Label label = new Label("Vol");
        label.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 11px;");
        volume.setPrefWidth(110);
        HBox row = new HBox(8, label, volume);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ----- Called by the controller -----

    public void showTrack(Track track) {
        title.setText(track.getTitle());
        artist.setText(track.getArtist());
        Image cover = track.getCover();
        coverView.setImage(cover);
        coverView.setViewport(null);
        if (cover == null) {
            return;
        }
        if (cover.getProgress() >= 1.0) {
            cropToSquare(cover);
        } else {
            // An online cover is still downloading: crop it when it arrives.
            cover.progressProperty().addListener((obs, oldValue, progressNow) -> {
                if (progressNow.doubleValue() >= 1.0 && coverView.getImage() == cover) {
                    cropToSquare(cover);
                }
            });
        }
    }

    /** Shows the centered square of the picture so it is not stretched. */
    private void cropToSquare(Image cover) {
        double side = Math.min(cover.getWidth(), cover.getHeight());
        if (side > 0) {
            coverView.setViewport(new Rectangle2D((cover.getWidth() - side) / 2,
                    (cover.getHeight() - side) / 2, side, side));
        }
    }

    public void showPosition(PlaybackPosition position) {
        currentTime.setText(PlaybackPosition.format(position.current()));
        totalTime.setText(PlaybackPosition.format(position.total()));
        if (!progress.isValueChanging()) { // do not fight the user's finger while dragging
            updatingProgress = true;
            progress.setValue(position.fraction());
            updatingProgress = false;
        }
    }

    public void setPlaying(boolean playing) {
        playButton.setGraphic(playing ? pauseIcon() : playIcon());
    }

    /** Filled red heart when the song is liked, outline otherwise. */
    public void showLiked(boolean liked) {
        SVGPath heart = new SVGPath();
        heart.setContent(HEART_PATH);
        heart.setScaleX(0.8);
        heart.setScaleY(0.8);
        heart.setFill(liked ? Color.web("#ff4d6d") : Color.TRANSPARENT);
        heart.setStroke(liked ? Color.web("#ff4d6d") : Color.color(1, 1, 1, 0.7));
        heart.setStrokeWidth(1.6);
        likeButton.setGraphic(heart);
    }

    public void showRepeat(RepeatMode mode) {
        repeatButton.setText("Repeat: " + mode.name().toLowerCase());
        repeatButton.setSelected(mode != RepeatMode.OFF);
    }

    public double getVolume() {
        return volume.getValue();
    }

    public void setOnTogglePlay(Runnable action) {
        this.onTogglePlay = action;
    }

    public void setOnPrevious(Runnable action) {
        this.onPrevious = action;
    }

    public void setOnNext(Runnable action) {
        this.onNext = action;
    }

    public void setOnShuffle(Consumer<Boolean> action) {
        this.onShuffle = action;
    }

    public void setOnRepeat(Runnable action) {
        this.onRepeat = action;
    }

    public void setOnLike(Runnable action) {
        this.onLike = action;
    }

    public void setOnSeek(DoubleConsumer action) {
        this.onSeek = action;
    }

    public void setOnVolume(DoubleConsumer action) {
        this.onVolume = action;
    }

    // ----- Icons: drawn with shapes, because font glyphs are missing on some systems -----

    private static Node playIcon() {
        Polygon triangle = new Polygon(0, 0, 0, 14, 12, 7);
        triangle.setFill(Color.WHITE);
        return triangle;
    }

    private static Node pauseIcon() {
        return new HBox(3, new Rectangle(4, 14, Color.WHITE), new Rectangle(4, 14, Color.WHITE));
    }

    private static Node previousIcon() {
        Polygon triangle = new Polygon(10, 0, 0, 6, 10, 12);
        triangle.setFill(Color.WHITE);
        return new HBox(1, new Rectangle(2, 12, Color.WHITE), triangle);
    }

    private static Node nextIcon() {
        Polygon triangle = new Polygon(0, 0, 10, 6, 0, 12);
        triangle.setFill(Color.WHITE);
        return new HBox(1, triangle, new Rectangle(2, 12, Color.WHITE));
    }

    // ----- Styling helper -----

    /**
     * JavaFX sliders have no "filled part" by default. We paint the track with a
     * gradient whose white part grows with the slider value.
     */
    private static void bindFilledTrack(Slider slider) {
        Runnable update = () -> {
            Node track = slider.lookup(".track");
            if (track != null) {
                double percent = (slider.getValue() - slider.getMin()) / (slider.getMax() - slider.getMin()) * 100;
                track.setStyle(String.format(java.util.Locale.ROOT,
                        "-fx-background-color: linear-gradient(to right, white %1$.1f%%, rgba(255,255,255,0.25) %1$.1f%%);",
                        percent));
            }
        };
        slider.valueProperty().addListener((obs, oldValue, newValue) -> update.run());
        slider.skinProperty().addListener((obs, oldSkin, newSkin) -> update.run());
    }
}
