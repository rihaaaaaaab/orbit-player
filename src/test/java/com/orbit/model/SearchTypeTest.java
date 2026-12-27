package com.orbit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SearchTypeTest {

    @Test
    void songSearchIsThePlainText() {
        assertEquals("daft punk", SearchType.SONG.toQuery("  daft punk "));
    }

    @Test
    void artistAndAlbumUseDeezerAdvancedSyntax() {
        assertEquals("artist:\"daft punk\"", SearchType.ARTIST.toQuery("daft punk"));
        assertEquals("album:\"discovery\"", SearchType.ALBUM.toQuery("Discovery".toLowerCase()));
    }

    @Test
    void quotesTypedByTheUserCannotBreakTheQuery() {
        assertEquals("artist:\"abba\"", SearchType.ARTIST.toQuery("\"abba\""));
    }

    @Test
    void everyTypeHasALabelForTheChip() {
        for (SearchType type : SearchType.values()) {
            assertEquals(false, type.label().isBlank());
        }
    }
}
