package com.orbit.audio;

/**
 * Where we are in the song: current time and total length, both in seconds.
 *
 * <p><b>Java concept:</b> a {@code record} (Java 16+) is a compact immutable data
 * class: the compiler generates the constructor, getters ({@code current()},
 * {@code total()}), {@code equals}, {@code hashCode} and {@code toString}.
 * The "compact constructor" below validates the values.
 *
 * @param current seconds played so far
 * @param total   song length in seconds (0 if not known yet)
 */
public record PlaybackPosition(double current, double total) {

    /** Compact constructor: runs before the fields are assigned; we clean the input. */
    public PlaybackPosition {
        current = Double.isNaN(current) ? 0 : Math.max(0, current);
        total = (Double.isNaN(total) || Double.isInfinite(total)) ? 0 : Math.max(0, total);
    }

    /** Progress from 0.0 to 1.0 (0 when the length is unknown). */
    public double fraction() {
        return total > 0 ? Math.min(1.0, current / total) : 0.0;
    }

    /** Formats seconds as m:ss, for example 225 -> "3:45". */
    public static String format(double seconds) {
        int whole = (int) Math.max(0, seconds);
        return String.format("%d:%02d", whole / 60, whole % 60);
    }
}
