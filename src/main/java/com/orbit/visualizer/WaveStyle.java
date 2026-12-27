package com.orbit.visualizer;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Draws the spectrum as one closed wavy line around the cover, with a soft filled glow inside.
 *
 * <p><b>Java concept:</b> another implementation of the Strategy interface: the canvas does not
 * change, only the object it calls. Each point of the line is at an angle (sin/cos) and a radius
 * that grows with the volume of its frequency band.
 */
public class WaveStyle implements VisualizerStyle {

    private static final double GAP = 14;
    private static final double MAX_EXTRA = 70;

    @Override
    public String name() {
        return "Wave";
    }

    @Override
    public void draw(GraphicsContext gc, double cx, double cy, double innerRadius, float[] levels, Color accent) {
        int bands = levels.length;
        int points = bands * 2; // mirrored left/right, like the bars
        double[] xs = new double[points];
        double[] ys = new double[points];
        for (int k = 0; k < points; k++) {
            int band = k < bands ? k : points - 1 - k;
            double level = Math.min(1.0, levels[band] * (1.0 + 0.8 * band / bands));
            double angle = 2 * Math.PI * k / points - Math.PI / 2;
            double radius = innerRadius + GAP + level * MAX_EXTRA;
            xs[k] = cx + Math.cos(angle) * radius;
            ys[k] = cy + Math.sin(angle) * radius;
        }
        gc.setFill(accent.deriveColor(0, 1, 1, 0.18));
        gc.fillPolygon(xs, ys, points);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        gc.setStroke(accent.deriveColor(0, 0.6, 1.2, 0.35)); // wide faint line = glow
        gc.setLineWidth(8);
        gc.strokePolygon(xs, ys, points);
        gc.setStroke(accent.deriveColor(0, 0.7, 1.15, 0.95));
        gc.setLineWidth(2.5);
        gc.strokePolygon(xs, ys, points);
    }
}
