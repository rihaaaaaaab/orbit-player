package com.orbit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackTest {

    @Test
    void missingTitleAndArtistGetDefaults() {
        Track track = Track.local(null, null, null);
        assertEquals("Unknown title", track.getTitle());
        assertEquals(Track.UNKNOWN_ARTIST, track.getArtist());
        assertFalse(track.hasKnownArtist());
    }

    @Test
    void localTrackIsNotRemoteAndHasNoCover() {
        Track track = Track.local("Song", "Band", null);
        assertFalse(track.isRemote());
        assertNull(track.getCover());
        assertTrue(track.hasKnownArtist());
    }

    @Test
    void remoteTrackKeepsItsData() {
        Track track = Track.remote("42", "Song", "Band", null, "https://x/y.mp3", 200);
        assertTrue(track.isRemote());
        assertEquals("42", track.getId());
        assertEquals("https://x/y.mp3", track.getPreviewUrl());
        assertEquals(200, track.getDurationSeconds());
        assertEquals("Band - Song", track.toString());
    }

    @Test
    void onlineTracksWithTheSameIdAreTheSameSong() {
        Track first = Track.remote("7", "A", "X", null, "https://old-link", 10);
        Track again = Track.remote("7", "A", "X", null, "https://new-link", 10);
        assertEquals(first, again);
        assertEquals(first.hashCode(), again.hashCode());
        assertFalse(first.equals(Track.remote("8", "A", "X", null, null, 10)));
    }

    @Test
    void localTracksAreOnlyEqualToThemselves() {
        Track one = Track.local("S", "A", null);
        assertEquals(one, one);
        assertFalse(one.equals(Track.local("S", "A", null)));
    }

    @Test
    void remoteTrackNeedsAnId() {
        assertThrows(NullPointerException.class, () -> Track.remote(null, "t", "a", null, null, 0));
    }
}
