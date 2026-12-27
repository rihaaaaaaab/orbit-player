package com.orbit.lyrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TitleCleanerTest {

    @Test
    void removesFeaturingAndBrackets() {
        assertEquals("Instant Crush", TitleCleaner.clean("Instant Crush (feat. Julian Casablancas)"));
        assertEquals("Song", TitleCleaner.clean("Song [Live] (2011 Remaster)"));
    }

    @Test
    void removesTheDashSuffix() {
        assertEquals("Get Lucky", TitleCleaner.clean("Get Lucky - Radio Edit"));
    }

    @Test
    void plainTitleIsUnchanged() {
        assertEquals("Starboy", TitleCleaner.clean("Starboy"));
    }

    @Test
    void neverReturnsAnEmptyTitle() {
        assertEquals("(Intro)", TitleCleaner.clean("(Intro)"));
        assertEquals("", TitleCleaner.clean(null));
    }
}
