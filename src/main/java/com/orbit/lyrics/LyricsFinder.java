package com.orbit.lyrics;

import com.orbit.exception.ApiException;
import com.orbit.model.Lyrics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Finds lyrics for a song: first a {@code .lrc} file next to the audio file
 * (same name, for example {@code song.mp3} + {@code song.lrc}), then the online source.
 *
 * <p><b>Java concepts:</b> composition and dependency injection (the online source is
 * given in the constructor, so a test can give a fake one), {@link Files} (NIO.2)
 * and a "fallback" strategy written with plain control flow.
 */
public class LyricsFinder {

    private final LyricsSource online;

    public LyricsFinder(LyricsSource online) {
        this.online = online;
    }

    /**
     * @param audioFile the local audio file, or null for an online track
     * @param artist    may be null
     */
    public Optional<Lyrics> find(Path audioFile, String title, String artist, double durationSeconds)
            throws ApiException {
        if (audioFile != null) {
            Optional<Lyrics> local = readSiblingLrc(audioFile);
            if (local.isPresent()) {
                return local;
            }
        }
        return online.find(title, artist, durationSeconds);
    }

    private Optional<Lyrics> readSiblingLrc(Path audioFile) {
        String name = audioFile.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String baseName = dot > 0 ? name.substring(0, dot) : name;
        Path lrcFile = audioFile.resolveSibling(baseName + ".lrc");
        if (!Files.isRegularFile(lrcFile)) {
            return Optional.empty();
        }
        try {
            Lyrics lyrics = LrcParser.parse(Files.readString(lrcFile));
            return lyrics.isEmpty() ? Optional.empty() : Optional.of(lyrics);
        } catch (IOException e) {
            return Optional.empty(); // unreadable file (e.g. bad encoding): try the online source
        }
    }
}
