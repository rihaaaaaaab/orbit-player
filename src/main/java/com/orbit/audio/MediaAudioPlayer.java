package com.orbit.audio;

import com.orbit.exception.AudioException;
import com.orbit.model.Track;
import javafx.collections.MapChangeListener;
import javafx.scene.image.Image;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * {@link AudioPlayer} implemented with JavaFX {@link MediaPlayer}.
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>Encapsulation:</b> the MediaPlayer and the listener lists are private;
 *       the outside world only uses the {@link AudioPlayer} methods.</li>
 *   <li><b>Collections:</b> listeners are kept in a {@link List}
 *       (a {@code CopyOnWriteArrayList}, safe if a listener is added while we
 *       are looping over the list).</li>
 *   <li><b>Lambdas / method references:</b> {@code this::stop} is passed as the
 *       "end of media" callback.</li>
 *   <li><b>Exception wrapping:</b> JavaFX runtime errors become our own
 *       checked {@link AudioException}.</li>
 *   <li><b>JavaFX properties:</b> {@code currentTimeProperty()} can be observed
 *       with {@code addListener}; we turn its changes into our own events.</li>
 * </ul>
 */
public class MediaAudioPlayer implements AudioPlayer {

    /** Number of frequency bands we ask JavaFX for. */
    public static final int BANDS = 48;

    /** How often JavaFX sends a spectrum, in seconds (1/60 = 60 times per second). */
    private static final double SPECTRUM_INTERVAL = 1.0 / 60.0;

    private final List<SpectrumListener> spectrumListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<Boolean>> playingListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<PlaybackPosition>> positionListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<Track>> trackListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<Double>> readyListeners = new CopyOnWriteArrayList<>();
    private final List<Runnable> endListeners = new CopyOnWriteArrayList<>();
    private Consumer<AudioException> errorHandler = e -> System.err.println(e.getMessage());

    private MediaPlayer mediaPlayer; // null until a file is loaded
    private boolean playing;
    private double volume = 0.8;

    @Override
    public void load(URI source) throws AudioException {
        boolean local = "file".equalsIgnoreCase(source.getScheme());
        Path file = local ? Path.of(source) : null;
        if (local && !Files.isRegularFile(file)) {
            throw new AudioException("File not found: " + file);
        }
        dispose(); // release the previous track first
        try {
            Media media = new Media(source.toString()); // JavaFX wants a URI string
            MediaPlayer player = new MediaPlayer(media);
            player.setVolume(volume);

            // Ask JavaFX for the spectrum. The listener below is called ~60x per second.
            player.setAudioSpectrumNumBands(BANDS);
            player.setAudioSpectrumInterval(SPECTRUM_INTERVAL);
            player.setAudioSpectrumThreshold((int) SpectrumNormalizer.FLOOR_DB);
            player.setAudioSpectrumListener((timestamp, duration, magnitudes, phases) ->
                    fireSpectrum(SpectrumNormalizer.normalizeAll(magnitudes)));

            // Time: every change of currentTime becomes a PlaybackPosition event.
            player.currentTimeProperty().addListener((obs, oldTime, newTime) -> firePosition(player));
            player.setOnReady(() -> { // total length is known now
                firePosition(player);
                double total = player.getTotalDuration().toSeconds();
                readyListeners.forEach(l -> l.accept(total));
            });

            player.setOnEndOfMedia(() -> {
                stop();
                endListeners.forEach(Runnable::run); // tell the controller: play the next song?
            });
            player.setOnError(() -> errorHandler.accept(
                    new AudioException("Playback error: " + player.getError().getMessage(), player.getError())));

            // Track info (local files only): show the file name at once, then update
            // when the ID3 tags are read.
            if (local) {
                fireTrack(buildTrack(media, file));
                media.getMetadata().addListener((MapChangeListener<String, Object>) change ->
                        fireTrack(buildTrack(media, file)));
            }

            mediaPlayer = player;
            firePosition(player);
        } catch (MediaException | IllegalArgumentException e) {
            // Unsupported format, missing codec, bad address... -> our own exception type
            throw new AudioException("Cannot open audio source: " + source, e);
        }
    }

