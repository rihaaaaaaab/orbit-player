package com.orbit.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * The list of songs that "next" and "previous" walk through, with shuffle and repeat.
 * Like Spotify's queue: when you double-click a song in a list, that whole list becomes the queue.
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>Collections:</b> two lists: {@code original} (the order on screen) and {@code order}
 *       (the order actually played: the same, or shuffled with {@link Collections#shuffle}).</li>
 *   <li><b>Enum with behavior:</b> {@link RepeatMode} knows which mode comes next.</li>
 *   <li><b>Encapsulation:</b> the index and the lists are private; callers use next/previous.</li>
 *   <li><b>Dependency injection of a {@link Random}:</b> a test can give a seeded Random.</li>
 *   <li><b>Optional:</b> "no next song" is an empty Optional, not null.</li>
 * </ul>
 * This class has no JavaFX code, so it is unit tested directly.
 */
public final class PlayQueue {

    /** What happens at the end of a song or of the list. */
    public enum RepeatMode {
        OFF, ALL, ONE;

        /** The next mode when the user clicks the repeat button: off, all, one, off... */
        public RepeatMode next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final Random random;
    private List<Track> original = List.of();
    private List<Track> order = List.of();
    private int index = -1;
    private boolean shuffle;
    private RepeatMode repeatMode = RepeatMode.OFF;

    public PlayQueue() {
        this(new Random());
    }

    public PlayQueue(Random random) {
        this.random = random;
    }

    /** Makes {@code tracks} the queue, positioned on {@code current} (if it is in the list). */
    public void setTracks(List<Track> tracks, Track current) {
        original = List.copyOf(tracks);
        rebuildOrder(current);
    }

    public void clear() {
        original = List.of();
        order = List.of();
        index = -1;
    }

    public boolean isEmpty() {
        return order.isEmpty();
    }

    public int size() {
        return order.size();
    }

    public Optional<Track> current() {
        return index >= 0 && index < order.size() ? Optional.of(order.get(index)) : Optional.empty();
    }

    /** The user pressed "next". At the end of the list: wraps around if repeat is on, else empty. */
    public Optional<Track> next() {
        if (order.isEmpty()) {
            return Optional.empty();
        }
        if (index + 1 < order.size()) {
            index++;
        } else if (repeatMode != RepeatMode.OFF) {
            index = 0;
        } else {
            return Optional.empty();
        }
        return current();
    }

    /** A song ended by itself: replay it if repeat-one, otherwise move on like "next". */
    public Optional<Track> advanceOnEnd() {
        return repeatMode == RepeatMode.ONE ? current() : next();
    }

    /** The user pressed "previous": the song before, or the first one again. */
    public Optional<Track> previous() {
        if (order.isEmpty()) {
            return Optional.empty();
        }
        if (index > 0) {
            index--;
        } else if (repeatMode != RepeatMode.OFF) {
            index = order.size() - 1;
        } else {
            index = 0;
        }
        return current();
    }

    // ----- Editing the queue (the "Queue" tab) -----

    /** @return the songs that will play after the current one, in play order (a copy) */
    public List<Track> upcoming() {
        if (index < 0 || index >= order.size()) {
            return List.of();
        }
        return List.copyOf(order.subList(index + 1, order.size()));
    }

    /** Adds a song at the end of the queue. @return false if it is already in the queue */
    public boolean addToEnd(Track track) {
        if (original.contains(track)) {
            return false;
        }
        original = with(original, original.size(), track);
        order = shuffle ? with(order, order.size(), track) : original;
        return true;
    }

    /** Adds a song right after the current one ("Play next"). @return false if already queued */
    public boolean addNext(Track track) {
        if (original.contains(track)) {
            return false;
        }
        Track now = current().orElse(null);
        int afterCurrentInOriginal = now == null ? 0 : original.indexOf(now) + 1;
        original = with(original, afterCurrentInOriginal, track);
        order = shuffle ? with(order, index + 1, track) : original;
        return true;
    }

    /** Removes one of the UPCOMING songs (the one playing now cannot be removed). */
    public void removeUpcoming(Track track) {
        int position = order.indexOf(track);
        if (position <= index) { // not found (-1) or already played / playing
            return;
        }
        Track now = current().orElse(null);
        List<Track> newOriginal = new ArrayList<>(original);
        newOriginal.remove(track);
        original = List.copyOf(newOriginal);
        List<Track> newOrder = new ArrayList<>(order);
        newOrder.remove(position);
        order = shuffle ? List.copyOf(newOrder) : original;
        index = now == null ? -1 : order.indexOf(now); // positions after the removal moved
    }

    /** Moves to a song of the queue (the user double-clicked it in the Queue tab). */
    public Optional<Track> jumpTo(Track track) {
        int position = order.indexOf(track);
        if (position < 0) {
            return Optional.empty();
        }
        index = position;
        return current();
    }

    /** Keeps only the song that is playing. */
    public void clearUpcoming() {
        Track now = current().orElse(null);
        if (now == null) {
            clear();
        } else {
            original = List.of(now);
            order = original;
            index = 0;
        }
    }

    /** A copy of {@code list} with {@code track} inserted at {@code position} (lists are immutable). */
    private static List<Track> with(List<Track> list, int position, Track track) {
        List<Track> copy = new ArrayList<>(list);
        copy.add(Math.min(position, copy.size()), track);
        return List.copyOf(copy);
    }

    public void setShuffle(boolean on) {
        Track current = current().orElse(null);
        shuffle = on;
        rebuildOrder(current); // the current song stays where it is, the rest is re-ordered
    }

    public boolean isShuffle() {
        return shuffle;
    }

    public RepeatMode getRepeatMode() {
        return repeatMode;
    }

    public void cycleRepeatMode() {
        repeatMode = repeatMode.next();
    }

    private void rebuildOrder(Track current) {
        int position = current == null ? -1 : original.indexOf(current); // uses Track.equals (id)
        if (!shuffle) {
            order = original;
            index = position;
            return;
        }
        List<Track> shuffled = new ArrayList<>(original);
        if (position >= 0) {
            Track now = shuffled.remove(position);
            Collections.shuffle(shuffled, random);
            shuffled.add(0, now); // the playing song stays first
            index = 0;
        } else {
            Collections.shuffle(shuffled, random);
            index = -1;
        }
        order = shuffled;
    }
}
