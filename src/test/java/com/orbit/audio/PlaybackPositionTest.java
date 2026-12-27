package com.orbit.audio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlaybackPositionTest {

    @Test
    void fractionIsCurrentOverTotal() {
        assertEquals(0.25, new PlaybackPosition(30, 120).fraction(), 0.0001);
    }

    @Test
    void fractionIsZeroWhenLengthUnknown() {
        assertEquals(0.0, new PlaybackPosition(10, 0).fraction(), 0.0001);
        assertEquals(0.0, new PlaybackPosition(10, Double.NaN).fraction(), 0.0001);
    }

    @Test
    void fractionNeverExceedsOne() {
        assertEquals(1.0, new PlaybackPosition(130, 120).fraction(), 0.0001);
    }

    @Test
    void compactConstructorCleansBadValues() {
        PlaybackPosition p = new PlaybackPosition(-5, Double.POSITIVE_INFINITY);
        assertEquals(0, p.current());
        assertEquals(0, p.total());
    }

    @Test
    void formatShowsMinutesAndSeconds() {
        assertEquals("0:00", PlaybackPosition.format(0));
        assertEquals("0:09", PlaybackPosition.format(9.9));
        assertEquals("3:45", PlaybackPosition.format(225));
        assertEquals("61:05", PlaybackPosition.format(3665));
    }
}
