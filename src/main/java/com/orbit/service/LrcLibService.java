package com.orbit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.exception.ApiException;
import com.orbit.lyrics.LrcParser;
import com.orbit.lyrics.LyricsSource;
import com.orbit.model.Lyrics;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * {@link LyricsSource} backed by LRCLIB (https://lrclib.net), a free synced-lyrics database.
 *
 * <p>Two steps: (1) exact lookup by title + artist + duration; (2) if that fails, a search
 * by title (and artist) where we keep the result whose duration is closest to ours.
 *
 * <p><b>Java concepts:</b> HttpClient, Jackson mapping to a record, Streams
 * ({@code filter}, {@code min} with a Comparator), Optional.
 */
public class LrcLibService implements LyricsSource {

    private static final String BASE_URL = "https://lrclib.net/api";

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** The part of LRCLIB's JSON we need. */
    record LrcLibEntry(String trackName, String artistName, Double duration,
                       Boolean instrumental, String syncedLyrics, String plainLyrics) {
        boolean hasSyncedLyrics() {
            return syncedLyrics != null && !syncedLyrics.isBlank();
        }

        boolean hasPlainLyrics() {
            return plainLyrics != null && !plainLyrics.isBlank() && !Boolean.TRUE.equals(instrumental);
        }
    }

    @Override
    public Optional<Lyrics> find(String title, String artist, double durationSeconds) throws ApiException {
        if (title == null || title.isBlank()) {
            return Optional.empty();
        }
        boolean hasArtist = artist != null && !artist.isBlank();

        // Step 1: exact match (needs the artist and the duration)
        if (hasArtist && durationSeconds > 0) {
            String url = BASE_URL + "/get?track_name=" + encode(title)
                    + "&artist_name=" + encode(artist)
                    + "&duration=" + Math.round(durationSeconds);
            HttpResponse<String> response = send(url);
            if (response.statusCode() == 200) {
                Optional<Lyrics> exact = parseExact(response.body());
                if (exact.isPresent()) {
                    return exact;
                }
            } else if (response.statusCode() != 404) {
                throw new ApiException("LRCLIB answered HTTP " + response.statusCode());
            }
        }

        // Step 2: search, keep the closest duration
        String url = BASE_URL + "/search?track_name=" + encode(title)
                + (hasArtist ? "&artist_name=" + encode(artist) : "");
        HttpResponse<String> response = send(url);
        if (response.statusCode() == 200) {
            return parseBestOfSearch(response.body(), durationSeconds);
        }
        if (response.statusCode() == 404) {
            return Optional.empty();
        }
        throw new ApiException("LRCLIB answered HTTP " + response.statusCode());
    }

    // ----- Parsing (no network: easy to test) -----

    /** Synced lyrics if the entry has them, otherwise plain (unsynced) lyrics, otherwise nothing. */
    static Optional<Lyrics> parseExact(String json) throws ApiException {
        try {
            LrcLibEntry entry = MAPPER.readValue(json, LrcLibEntry.class);
            return toLyrics(entry);
        } catch (JsonProcessingException e) {
            throw new ApiException("Unexpected answer from LRCLIB", e);
        }
    }

    static Optional<Lyrics> parseBestOfSearch(String json, double targetDuration) throws ApiException {
        try {
            List<LrcLibEntry> entries = MAPPER.readValue(json, new TypeReference<>() { });
            Comparator<LrcLibEntry> closest = Comparator.comparingDouble(entry -> distance(entry, targetDuration));
            // First choice: the closest entry that has synced lyrics. Second: closest with plain lyrics.
            Optional<Lyrics> synced = entries.stream()
                    .filter(LrcLibEntry::hasSyncedLyrics)
                    .min(closest)
                    .flatMap(LrcLibService::toLyrics);
            if (synced.isPresent()) {
                return synced;
            }
            return entries.stream()
                    .filter(LrcLibEntry::hasPlainLyrics)
                    .min(closest)
                    .flatMap(LrcLibService::toLyrics);
        } catch (JsonProcessingException e) {
            throw new ApiException("Unexpected answer from LRCLIB", e);
        }
    }

    private static Optional<Lyrics> toLyrics(LrcLibEntry entry) {
        if (entry.hasSyncedLyrics()) {
            Lyrics synced = LrcParser.parse(entry.syncedLyrics());
            if (!synced.isEmpty()) {
                return Optional.of(synced);
            }
        }
        return entry.hasPlainLyrics() ? Optional.of(Lyrics.plain(entry.plainLyrics())) : Optional.empty();
    }

    /** How far an entry's duration is from the wanted one (0 when we don't know the duration). */
    private static double distance(LrcLibEntry entry, double target) {
        if (target <= 0 || entry.duration() == null) {
            return 0;
        }
        return Math.abs(entry.duration() - target);
    }

    // ----- Network -----

    private HttpResponse<String> send(String url) throws ApiException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "OrbitPlayer/0.1 (university project)") // LRCLIB asks for one
                .GET()
                .build();
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ApiException("Cannot reach LRCLIB (check your internet connection)", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException("Request to LRCLIB was interrupted", e);
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
