package com.orbit.controller;

import com.orbit.audio.AudioPlayer;
import com.orbit.audio.PlaybackPosition;
import com.orbit.exception.AudioException;
import com.orbit.lyrics.LyricsFinder;
import com.orbit.lyrics.TitleCleaner;
import com.orbit.model.Lyrics;
import com.orbit.model.PlayQueue;
import com.orbit.model.PlayQueue.RepeatMode;
import com.orbit.model.Track;
import com.orbit.service.Background;
import com.orbit.service.MusicSource;
import com.orbit.view.LyricsPane;
import com.orbit.view.MainView;
import com.orbit.view.MiniPlayer;
import com.orbit.view.VisualizerCanvas;

import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Plays music and keeps the screen in sync with it: cover, mini-player, visualizer, lyrics,
 * and the play queue (next, previous, shuffle, repeat, autoplay).
 *
 * <p><b>Pattern:</b> MVC "Controller". It wires the Observer subscriptions in both directions:
 * <ul>
 *   <li>player -> view: spectrum, play state, position, track info, end of song;</li>
 *   <li>view -> player: play/pause, next/previous, shuffle, repeat, seek, volume.</li>
 * </ul>
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>Dependency injection:</b> everything it needs (player, music source, lyrics finder)
 *       is given in the constructor, as interfaces.</li>
 *   <li><b>Multithreading:</b> lyrics lookups and "fresh preview link" requests run in
 *       {@link Background} tasks. A request counter ({@code lyricsRequestId},
 *       {@code playbackRequestId}) ignores answers that arrive after the user already
 *       chose another song (stale results).</li>
 *   <li><b>Composition:</b> the queue logic lives in {@link PlayQueue}, which is plain Java
 *       and unit tested; this class only connects it to the player and the screen.</li>
 * </ul>
 */
public class PlayerController {

    /** "Previous" restarts the song if it already played more than this many seconds. */
    private static final double RESTART_THRESHOLD_SECONDS = 3.0;

    private final AudioPlayer player;
    private final MainView view;
    private final MiniPlayer miniPlayer;
    private final LyricsPane lyricsPane;
    private final VisualizerCanvas visualizer;
    private final MusicSource musicSource;
    private final LyricsFinder lyricsFinder;
    private final PlayQueue queue = new PlayQueue();

    private final List<Consumer<Track>> trackStartedListeners = new ArrayList<>();
    private Consumer<List<Track>> onQueueChanged = upcoming -> { };
    private Track currentTrack;
    private Path currentFile;       // null when an online track is playing
    private double readyDuration;   // length in seconds used to look up lyrics
    private double lastPosition;    // seconds played so far
    private String lyricsKey = "";  // "title|artist" the lyrics were requested for
    private int lyricsRequestId;
    private int playbackRequestId;

    public PlayerController(AudioPlayer player, MainView view, MusicSource musicSource,
                            LyricsFinder lyricsFinder) {
        this.player = player;
        this.view = view;
        this.miniPlayer = view.getMiniPlayer();
        this.lyricsPane = view.getLyricsPane();
        this.visualizer = view.getVisualizer();
        this.musicSource = musicSource;
        this.lyricsFinder = lyricsFinder;

        // player -> view (method references and lambdas used as listeners)
        player.addSpectrumListener(visualizer);
        player.addPlayingListener(visualizer::setPlaying);
        player.addPlayingListener(miniPlayer::setPlaying);
        player.addPositionListener(this::onPosition);
        player.addTrackListener(this::onLocalTrack);
        player.addReadyListener(this::onReady);
        player.addEndListener(this::onSongEnded);
        player.setErrorHandler(e -> view.showMessage(e.getMessage()));

        // view -> player
        view.setOnTogglePlay(this::togglePlay);
        miniPlayer.setOnSeek(player::seek);
        miniPlayer.setOnVolume(player::setVolume);
        miniPlayer.setOnNext(this::next);
        miniPlayer.setOnPrevious(this::previous);
        miniPlayer.setOnShuffle(on -> {
            queue.setShuffle(on);
            fireQueueChanged(); // the order of the upcoming songs changed
        });
        miniPlayer.setOnRepeat(() -> {
            queue.cycleRepeatMode();
            miniPlayer.showRepeat(queue.getRepeatMode());
        });
        player.setVolume(miniPlayer.getVolume()); // start with the slider's value

        lyricsPane.showMessage("Search a song or open an MP3");
    }

