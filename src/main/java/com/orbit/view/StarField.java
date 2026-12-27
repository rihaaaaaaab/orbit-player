package com.orbit.view;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.Random;

/**
 * Static "space" background: random small white dots.
 *
 * <p><b>Java concept:</b> {@link Random} with a fixed seed gives the SAME
 * "random" stars at every launch. It is drawn once (not every frame), which
 * saves CPU.
 */
public class StarField extends Canvas {

    private static final int STAR_COUNT = 260;

    public StarField(double width, double height) {
        super(width, height);
        draw();
    }

    private void draw() {
        GraphicsContext gc = getGraphicsContext2D();
        Random random = new Random(42);
        for (int i = 0; i < STAR_COUNT; i++) {
            double x = random.nextDouble() * getWidth();
            double y = random.nextDouble() * getHeight();
            double size = 0.6 + random.nextDouble() * 1.8;
            gc.setFill(Color.color(1, 1, 1, 0.2 + random.nextDouble() * 0.7));
            gc.fillOval(x, y, size, size);
        }
    }
}
