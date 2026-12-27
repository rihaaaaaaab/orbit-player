package com.orbit.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AvatarImagesTest {

    @TempDir
    Path folder;

    /** Writes a wide picture: left half red, right half blue, so we can check the crop is centered. */
    private Path wideImage(String name) throws IOException {
        BufferedImage image = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 400; x++) {
            for (int y = 0; y < 200; y++) {
                image.setRGB(x, y, (x < 200 ? Color.RED : Color.BLUE).getRGB());
            }
        }
        Path file = folder.resolve(name);
        ImageIO.write(image, "png", file.toFile());
        return file;
    }

    @Test
    void resultIsASquarePngOfTheRequestedSize() throws Exception {
        byte[] png = AvatarImages.toSquarePng(wideImage("wide.png"), 64);

        BufferedImage result = ImageIO.read(new ByteArrayInputStream(png));

        assertEquals(64, result.getWidth());
        assertEquals(64, result.getHeight());
    }

    @Test
    void theCropIsTakenFromTheCenter() throws Exception {
        byte[] png = AvatarImages.toSquarePng(wideImage("wide.png"), 64);
        BufferedImage result = ImageIO.read(new ByteArrayInputStream(png));

        // The centered 200x200 square of a 400x200 picture is its right half of the red part (100..300):
        // red on the left side of the result, blue on the right side.
        assertTrue(new Color(result.getRGB(5, 32)).getRed() > 200);
        assertTrue(new Color(result.getRGB(58, 32)).getBlue() > 200);
    }

    @Test
    void aTextFileIsRefusedWithAReadableMessage() throws Exception {
        Path fake = Files.writeString(folder.resolve("notes.png"), "this is not a picture");

        IOException error = assertThrows(IOException.class, () -> AvatarImages.toSquarePng(fake, 64));

        assertTrue(error.getMessage().contains("not a picture"));
    }

    @Test
    void aMissingFileIsRefused() {
        assertThrows(IOException.class, () -> AvatarImages.toSquarePng(folder.resolve("nothing.png"), 64));
    }
}
