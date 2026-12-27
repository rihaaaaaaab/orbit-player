package com.orbit.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.exception.ApiException;
import com.orbit.model.Track;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * {@link MusicSource} backed by the public Deezer API (no key needed).
 * Each track comes with a 30-second MP3 preview that JavaFX can play.
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li>{@link HttpClient} (Java 11+): sends the HTTP request.</li>
 *   <li><b>Jackson:</b> {@link ObjectMapper} maps the JSON text onto the small
 *       {@code record} classes below (the "DTOs", Data Transfer Objects).</li>
 *   <li><b>Streams:</b> filter the results that have a preview, map them to {@link Track}.</li>
 *   <li><b>Separation of network and parsing:</b> {@link #parseSearch} only turns text into
 *       objects, so it is unit tested without internet.</li>
 * </ul>
 */
public class DeezerMusicSource implements MusicSource {

    private static final String BASE_URL = "https://api.deezer.com";
    private static final int RESULT_LIMIT = 25;

    /** One shared mapper. Unknown JSON fields are ignored: Deezer sends many we don't need. */
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // ----- DTOs: the shape of Deezer's JSON (only the fields we use) -----

    record SearchResponse(List<DeezerTrack> data) {
    }

    record DeezerTrack(long id, String title, int duration, String preview,
                       DeezerArtist artist, DeezerAlbum album) {
    }

    record DeezerArtist(String name) {
    }

    record DeezerAlbum(@JsonProperty("cover_big") String coverBig,
                       @JsonProperty("cover_medium") String coverMedium) {
    }

    // ----- MusicSource -----

    @Override
    public List<Track> search(String query) throws ApiException {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        String url = BASE_URL + "/search?limit=" + RESULT_LIMIT + "&q=" + encode(query.strip());
        return parseSearch(get(url));
    }

    @Override
    public List<Track> topTracks() throws ApiException {
        // The chart answer has the same JSON shape as a search answer, so we reuse the parser.
        return parseSearch(get(BASE_URL + "/chart/0/tracks?limit=" + RESULT_LIMIT));
    }

    @Override
    public Optional<Track> findById(String id) throws ApiException {
        return parseTrack(get(BASE_URL + "/track/" + encode(id)));
    }

    // ----- Parsing (no network: easy to test) -----

    static List<Track> parseSearch(String json) throws ApiException {
        try {
            SearchResponse response = MAPPER.readValue(json, SearchResponse.class);
            if (response.data() == null) {
                return List.of();
            }
            return response.data().stream()
                    .filter(item -> item.preview() != null && !item.preview().isBlank())
                    .map(DeezerMusicSource::toTrack)
                    .toList();
        } catch (JsonProcessingException e) {
            throw new ApiException("Unexpected answer from Deezer", e);
        }
    }

    static Optional<Track> parseTrack(String json) throws ApiException {
        try {
            JsonNode root = MAPPER.readTree(json);
            if (root == null || root.has("error")) { // Deezer answers HTTP 200 with {"error": ...}
                return Optional.empty();
            }
            DeezerTrack item = MAPPER.treeToValue(root, DeezerTrack.class);
            return item.preview() == null || item.preview().isBlank()
                    ? Optional.empty()
                    : Optional.of(toTrack(item));
        } catch (JsonProcessingException e) {
            throw new ApiException("Unexpected answer from Deezer", e);
        }
    }

    private static Track toTrack(DeezerTrack item) {
        String cover = null;
        if (item.album() != null) {
            cover = item.album().coverBig() != null ? item.album().coverBig() : item.album().coverMedium();
        }
        String artist = item.artist() == null ? null : item.artist().name();
        return Track.remote(String.valueOf(item.id()), item.title(), artist, cover,
                item.preview(), item.duration());
    }

    // ----- Network -----

    private String get(String url) throws ApiException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "OrbitPlayer/0.1 (university project)")
                .GET()
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new ApiException("Deezer answered HTTP " + response.statusCode());
            }
            return response.body();
        } catch (IOException e) {
            throw new ApiException("Cannot reach Deezer (check your internet connection)", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // good practice: keep the "interrupted" flag
            throw new ApiException("Request to Deezer was interrupted", e);
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