    // ----- Starting playback -----

    /** Plays a local audio file (full length, lyrics can be synced). */
    public void openLocal(Path file) {
        resetForNewSong();
        queue.clear();
        fireQueueChanged();
        currentFile = file;
        try {
            player.load(file);
            player.play();
        } catch (AudioException e) { // the checked exception forces us to handle it here
            view.showMessage(e.getMessage());
        }
    }

    /** Plays {@code chosen} and makes the list it came from the queue. */
    public void playFromList(Track chosen, List<Track> context) {
        queue.setTracks(context, chosen);
        playTrack(chosen);
    }

    /** Plays an online track (a 30-second preview). The queue is left as it is. */
    public void playTrack(Track chosen) {
        resetForNewSong();
        fireQueueChanged(); // the queue may have moved (next, previous, jump...)
        int requestId = playbackRequestId;
        if (chosen.getPreviewUrl() != null) {
            startRemote(chosen);
            return;
        }
        // Tracks loaded from the database have no preview link (it would be expired): ask for a fresh one.
        view.showMessage("Getting a fresh preview link...");
        Background.run(
                () -> musicSource.findById(chosen.getId()),
                found -> {
                    if (requestId == playbackRequestId) { // ignore if the user chose something else meanwhile
                        found.ifPresentOrElse(this::startRemote,
                                () -> view.showMessage("This track is no longer available"));
                    }
                },
                error -> view.showMessage("Could not reach Deezer: " + error.getMessage()));
    }

    public void togglePlay() {
        if (player.isPlaying()) {
            player.pause();
        } else {
            player.play();
        }
    }

    public void next() {
        queue.next().ifPresentOrElse(this::playTrack,
                () -> view.showMessage("End of the list"));
    }

    public void previous() {
        if (lastPosition > RESTART_THRESHOLD_SECONDS || queue.isEmpty()) {
            player.seek(0); // like Spotify: a second press goes to the previous song
            return;
        }
        queue.previous().ifPresent(this::playTrack);
    }

    /** The song that is playing now (null if none). */
    public Track getCurrentTrack() {
        return currentTrack;
    }

    /**
     * Observer: anybody can listen to "a song started" (the library updates the heart, the
     * profile records the play in the history). Several listeners are allowed.
     */
    public void addOnTrackStarted(Consumer<Track> listener) {
        trackStartedListeners.add(listener);
    }

    private void fireTrackStarted(Track track) {
        trackStartedListeners.forEach(listener -> listener.accept(track));
    }

    // ----- The queue as seen by the "Queue" tab -----

    /** The library panel listens to this to redraw the Queue tab. */
    public void setOnQueueChanged(Consumer<List<Track>> listener) {
        this.onQueueChanged = listener;
    }

    private void fireQueueChanged() {
        onQueueChanged.accept(queue.upcoming());
    }

    /** "Add to queue" (end) or "Play next". A song playing alone becomes a one-song queue first. */
    public void addToQueue(Track track, boolean playNext) {
        if (queue.isEmpty() && currentTrack != null && currentTrack.isRemote()) {
            queue.setTracks(List.of(currentTrack), currentTrack);
        }
        boolean added = playNext ? queue.addNext(track) : queue.addToEnd(track);
        view.showMessage(added ? (playNext ? "Will play next" : "Added to the queue")
                : "This song is already in the queue");
        fireQueueChanged();
    }

    public void removeFromQueue(Track track) {
        queue.removeUpcoming(track);
        fireQueueChanged();
    }

