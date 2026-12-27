package com.orbit.dao;

import com.orbit.exception.DataAccessException;
import com.orbit.model.ListeningStats;
import com.orbit.model.Track;

import java.util.List;

/**
 * The listening history of a user: one row each time a song starts.
 *
 * <p><b>Pattern:</b> DAO, like {@link PlaylistDao} and {@link UserDao}. The statistics are
 * computed by MySQL itself ({@code GROUP BY}, {@code COUNT}), not by loading every row in Java.
 */
public interface HistoryDao {

    /** Adds one play of this (online) track to the history of this user. */
    void record(int userId, Track track) throws DataAccessException;

    /** @return the last songs played, each song once, most recent first */
    List<Track> findRecent(int userId, int limit) throws DataAccessException;

    /** @param top how many artists / songs to return in the "top" lists */
    ListeningStats stats(int userId, int top) throws DataAccessException;
}
