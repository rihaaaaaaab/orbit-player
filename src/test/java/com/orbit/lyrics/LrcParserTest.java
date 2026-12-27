package com.orbit.lyrics;

import com.orbit.model.Lyrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LrcParserTest {

    @Test
    void parsesTimesAndTexts() {
        Lyrics lyrics = LrcParser.parse("[00:12.50] Hello\n[01:05.00] World");
        assertEquals(2, lyrics.size());
        assertEquals(12.5, lyrics.get(0).time(), 0.0001);
        assertEquals("Hello", lyrics.get(0).text());
        assertEquals(65.0, lyrics.get(1).time(), 0.0001);
        assertEquals("World", lyrics.get(1).text());
    }

    @Test
    void ignoresMetadataTagsAndPlainLines() {
        Lyrics lyrics = LrcParser.parse("[ar:Some Artist]\n[ti:Some Title]\nno timestamp here\n[00:01.00] Line");
        assertEquals(1, lyrics.size());
        assertEquals("Line", lyrics.get(0).text());
    }

    @Test
    void lineWithSeveralTimestampsIsRepeatedAndEverythingIsSorted() {
        Lyrics lyrics = LrcParser.parse("[00:30.00][00:10.00] Chorus\n[00:20.00] Verse");
        assertEquals(3, lyrics.size());
        assertEquals("Chorus", lyrics.get(0).text()); // 10 s
        assertEquals("Verse", lyrics.get(1).text());  // 20 s
        assertEquals("Chorus", lyrics.get(2).text()); // 30 s
    }

    @Test
    void understandsDifferentFractionLengths() {
        Lyrics lyrics = LrcParser.parse("[00:01] a\n[00:02.5] b\n[00:03.456] c");
        assertEquals(1.0, lyrics.get(0).time(), 0.0001);
        assertEquals(2.5, lyrics.get(1).time(), 0.0001);
        assertEquals(3.456, lyrics.get(2).time(), 0.0001);
    }

    @Test
    void keepsEmptyLinesAsInstrumentalGaps() {
        Lyrics lyrics = LrcParser.parse("[00:05.00] Sing\n[00:09.00]\n[00:15.00] Again");
        assertEquals(3, lyrics.size());
        assertEquals("", lyrics.get(1).text());
    }

    @Test
    void removesWordTimestampsOfEnhancedLrc() {
        Lyrics lyrics = LrcParser.parse("[00:01.00] <00:01.00>Hel<00:01.40>lo");
        assertEquals("Hello", lyrics.get(0).text());
    }

    @Test
    void handlesWindowsLineEndings() {
        assertEquals(2, LrcParser.parse("[00:01.00] a\r\n[00:02.00] b\r\n").size());
    }

    @Test
    void nullOrBlankGivesEmptyLyrics() {
        assertTrue(LrcParser.parse(null).isEmpty());
        assertTrue(LrcParser.parse("   ").isEmpty());
    }
}
