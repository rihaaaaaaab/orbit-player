package com.orbit.visualizer;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

/**
 * Draws the spectrum as bars pointing outward from the circle, like sun rays.
 *
 * <p>The spectrum is mirrored left/right: bass is at the top, treble at the
 * bottom, so both halves of the circle look the same.
 *
 * <p><b>Java concept:</b> implementing an interface (Strategy), constants
 * ({@code private static final}), and some trigonometry (sin/cos turn an angle
 * into x/y coordinates).
 */
public class RadialBarsStyle implements VisualizerStyle {

    private static final double GAP = 8;          // space between the cover and the bars
    private static final double MIN_LENGTH = 4;   // bar length for silence
    private static final double MAX_LENGTH = 90; // extra length at full volume
    private static final double BAR_WIDTH = 4;

    @Override
    public String name() {
        return "Bars";
    }

    @Override
    public void draw(GraphicsContext gc, double cx, double cy, double innerRadius, float[] levels, Color accent) {
        int bands = levels.length;
        int bars = bands * 2; // each band is drawn twice (mirror)
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineWidth(BAR_WIDTH);

        for (int k = 0; k < bars; k++) {
            // First half: band 0..n-1. Second half: n-1..0 (the mirror image).
            int band = k < bands ? k : bars - 1 - k;

            // Treble bands are naturally quieter, so give them a little boost.
            double boost = 1.0 + 0.8 * band / bands;
            double level = Math.min(1.0, levels[band] * boost);

            double angle = 2 * Math.PI * k / bars - Math.PI / 2; // start at the top
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);

            double start = innerRadius + GAP;
            double end = start + MIN_LENGTH + level * MAX_LENGTH;

            // The hue moves around the accent color from bass to treble; louder = more opaque.
            double hue = accent.getHue() - 40 + 80.0 * band / bands;
            gc.setStroke(Color.hsb((hue + 360) % 360, 0.75, 1.0, 0.45 + 0.55 * level));
            gc.strokeLine(cx + cos * start, cy + sin * start, cx + cos * end, cy + sin * end);
        }
    }
}
