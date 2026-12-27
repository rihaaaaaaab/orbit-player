package com.orbit.model;

/**
 * A named playlist as stored in the database. The tracks are loaded separately
 * (see {@code PlaylistDao.findTracks}) so that listing playlists stays cheap.
 *
 * <p><b>Java concept:</b> immutable class; {@link #toString()} returns the name so
 * a JavaFX ComboBox displays it directly.
 */
public final class Playlist {

    private final int id;
    private final String name;

    public Playlist(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }
}
