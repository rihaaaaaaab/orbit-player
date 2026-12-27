package com.orbit.service;

import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Prepares a profile picture before it is stored: reads the file the user chose, cuts the largest
 * centered square out of it, shrinks it to a fixed size and returns it as PNG bytes.
 *
 * <p><b>Why:</b> a phone photo can weigh 8 MB. Storing and loading that on every login would be
 * slow, and an avatar is only drawn small. A 256x256 picture is about 100 KB and looks sharp.
 *
 * <p><b>Java concepts:</b> a static utility class (private constructor), {@link ImageIO}
 * (reads and writes common image formats), {@link BufferedImage} and {@code Graphics2D} (resizing
 * with smooth interpolation), {@link ByteArrayOutputStream}, and a checked {@link IOException} with
 * messages meant for the user. It has no JavaFX in it, so it is unit tested directly.
 */
public final class AvatarImages {

    /** Files bigger than this are refused before even trying to read them. */
    public static final long MAX_FILE_BYTES = 15L * 1024 * 1024;

    private AvatarImages() {
    }

    /**
     * @param file the picture chosen by the user (png, jpg, gif, bmp)
     * @param size the width and height of the result, in pixels
     * @return the picture as PNG bytes, square, {@code size} x {@code size}
     * @throws IOException with a readable message if the file is missing, too big, or not a picture
     */
    public static byte[] toSquarePng(Path file, int size) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("The file does not exist");
        }
        if (Files.size(file) > MAX_FILE_BYTES) {
            throw new IOException("The picture is too big (15 MB maximum)");
        }
        BufferedImage source = ImageIO.read(file.toFile());
        if (source == null) { // ImageIO returns null when no reader understands the file
            throw new IOException("This file is not a picture (use png, jpg, gif or bmp)");
        }
        return toPng(squareAndScale(source, size));
    }

    /** Cuts the biggest centered square and scales it. Package-private so tests can call it. */
    static BufferedImage squareAndScale(BufferedImage source, int size) {
        int side = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - side) / 2;
        int y = (source.getHeight() - side) / 2;
        BufferedImage square = source.getSubimage(x, y, side, side);

        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        var g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(square, 0, 0, size, size, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    private static byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", out)) {
            throw new IOException("Could not convert the picture");
        }
        return out.toByteArray();
    }
}
