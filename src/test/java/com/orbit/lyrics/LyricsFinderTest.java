package com.orbit.lyrics;

import com.orbit.model.Lyrics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uses a fake LyricsSource (a lambda): no internet needed. */
class LyricsFinderTest {

    @TempDir
    Path folder; // JUnit creates and deletes a temporary folder for each test

    @Test
    void usesTheLrcFileNextToTheAudioFile() throws Exception {
        Path audio = folder.resolve("song.mp3");
        Files.writeString(folder.resolve("song.lrc"), "[00:01.00] From file");
        LyricsFinder finder = new LyricsFinder((title, artist, duration) -> {
            throw new AssertionError("the online source must not be called");
        });

        Optional<Lyrics> result = finder.find(audio, "t", "a", 100);

        assertEquals("From file", result.orElseThrow().get(0).text());
    }

    @Test
    void fallsBackToTheOnlineSourceWhenThereIsNoLrcFile() throws Exception {
        Path audio = folder.resolve("other.mp3");
        LyricsFinder finder = new LyricsFinder((title, artist, duration) ->
                Optional.of(LrcParser.parse("[00:02.00] From web " + title)));

        Optional<Lyrics> result = finder.find(audio, "Hit", "Band", 100);

        assertEquals("From web Hit", result.orElseThrow().get(0).text());
    }

    @Test
    void onlineTracksSkipTheFileLookup() throws Exception {
        LyricsFinder finder = new LyricsFinder((title, artist, duration) -> Optional.empty());
        assertTrue(finder.find(null, "t", "a", 100).isEmpty());
    }
}
