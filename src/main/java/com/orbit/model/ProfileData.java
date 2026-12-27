package com.orbit.model;

import java.util.List;

/**
 * Everything the profile page shows, loaded together in one background job.
 *
 * @param likedSongs the songs of "Liked Songs"
 * @param recent     the last songs played (without repeats), most recent first
 * @param playlists  the user's playlists, without "Liked Songs" (it has its own section)
 * @param artists    the artists the user follows
 * @param stats      the listening numbers
 * @param avatar     the profile picture as PNG bytes, or null if the user has none
 */
public record ProfileData(List<Track> likedSongs, List<Track> recent, List<Playlist> playlists,
                          List<String> artists, ListeningStats stats, byte[] avatar) {
}
