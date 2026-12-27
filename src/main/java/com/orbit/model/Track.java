package com.orbit.model;

import javafx.scene.image.Image;

import java.util.Objects;

/**
 * A song as the app handles it: title, artist, cover, and (for online songs) an id
 * and a preview URL.
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>Encapsulation + immutability:</b> {@code final} class, {@code private final}
 *       fields, no setters. Once created, a Track never changes its data, so it can be
 *       shared between the player, the views and the database layer.
 *       (The only exception is the cover {@link Image}, which is created lazily, see
 *       {@link #getCover()}.)</li>
 *   <li><b>Private constructor + static factory methods</b> ({@link #local}, {@link #remote}):
 *       the names say what kind of track you build, and the constructor stays hidden.</li>
 *   <li><b>Null safety:</b> {@link Objects#requireNonNullElse} gives default values,
 *       so the UI never has to check for a null title or artist.</li>
 * </ul>
 */
public final class Track {

    public static final String UNKNOWN_ARTIST = "Unknown artist";

    private final String id;          // Deezer id; null for a local file
    private final String title;
    private final String artist;
    private final String coverUrl;    // null for a local file (its cover is embedded)
    private final String previewUrl;  // null if unknown (expired links are not stored)
    private final int durationSeconds;
    private Image cover;              // created on first use

    private Track(String id, String title, String artist, String coverUrl, String previewUrl,
                  int durationSeconds, Image cover) {
        this.id = id;
        this.title = Objects.requireNonNullElse(title, "Unknown title");
        this.artist = Objects.requireNonNullElse(artist, UNKNOWN_ARTIST);
        this.coverUrl = coverUrl;
        this.previewUrl = previewUrl;
        this.durationSeconds = durationSeconds;
        this.cover = cover;
    }

    /** A track read from a local file: the cover (may be null) comes from the file's tags. */
    public static Track local(String title, String artist, Image cover) {
        return new Track(null, title, artist, null, null, 0, cover);
    }

    /** A track coming from an online catalog (Deezer). */
    public static Track remote(String id, String title, String artist, String coverUrl,
                               String previewUrl, int durationSeconds) {
        return new Track(Objects.requireNonNull(id, "id"), title, artist, coverUrl, previewUrl,
                durationSeconds, null);
    }

    public boolean isRemote() {
        return id != null;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public boolean hasKnownArtist() {
        return !UNKNOWN_ARTIST.equals(artist);
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public String getPreviewUrl() {
        return previewUrl;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    /**
     * Lazy loading: an online cover is only downloaded (in the background) the first
     * time somebody asks for it. A search with 25 results then does not download 25 pictures.
     *
     * @return the cover picture, or {@code null} if the track has none
     */
    public Image getCover() {
        if (cover == null && coverUrl != null && !coverUrl.isBlank()) {
            cover = new Image(coverUrl, true); // true = load in the background
        }
        return cover;
    }

    /**
     * Two online tracks are "the same song" when they have the same id (used to find the
     * current song in a list). A local track is only equal to itself.
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Track track && id != null && id.equals(track.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : System.identityHashCode(this);
    }

    @Override
    public String toString() {
        return artist + " - " + title;
    }
}
