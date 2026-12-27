package com.orbit.view;

import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.io.ByteArrayInputStream;

/**
 * Builds a round "avatar": a colored circle with the first letter of a name, like the default
 * profile picture of Spotify, or the user's real picture when there is one. Without a picture the
 * color is computed from the name: the same name always gets the same color.
 *
 * <p><b>Java concepts:</b> a static factory (no state, private constructor), {@link String#hashCode()}
 * used as a cheap "random but stable" number, and JavaFX shapes composed in a {@link StackPane}.
 */
public final class Avatar {

    private Avatar() {
    }

    /**
     * The avatar of a user who may have a real picture.
     * @param pngBytes the stored picture, or null to get the colored initial
     */
    public static StackPane create(String name, double size, byte[] pngBytes) {
        if (pngBytes == null) {
            return create(name, size);
        }
        // Decode at twice the size (sharp on a scaled screen) and keep the picture smooth.
        Image image = new Image(new ByteArrayInputStream(pngBytes), size * 2, size * 2, true, true);
        return create(name, size, image);
    }

    /** An avatar showing {@code image} inside a circle; the initial is used if the image is broken. */
    public static StackPane create(String name, double size, Image image) {
        if (image == null || image.isError()) {
            return create(name, size);
        }
        Circle circle = new Circle(size / 2);
        circle.setFill(new ImagePattern(image));
        StackPane avatar = new StackPane(circle);
        avatar.setMinSize(size, size);
        avatar.setPrefSize(size, size);
        avatar.setMaxSize(size, size);
        return avatar;
    }

    /** @param name the name whose first letter is shown (and whose hash picks the color) */
    public static StackPane create(String name, double size) {
        String text = name == null ? "" : name.strip();
        String letter = text.isEmpty() ? "?" : text.substring(0, 1).toUpperCase();

        // Hue 0..359 from the name; fixed saturation and brightness keep every color pleasant.
        double hue = Math.floorMod(text.toLowerCase().hashCode(), 360);
        Color top = Color.hsb(hue, 0.55, 0.85);
        Color bottom = Color.hsb(hue, 0.70, 0.55);

        Circle circle = new Circle(size / 2);
        circle.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, top), new Stop(1, bottom)));

        Text initial = new Text(letter);
        initial.setFill(Color.WHITE);
        initial.setFont(Font.font("System", FontWeight.BOLD, size * 0.42));

        StackPane avatar = new StackPane(circle, initial);
        avatar.setMinSize(size, size);
        avatar.setPrefSize(size, size);
        avatar.setMaxSize(size, size);
        return avatar;
    }
}