    public void clearQueue() {
        queue.clearUpcoming();
        fireQueueChanged();
    }

    /** The user double-clicked a song of the Queue tab: play it and keep the rest of the queue. */
    public void jumpTo(Track track) {
        queue.jumpTo(track).ifPresent(this::playTrack);
    }

    private void resetForNewSong() {
        currentTrack = null;
        currentFile = null;
        readyDuration = 0;
        lastPosition = 0;
        lyricsKey = "";
        lyricsRequestId++;   // invalidates any lyrics lookup still running
        playbackRequestId++; // invalidates any "fresh preview link" request still running
    }

    private void startRemote(Track track) {
        currentTrack = track;
        visualizer.setCover(track.getCover());
        miniPlayer.showTrack(track);
        fireTrackStarted(track);
        readyDuration = track.getDurationSeconds(); // the FULL length: lyrics databases match on it
        requestLyrics();
        try {
            player.load(URI.create(track.getPreviewUrl()));
            player.play();
        } catch (AudioException | IllegalArgumentException e) {
            view.showMessage("Cannot play this track: " + e.getMessage());
        }
    }

    // ----- Reactions to the player (Observer callbacks) -----

    private void onPosition(PlaybackPosition position) {
        lastPosition = position.current();
        miniPlayer.showPosition(position);
        lyricsPane.showTime(position.current());
    }

    /** A song ended by itself: repeat it, play the next one of the queue, or stop. */
    private void onSongEnded() {
        if (queue.getRepeatMode() == RepeatMode.ONE) {
            player.play(); // the player already went back to 0:00
            return;
        }
        queue.advanceOnEnd().ifPresent(this::playTrack);
    }

    /** Tags of a local file were read (can happen several times: name, then tags, then picture). */
    private void onLocalTrack(Track track) {
        currentTrack = track;
        visualizer.setCover(track.getCover());
        miniPlayer.showTrack(track);
        fireTrackStarted(track);
        // If lyrics were already requested with the file name only, ask again with the real tags.
        if (currentFile != null && readyDuration > 0 && !keyOf(track).equals(lyricsKey)) {
            requestLyrics();
        }
    }

    private void onReady(double durationSeconds) {
        if (currentFile == null) {
            return; // an online preview: its real length is not the song's length
        }
        readyDuration = durationSeconds;
        requestLyrics();
    }

    // ----- Lyrics -----

    private void requestLyrics() {
        Track track = currentTrack;
        if (track == null) {
            return;
        }
        lyricsKey = keyOf(track);
        int requestId = ++lyricsRequestId;
        Path file = currentFile;
        boolean preview = file == null;
        String title = TitleCleaner.clean(track.getTitle()); // "Song (feat. X)" -> "Song"
        String artist = track.hasKnownArtist() ? track.getArtist() : null;
        double duration = readyDuration;

        lyricsPane.showMessage("Searching lyrics...");
        Background.run(
                () -> lyricsFinder.find(file, title, artist, duration),
                found -> {
                    if (requestId != lyricsRequestId) {
                        return; // the user already moved on to another song
                    }
                    found.ifPresentOrElse(
                            lyrics -> lyricsPane.setLyrics(forDisplay(lyrics, preview)),
                            () -> lyricsPane.showMessage("No lyrics found"));
                },
                error -> {
                    if (requestId == lyricsRequestId) {
                        lyricsPane.showMessage("Lyrics unavailable: " + error.getMessage());
                    }
                });
    }

    /**
     * A 30-second preview is cut from the middle of the song, so the timestamps would be wrong:
     * for previews we show the same text as plain, scrollable lyrics.
     */
    private static Lyrics forDisplay(Lyrics lyrics, boolean preview) {
        return preview && lyrics.isSynced() ? Lyrics.plain(lyrics.plainText()) : lyrics;
    }

    private static String keyOf(Track track) {
        return track.getTitle() + "|" + track.getArtist();
    }
}
