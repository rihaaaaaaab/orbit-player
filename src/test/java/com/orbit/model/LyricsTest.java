package com.orbit.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LyricsTest {

    private final Lyrics lyrics = new Lyrics(List.of(
            new LyricLine(5, "first"),
            new LyricLine(10, "second"),
            new LyricLine(20, "third")));

    @Test
    void beforeTheFirstLineTheIndexIsMinusOne() {
        assertEquals(-1, lyrics.indexAt(0));
        assertEquals(-1, lyrics.indexAt(4.99));
    }

    @Test
    void indexIsTheLastLineAlreadyStarted() {
        assertEquals(0, lyrics.indexAt(5));     // exactly on the first line
        assertEquals(0, lyrics.indexAt(9.9));
        assertEquals(1, lyrics.indexAt(10));
        assertEquals(1, lyrics.indexAt(19.9));
        assertEquals(2, lyrics.indexAt(20));
        assertEquals(2, lyrics.indexAt(9999));  // after the end: stays on the last line
    }

    @Test
    void emptyLyricsAlwaysGiveMinusOne() {
        assertEquals(-1, Lyrics.empty().indexAt(12));
    }

    @Test
    void constructorSortsTheLines() {
        Lyrics unsorted = new Lyrics(List.of(new LyricLine(9, "b"), new LyricLine(1, "a")));
        assertEquals("a", unsorted.get(0).text());
    }

    @Test
    void plainLyricsHaveNoTimingButKeepTheText() {
        Lyrics plain = Lyrics.plain("first\nsecond\n\nfourth");
        assertFalse(plain.isSynced());
        assertEquals(4, plain.size());
        assertEquals("first\nsecond\n\nfourth", plain.plainText());
    }

    @Test
    void syncedLyricsAreSynced() {
        assertTrue(lyrics.isSynced());
    }

    @Test
    void lyricsAreImmutable() {
        List<LyricLine> source = new ArrayList<>(List.of(new LyricLine(1, "a")));
        Lyrics copy = new Lyrics(source);
        source.add(new LyricLine(2, "b")); // changing the original list...
        assertEquals(1, copy.size());      // ...does not change the Lyrics
        assertThrows(UnsupportedOperationException.class, () -> copy.getLines().clear());
    }
}
