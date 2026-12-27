package com.orbit.lyrics;

import com.orbit.exception.ApiException;
import com.orbit.model.Lyrics;

import java.util.Optional;

/**
 * Anywhere synced lyrics can come from (today: the LRCLIB website).
 *
 * <p><b>Java concepts:</b> interface (so tests can use a fake source) and
 * {@link Optional}: "no lyrics found" is a normal answer, not an error, so we
 * return an empty Optional instead of null.
 */
@FunctionalInterface
public interface LyricsSource {

    /**
     * @param artist          may be null if unknown
     * @param durationSeconds length of the song, 0 if unknown
     * @return the synced lyrics, or empty if none exist
     * @throws ApiException if the service could not be reached
     */
    Optional<Lyrics> find(String title, String artist, double durationSeconds) throws ApiException;
}
