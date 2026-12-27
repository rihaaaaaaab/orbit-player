package com.orbit.view;

import com.orbit.audio.SpectrumListener;
import com.orbit.visualizer.DotsStyle;
import com.orbit.visualizer.PulseRingsStyle;
import com.orbit.visualizer.RadialBarsStyle;
import com.orbit.visualizer.WaveStyle;
import com.orbit.visualizer.VisualizerStyle;
import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.util.List;

/**
 * The center of the widget: the circle (album cover placeholder) and the bars.
 *
 * <p><b>Patterns / concepts:</b>
 * <ul>
 *   <li><b>Observer:</b> implements {@link SpectrumListener}, so the player can push
 *       new spectrum data to it.</li>
 *   <li><b>Strategy:</b> delegates the drawing of the bars to a {@link VisualizerStyle}.</li>
 *   <li><b>Inheritance:</b> extends {@link Canvas}, a JavaFX node we can draw on.</li>
 *   <li><b>Animation loop:</b> {@link AnimationTimer} calls {@code handle} before every
 *       frame (~60 times per second). Data arrival and drawing are separated: the
 *       listener only stores numbers; the timer does the drawing and smoothing.</li>
 * </ul>
 */
public class VisualizerCanvas extends Canvas implements SpectrumListener {

    private static final double COVER_RADIUS = 90;

    /** All the looks the user can cycle through (Strategy objects, created once). */
    private final List<VisualizerStyle> styles = List.of(
            new RadialBarsStyle(), new WaveStyle(), new DotsStyle(), new PulseRingsStyle());
    private VisualizerStyle style = styles.get(0);
    private Color accent = Color.web("#8b6cff");
    private float[] target = new float[0]; // latest values received from the player
    private float[] shown = new float[0];  // smoothed values actually drawn
    private Image cover;               // null = default disc
    private boolean playing;
    private final AnimationTimer timer;

    public VisualizerCanvas(double width, double height) {
        super(width, height);
        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                smooth();
                render();
            }
        };
        timer.start();
    }

    /** Stops the animation loop. Called when the user logs out and this screen is thrown away. */
    public void stopAnimation() {
        timer.stop();
    }

    /** Observer callback: just remember the newest values. Drawing happens in the timer. */
    @Override
    public void onSpectrum(float[] levels) {
        this.target = levels;
    }

    /** Switches to the next look and returns its name (for the button and the saved settings). */
    public String cycleStyle() {
        style = styles.get((styles.indexOf(style) + 1) % styles.size());
        return style.name();
    }

    /** Selects a look by its name; an unknown name keeps the current look. */
    public void setStyleByName(String name) {
        styles.stream().filter(candidate -> candidate.name().equals(name)).findFirst()
                .ifPresent(found -> style = found);
    }

    public String getStyleName() {
        return style.name();
    }

    /** The accent color of the theme, given to the style each frame. */
    public void setAccent(Color accent) {
        this.accent = accent;
    }

    /** Strategy setter: change the look at any time. */
    public void setStyle(VisualizerStyle style) {
        this.style = style;
    }

    /** Sets the picture shown in the circle; {@code null} shows the default disc. */
    public void setCover(Image cover) {
        this.cover = cover;
    }

    public void setPlaying(boolean playing) {
        this.playing = playing;
    }

    /** True if the point (x, y) is on the central circle (used for click to play/pause). */
    public boolean isOnCover(double x, double y) {
        double dx = x - getWidth() / 2;
        double dy = y - getHeight() / 2;
        return dx * dx + dy * dy <= COVER_RADIUS * COVER_RADIUS;
    }

    /**
     * Moves each displayed value toward its target: quickly going up (attack),
     * slowly going down (decay). Without this, the bars would flicker.
     */
    private void smooth() {
        if (shown.length != target.length) {
            shown = new float[target.length];
        }
        for (int i = 0; i < shown.length; i++) {
            float factor = target[i] > shown[i] ? 0.5f : 0.15f;
            shown[i] += (target[i] - shown[i]) * factor;
        }
    }

    private void render() {
        GraphicsContext gc = getGraphicsContext2D();
        double cx = getWidth() / 2;
        double cy = getHeight() / 2;
        gc.clearRect(0, 0, getWidth(), getHeight());

        if (shown.length > 0) {
            style.draw(gc, cx, cy, COVER_RADIUS, shown, accent);
        }
        drawCover(gc, cx, cy);
    }

    /** Draws the album cover inside the circle (or a default disc if there is no picture). */
    private void drawCover(GraphicsContext gc, double cx, double cy) {
        double d = COVER_RADIUS * 2;
        if (cover != null && !cover.isError() && cover.getProgress() >= 1.0) {
            // Crop the picture to a centered square, then clip the drawing to a circle.
            double w = cover.getWidth();
            double h = cover.getHeight();
            double side = Math.min(w, h);
            gc.save();
            gc.beginPath();
            gc.arc(cx, cy, COVER_RADIUS, COVER_RADIUS, 0, 360);
            gc.closePath();
            gc.clip();
            gc.drawImage(cover, (w - side) / 2, (h - side) / 2, side, side,
                    cx - COVER_RADIUS, cy - COVER_RADIUS, d, d);
            gc.restore();
        } else {
            gc.setFill(new RadialGradient(0, 0, cx, cy, COVER_RADIUS, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#3b2a7a")), new Stop(1, Color.web("#120d2b"))));
            gc.fillOval(cx - COVER_RADIUS, cy - COVER_RADIUS, d, d);
        }
        // Thin ring: hides the jagged edge of the clip and looks like a vinyl rim.
        gc.setStroke(Color.color(1, 1, 1, 0.25));
        gc.setLineWidth(2);
        gc.strokeOval(cx - COVER_RADIUS, cy - COVER_RADIUS, d, d);

        if (!playing) { // dim the cover and show a "play" triangle while paused
            gc.setFill(Color.color(0, 0, 0, 0.4));
            gc.fillOval(cx - COVER_RADIUS, cy - COVER_RADIUS, d, d);
            gc.setFill(Color.color(1, 1, 1, 0.85));
            gc.fillPolygon(new double[]{cx - 18, cx - 18, cx + 25},
                           new double[]{cy - 28, cy + 28, cy}, 3);
        }
    }
}
