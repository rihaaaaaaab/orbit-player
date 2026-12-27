package com.orbit.service;

import com.orbit.exception.ApiException;
import com.orbit.model.Track;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the JSON -> Track conversion with a sample answer, without any network. */
class DeezerMusicSourceTest {

    private static final String SEARCH_JSON = """
            {"data":[
              {"id":3135556,"title":"Harder, Better, Faster, Stronger","duration":224,
               "preview":"https://cdn.example/p1.mp3","rank":123,
               "artist":{"id":27,"name":"Daft Punk"},
               "album":{"id":302127,"title":"Discovery","cover_big":"https://img.example/big.jpg",
                        "cover_medium":"https://img.example/medium.jpg"}},
              {"id":1,"title":"Has no preview","duration":10,"preview":"",
               "artist":{"name":"Nobody"},"album":{}}
            ],"total":2}
            """;

    @Test
    void searchMapsFieldsAndDropsTracksWithoutPreview() throws Exception {
        List<Track> tracks = DeezerMusicSource.parseSearch(SEARCH_JSON);

        assertEquals(1, tracks.size()); // the stream filter removed the track without preview
        Track track = tracks.get(0);
        assertEquals("3135556", track.getId());
        assertEquals("Harder, Better, Faster, Stronger", track.getTitle());
        assertEquals("Daft Punk", track.getArtist());
        assertEquals(224, track.getDurationSeconds());
        assertEquals("https://cdn.example/p1.mp3", track.getPreviewUrl());
        assertEquals("https://img.example/big.jpg", track.getCoverUrl());
    }

    @Test
    void searchWithoutDataGivesEmptyList() throws Exception {
        assertTrue(DeezerMusicSource.parseSearch("{\"error\":{\"type\":\"Exception\"}}").isEmpty());
    }

    @Test
    void invalidJsonBecomesApiException() {
        assertThrows(ApiException.class, () -> DeezerMusicSource.parseSearch("this is not json"));
    }

    @Test
    void singleTrackIsParsed() throws Exception {
        Optional<Track> track = DeezerMusicSource.parseTrack(
                "{\"id\":7,\"title\":\"T\",\"duration\":60,\"preview\":\"https://p/7.mp3\",\"artist\":{\"name\":\"A\"}}");
        assertEquals("7", track.orElseThrow().getId());
    }

    @Test
    void deezerErrorObjectMeansNoTrack() throws Exception {
        assertTrue(DeezerMusicSource.parseTrack("{\"error\":{\"code\":800}}").isEmpty());
    }
}
