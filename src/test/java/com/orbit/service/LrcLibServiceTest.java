package com.orbit.service;

import com.orbit.exception.ApiException;
import com.orbit.model.Lyrics;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the parsing of LRCLIB answers without any network. */
class LrcLibServiceTest {

    @Test
    void exactAnswerWithSyncedLyricsIsParsed() throws Exception {
        String json = "{\"id\":1,\"trackName\":\"T\",\"instrumental\":false,\"duration\":200.0,"
                + "\"plainLyrics\":\"a\\nb\",\"syncedLyrics\":\"[00:01.00] a\\n[00:02.00] b\"}";

        Optional<Lyrics> lyrics = LrcLibService.parseExact(json);

        assertEquals(2, lyrics.orElseThrow().size());
    }

    @Test
    void instrumentalMeansNoLyrics() throws Exception {
        assertTrue(LrcLibService.parseExact("{\"instrumental\":true,\"syncedLyrics\":null,\"plainLyrics\":\"x\"}").isEmpty());
    }

    @Test
    void plainOnlyGivesUnsyncedLyrics() throws Exception {
        Lyrics lyrics = LrcLibService.parseExact("{\"plainLyrics\":\"line one\\nline two\"}").orElseThrow();
        assertFalse(lyrics.isSynced());
        assertEquals(2, lyrics.size());
        assertEquals("line two", lyrics.get(1).text());
    }

    @Test
    void searchFallsBackToPlainLyricsWhenNothingIsSynced() throws Exception {
        String json = "[{\"duration\":200.0,\"plainLyrics\":\"just text\"}]";
        assertFalse(LrcLibService.parseBestOfSearch(json, 200).orElseThrow().isSynced());
    }

    @Test
    void searchKeepsTheEntryWithTheClosestDuration() throws Exception {
        String json = "[{\"duration\":300.0,\"syncedLyrics\":\"[00:01.00] far\"},"
                + "{\"duration\":201.0,\"syncedLyrics\":\"[00:01.00] close\"},"
                + "{\"duration\":200.0,\"syncedLyrics\":null}]"; // exact duration but not synced: ignored

        Optional<Lyrics> lyrics = LrcLibService.parseBestOfSearch(json, 200);

        assertEquals("close", lyrics.orElseThrow().get(0).text());
    }

    @Test
    void emptySearchResultMeansNoLyrics() throws Exception {
        assertTrue(LrcLibService.parseBestOfSearch("[]", 200).isEmpty());
    }

    @Test
    void invalidJsonBecomesApiException() {
        assertThrows(ApiException.class, () -> LrcLibService.parseExact("<html>oops</html>"));
    }
}
