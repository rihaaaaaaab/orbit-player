package com.orbit.model;

/**
 * One line of synced lyrics: the text and the second at which it starts.
 *
 * <p><b>Java concept:</b> a {@code record}: immutable data carrier with
 * generated constructor, accessors ({@code time()}, {@code text()}), equals and toString.
 */
public record LyricLine(double time, String text) {
}
