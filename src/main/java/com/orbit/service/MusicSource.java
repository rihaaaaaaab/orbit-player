package com.orbit.service;

import com.orbit.exception.ApiException;
import com.orbit.model.Track;

import java.util.List;
import java.util.Optional;

/**
 * An online catalog of songs.
 *
 * <p><b>Pattern:</b> Strategy. The controllers only know this interface. Today the
 * implementation is Deezer; a Jamendo class could be added without changing them.
 */
public interface MusicSource {

    /** @return up to a few dozen matching tracks (never null) */
    List<Track> search(String query) throws ApiException;

    /** @return the catalog's current most popular tracks (shown when the app starts) */
    List<Track> topTracks() throws ApiException;

    /** Loads one track by id, with a fresh preview link (links expire). */
    Optional<Track> findById(String id) throws ApiException;
}
