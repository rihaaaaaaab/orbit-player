package com.orbit.audio;

/**
 * Converts the raw spectrum of JavaFX into values that are easy to draw.
 *
 * <p>JavaFX gives each band in <b>decibels</b>: 0 dB is the loudest, and anything
 * quieter is negative (down to the threshold, -60 dB). Drawing wants 0..1, so
 * we map linearly: -60 dB -> 0.0 and 0 dB -> 1.0.
 *
 * <p><b>Java concept:</b> a utility class: only {@code static} methods and a
 * private constructor (nobody should create an instance). It has no JavaFX
 * dependency, so it is easy to unit test.
 */
public final class SpectrumNormalizer {

    /** Quietest level JavaFX reports (also set as the player's threshold). */
    public static final float FLOOR_DB = -60f;

    private SpectrumNormalizer() {
        // utility class: not meant to be instantiated
    }

    /** Maps one value from decibels (-60..0) to 0..1, clamping out-of-range input. */
    public static float normalize(float decibels) {
        float value = (decibels - FLOOR_DB) / -FLOOR_DB;
        return Math.max(0f, Math.min(1f, value));
    }

    /** Maps a whole spectrum. Returns a new array; the input is not modified. */
    public static float[] normalizeAll(float[] decibels) {
        float[] result = new float[decibels.length];
        for (int i = 0; i < decibels.length; i++) {
            result[i] = normalize(decibels[i]);
        }
        return result;
    }
}
