package com.orbit.visualizer;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Draws a few circles around the cover that swell and glow with the bass (the lowest bands).
 * A calm look compared to the bars.
 *
 * <p><b>Java concept:</b> Strategy; it also shows how to compute one number (the average of the
 * low bands) from the array with a plain loop.
 */
public class PulseRingsStyle implements VisualizerStyle {

    private static final int BASS_BANDS = 8;
    private static final int RINGS = 4;

    @Override
    public String name() {
        return "Pulse";
    }

    @Override
    public void draw(GraphicsContext gc, double cx, double cy, double innerRadius, float[] levels, Color accent) {
        int count = Math.min(BASS_BANDS, levels.length);
        double bass = 0;
        for (int i = 0; i < count; i++) {
            bass += levels[i];
        }
        bass = Math.min(1.0, (bass / Math.max(1, count)) * 1.6);

        for (int ring = 0; ring < RINGS; ring++) {
            double radius = innerRadius + 12 + ring * 16 + bass * (20 + ring * 14);
            double alpha = (0.75 - ring * 0.17) * (0.35 + 0.65 * bass);
            gc.setStroke(accent.deriveColor(0, 0.9, 1.1, Math.max(0.05, alpha)));
            gc.setLineWidth(2 + bass * (4 - ring));
            gc.strokeOval(cx - radius, cy - radius, radius * 2, radius * 2);
        }
    }
}
