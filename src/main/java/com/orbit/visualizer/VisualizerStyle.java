package com.orbit.visualizer;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * One way of drawing the spectrum around the album cover.
 *
 * <p><b>Pattern:</b> Strategy. The canvas does not know HOW the bars are drawn;
 * it just asks the current style to do it. To add a new look (wave, dots, ring)
 * you write one new class that implements this interface. The canvas does not change.
 *
 * <p><b>Java concept:</b> interface + polymorphism: the same call
 * {@code style.draw(...)} produces different drawings depending on the object.
 */
public interface VisualizerStyle {

    /**
     * @param gc          where to draw
     * @param cx          x of the circle's center
     * @param cy          y of the circle's center
     * @param innerRadius radius of the album cover; draw starting outside of it
     * @param levels      spectrum values from 0.0 to 1.0 (index 0 = bass)
     */
    /** The name shown on the style button and saved in the user's settings. */
    String name();

    /**
     * @param levels the spectrum, 0..1 per frequency band
     * @param accent the accent color of the current theme
     */
    void draw(GraphicsContext gc, double cx, double cy, double innerRadius, float[] levels, Color accent);
}
