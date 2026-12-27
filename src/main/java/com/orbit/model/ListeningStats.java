package com.orbit.model;

import java.util.List;

/**
 * Numbers about what a user listened to, computed by the database from the play history.
 *
 * <p><b>Java concept:</b> a record that contains other records ({@link ArtistPlays},
 * {@link SongPlays}); nested records keep small data shapes next to the type that uses them.
 *
 * @param totalPlays     how many times a song was started
 * @param differentSongs how many different songs
 * @param topArtists     the most played artists, most played first
 * @param topSongs       the most played songs, most played first
 */
public record ListeningStats(int totalPlays, int differentSongs, List<ArtistPlays> topArtists, List<SongPlays> topSongs) {

    public record ArtistPlays(String name, int plays) {
    }

    public record SongPlays(String title, String artist, int plays) {
    }

    public static final ListeningStats EMPTY = new ListeningStats(0, 0, List.of(), List.of());
}
