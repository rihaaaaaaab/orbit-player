package com.orbit.visualizer;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Draws the spectrum as columns of small dots pointing away from the cover: the louder the band,
 * the more dots light up (like an equalizer made of LEDs).
 *
 * <p><b>Java concept:</b> Strategy again, with a nested loop (angle x ring) and a simple
 * "how many dots are on" calculation: {@code (int) (level * RINGS)}.
 */
public class DotsStyle implements VisualizerStyle {

    private static final int RINGS = 7;
    private static final double GAP = 12;
    private static final double STEP = 11;

    @Override
    public String name() {
        return "Dots";
    }

    @Override
    public void draw(GraphicsContext gc, double cx, double cy, double innerRadius, float[] levels, Color accent) {
        int bands = levels.length;
        int columns = bands * 2;
        for (int k = 0; k < columns; k++) {
            int band = k < bands ? k : columns - 1 - k;
            double level = Math.min(1.0, levels[band] * (1.0 + 0.8 * band / bands));
            int lit = (int) Math.round(level * RINGS);
            double angle = 2 * Math.PI * k / columns - Math.PI / 2;
            for (int ring = 0; ring < RINGS; ring++) {
                double radius = innerRadius + GAP + ring * STEP;
                boolean on = ring < lit;
                double size = on ? 4.2 : 2.0;
                gc.setFill(on ? accent.deriveColor(0, 1, 1, 0.55 + 0.45 * ring / RINGS)
                        : Color.color(1, 1, 1, 0.12));
                gc.fillOval(cx + Math.cos(angle) * radius - size / 2, cy + Math.sin(angle) * radius - size / 2, size, size);
            }
        }
    }
}
