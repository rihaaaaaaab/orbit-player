package com.orbit.view;

import com.orbit.model.Lyrics;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

/**
 * Large white lyrics on the left. Two modes:
 * <ul>
 *   <li><b>Synced:</b> the current line in the middle, big and bold, with a few lines before
 *       and after it, fading out.</li>
 *   <li><b>Plain:</b> lyrics without timing (online songs): a scrollable text.</li>
 * </ul>
 *
 * <p><b>Java concepts:</b> MVC view (it only shows what it is told), an array of labels,
 * and a tiny cache ({@code shownIndex}) so the labels are only rewritten when the current
 * line really changes, not 60 times per second.
 */
public class LyricsPane extends VBox {

    /** Number of lines shown before and after the current one. */
    private static final int AROUND = 3;
    private static final double WIDTH = 310;
    private static final double PLAIN_HEIGHT = 330;

    private static final String CURRENT_STYLE =
            "-fx-text-fill: white; -fx-font-size: 30px; -fx-font-weight: bold;";
    private static final String MESSAGE_STYLE =
            "-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 16px; -fx-font-weight: normal;";
    private static final String OTHER_STYLE = "-fx-text-fill: white; -fx-font-size: 19px;";

    private final Label[] labels = new Label[2 * AROUND + 1];
    private final ScrollPane plainView = new ScrollPane();
    private final Label plainLabel = new Label();
    private Lyrics lyrics = Lyrics.empty();
    private int shownIndex = Integer.MIN_VALUE;
    private double lastSeconds;

    public LyricsPane() {
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(14);
        setPrefWidth(WIDTH);
        setMaxWidth(WIDTH);
        setMaxHeight(USE_PREF_SIZE);
        setPickOnBounds(false); // the empty space around the lyrics does not catch the mouse

        for (int i = 0; i < labels.length; i++) {
            Label label = new Label();
            label.setWrapText(true);
            label.setMaxWidth(WIDTH);
            label.setMouseTransparent(true); // never steals clicks or drags
            int distance = Math.abs(i - AROUND);
            label.setStyle(distance == 0 ? CURRENT_STYLE : OTHER_STYLE);
            label.setOpacity(distance == 0 ? 1.0 : 0.6 - 0.18 * (distance - 1)); // 0.6, 0.42, 0.24
            labels[i] = label;
        }
        getChildren().addAll(labels);

        // Plain mode: a transparent scroll pane with one long, wrapped label.
        plainLabel.setWrapText(true);
        plainLabel.setMaxWidth(WIDTH - 24);
        plainLabel.setStyle("-fx-text-fill: white; -fx-font-size: 17px; -fx-line-spacing: 4px;");
        plainView.setContent(plainLabel);
        plainView.setFitToWidth(true);
        plainView.setPrefSize(WIDTH, PLAIN_HEIGHT);
        plainView.setMaxSize(WIDTH, PLAIN_HEIGHT);
        plainView.getStyleClass().add("lyrics-scroll");
        plainView.setFocusTraversable(false);
        WindowDragHandler.ignoreDragOn(plainView);
        getChildren().add(plainView);
        setPlainMode(false);
    }

    /** Shows these lyrics: synced ones follow the music, plain ones can be scrolled. */
    public void setLyrics(Lyrics newLyrics) {
        if (!newLyrics.isSynced()) {
            this.lyrics = Lyrics.empty(); // nothing to follow in time
            plainLabel.setText("Lyrics (not synced)\n\n" + newLyrics.plainText());
            plainView.setVvalue(0);
            setPlainMode(true);
            return;
        }
        setPlainMode(false);
        this.lyrics = newLyrics;
        render(lyrics.indexAt(lastSeconds));
    }

    /** Replaces the lyrics by one short message (for example "No lyrics found"). */
    public void showMessage(String message) {
        setPlainMode(false);
        this.lyrics = Lyrics.empty();
        shownIndex = Integer.MIN_VALUE;
        for (Label label : labels) {
            label.setText("");
        }
        Label middle = labels[AROUND];
        middle.setText(message);
        middle.setStyle(MESSAGE_STYLE);
    }

    /** Called about 10 times per second with the playback time. */
    public void showTime(double seconds) {
        lastSeconds = seconds;
        if (lyrics.isEmpty()) {
            return;
        }
        int index = lyrics.indexAt(seconds);
        if (index != shownIndex) { // only redraw when the current line changes
            render(index);
        }
    }

    private void setPlainMode(boolean plain) {
        for (Label label : labels) {
            label.setVisible(!plain);
            label.setManaged(!plain);
        }
        plainView.setVisible(plain);
        plainView.setManaged(plain);
    }

    private void render(int index) {
        shownIndex = index;
        for (int i = 0; i < labels.length; i++) {
            int lineIndex = index + (i - AROUND);
            String text = lineIndex >= 0 && lineIndex < lyrics.size() ? lyrics.get(lineIndex).text() : "";
            if (text.isBlank() && i == AROUND && !lyrics.isEmpty()) {
                text = "♪"; // ♪ shown during an instrumental part
            }
            labels[i].setText(text);
        }
        labels[AROUND].setStyle(CURRENT_STYLE);
    }
}
