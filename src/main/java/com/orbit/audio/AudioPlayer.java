package com.orbit.audio;

import com.orbit.exception.AudioException;
import com.orbit.model.Track;

import java.net.URI;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * What the rest of the app needs from an audio player.
 *
 * <p><b>Java concept:</b> interface = a contract without implementation. The
 * controller only knows this interface, never {@code MediaPlayer}. So we can
 * swap the implementation (for example a fake player in tests) without
 * touching any other class (this is "programming to an interface").
 *
 * <p><b>Pattern:</b> Observer. The {@code add...Listener} methods let other
 * objects subscribe to events (spectrum, play/pause, position, track info).
 */
public interface AudioPlayer {

    /**
     * Loads an audio source (replacing the current one): a {@code file:} URI for a local
     * file or an {@code https:} URI for a stream. Does not start playback.
     */
    void load(URI source) throws AudioException;

    /**
     * Convenience overload for local files.
     *
     * <p><b>Java concept:</b> a {@code default} method: an interface can contain ready-made
     * code, so implementing classes only have to write {@link #load(URI)}.
     */
    default void load(Path file) throws AudioException {
        load(file.toUri());
    }

    void play();

    void pause();

    void stop();

    boolean isPlaying();

    /** Jumps to a position in the song. @param fraction 0.0 = start, 1.0 = end */
    void seek(double fraction);

    /** @param volume 0.0 (mute) to 1.0 (max); also applied to the next loaded tracks */
    void setVolume(double volume);

    /** Subscribes to spectrum updates (about 60 times per second while playing). */
    void addSpectrumListener(SpectrumListener listener);

    /** Subscribes to play/pause changes: called with {@code true} when playing. */
    void addPlayingListener(Consumer<Boolean> listener);

    /** Subscribes to time updates while playing (and after a seek or stop). */
    void addPositionListener(Consumer<PlaybackPosition> listener);

    /**
     * Subscribes to track information read from the tags of a LOCAL file (title, artist,
     * cover); may be called several times per file. Not called for streams: the caller
     * already knows what it asked for.
     */
    void addTrackListener(Consumer<Track> listener);

    /** Called when a song reaches its end by itself (not when the user stops it). */
    void addEndListener(Runnable listener);

    /** Called once the media is ready, with its length in seconds. */
    void addReadyListener(Consumer<Double> listener);

    /** Called when an error happens after loading (e.g. a corrupt file). */
    void setErrorHandler(Consumer<AudioException> handler);

    /** Frees the native audio resources. Call when the app closes. */
    void dispose();
}