    @Override
    public void play() {
        if (mediaPlayer == null) {
            return;
        }
        mediaPlayer.play();
        setPlaying(true);
    }

    @Override
    public void pause() {
        if (mediaPlayer == null) {
            return;
        }
        mediaPlayer.pause();
        setPlaying(false);
        fireSpectrum(new float[BANDS]); // all zeros: lets the bars fall back down
    }

    @Override
    public void stop() {
        if (mediaPlayer == null) {
            return;
        }
        mediaPlayer.stop();
        setPlaying(false);
        fireSpectrum(new float[BANDS]);
    }

    @Override
    public boolean isPlaying() {
        return playing;
    }

    @Override
    public void seek(double fraction) {
        if (mediaPlayer == null) {
            return;
        }
        double total = mediaPlayer.getTotalDuration().toSeconds();
        if (total > 0 && !Double.isInfinite(total)) {
            double clamped = Math.max(0, Math.min(1, fraction));
            mediaPlayer.seek(Duration.seconds(total * clamped));
        }
    }

    @Override
    public void setVolume(double volume) {
        this.volume = Math.max(0, Math.min(1, volume));
        if (mediaPlayer != null) {
            mediaPlayer.setVolume(this.volume);
        }
    }

    @Override
    public void addSpectrumListener(SpectrumListener listener) {
        spectrumListeners.add(listener);
    }

    @Override
    public void addPlayingListener(Consumer<Boolean> listener) {
        playingListeners.add(listener);
    }

    @Override
    public void addPositionListener(Consumer<PlaybackPosition> listener) {
        positionListeners.add(listener);
    }

    @Override
    public void addTrackListener(Consumer<Track> listener) {
        trackListeners.add(listener);
    }

    @Override
    public void addEndListener(Runnable listener) {
        endListeners.add(listener);
    }

    @Override
    public void addReadyListener(Consumer<Double> listener) {
        readyListeners.add(listener);
    }

    @Override
    public void setErrorHandler(Consumer<AudioException> handler) {
        this.errorHandler = handler;
    }

    @Override
    public void dispose() {
        if (mediaPlayer != null) {
            mediaPlayer.dispose();
            mediaPlayer = null;
        }
        setPlaying(false);
    }

    // ----- Building a Track from the ID3 tags of the file -----

    private Track buildTrack(Media media, Path file) {
        Map<String, Object> tags = media.getMetadata();
        String fileName = file.getFileName().toString();
        String fallbackTitle = fileName.contains(".")
                ? fileName.substring(0, fileName.lastIndexOf('.'))
                : fileName;

        String title = tags.get("title") instanceof String t && !t.isBlank() ? t : fallbackTitle;
        String artist = tags.get("artist") instanceof String a && !a.isBlank() ? a : null;
        // Pattern matching for instanceof: checks the type AND names the variable in one step.
        Image cover = tags.get("image") instanceof Image img ? img : null;
        return Track.local(title, artist, cover);
    }

    // ----- Observer: notify every subscriber -----

    private void fireSpectrum(float[] levels) {
        for (SpectrumListener listener : spectrumListeners) {
            listener.onSpectrum(levels);
        }
    }

    private void firePosition(MediaPlayer source) {
        PlaybackPosition position = new PlaybackPosition(
                source.getCurrentTime().toSeconds(),
                source.getTotalDuration().toSeconds());
        positionListeners.forEach(l -> l.accept(position));
    }

    private void fireTrack(Track track) {
        trackListeners.forEach(l -> l.accept(track));
    }

    private void setPlaying(boolean value) {
        if (playing != value) {
            playing = value;
            playingListeners.forEach(l -> l.accept(value)); // forEach + lambda
        }
    }
}
