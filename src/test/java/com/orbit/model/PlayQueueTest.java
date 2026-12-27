package com.orbit.model;

import com.orbit.model.PlayQueue.RepeatMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayQueueTest {

    private final Track a = song("1");
    private final Track b = song("2");
    private final Track c = song("3");
    private PlayQueue queue;

    private static Track song(String id) {
        return Track.remote(id, "Song " + id, "Artist", null, null, 100);
    }

    @BeforeEach
    void startOnB() {
        queue = new PlayQueue(new Random(7));
        queue.setTracks(List.of(a, b, c), b);
    }

    @Test
    void startsOnTheChosenTrack() {
        assertEquals(b, queue.current().orElseThrow());
    }

    @Test
    void nextAndPreviousWalkTheList() {
        assertEquals(c, queue.next().orElseThrow());
        assertEquals(b, queue.previous().orElseThrow());
        assertEquals(a, queue.previous().orElseThrow());
    }

    @Test
    void endOfListStopsWhenRepeatIsOff() {
        queue.next(); // c
        assertTrue(queue.next().isEmpty());
    }

    @Test
    void previousOnTheFirstTrackStaysOnIt() {
        queue.previous(); // a
        assertEquals(a, queue.previous().orElseThrow());
    }

    @Test
    void repeatAllWrapsAround() {
        queue.cycleRepeatMode(); // OFF -> ALL
        queue.next();            // c
        assertEquals(a, queue.next().orElseThrow());
        assertEquals(c, queue.previous().orElseThrow());
    }

    @Test
    void repeatOneReplaysTheSameSongWhenItEnds() {
        queue.cycleRepeatMode();
        queue.cycleRepeatMode(); // OFF -> ALL -> ONE
        assertEquals(RepeatMode.ONE, queue.getRepeatMode());
        assertEquals(b, queue.advanceOnEnd().orElseThrow());
        assertEquals(c, queue.next().orElseThrow()); // but the "next" button still moves on
    }

    @Test
    void repeatModeCyclesOffAllOneOff() {
        assertEquals(RepeatMode.OFF, queue.getRepeatMode());
        queue.cycleRepeatMode();
        assertEquals(RepeatMode.ALL, queue.getRepeatMode());
        queue.cycleRepeatMode();
        assertEquals(RepeatMode.ONE, queue.getRepeatMode());
        queue.cycleRepeatMode();
        assertEquals(RepeatMode.OFF, queue.getRepeatMode());
    }

    @Test
    void endOfSongMovesOnWhenNotRepeatingOne() {
        assertEquals(c, queue.advanceOnEnd().orElseThrow());
        assertTrue(queue.advanceOnEnd().isEmpty());
    }

    @Test
    void shuffleKeepsTheCurrentSongAndEveryTrackExactlyOnce() {
        queue.setShuffle(true);
        assertEquals(b, queue.current().orElseThrow());

        Set<String> seen = new HashSet<>();
        seen.add(queue.current().orElseThrow().getId());
        queue.cycleRepeatMode(); // ALL, so we can keep going
        for (int i = 0; i < 2; i++) {
            seen.add(queue.next().orElseThrow().getId());
        }
        assertEquals(Set.of("1", "2", "3"), seen);
    }

    @Test
    void turningShuffleOffRestoresTheOriginalOrderAroundTheCurrentSong() {
        queue.setShuffle(true);
        queue.setShuffle(false);
        assertEquals(b, queue.current().orElseThrow());
        assertEquals(c, queue.next().orElseThrow());
        assertEquals(b, queue.previous().orElseThrow());
        assertEquals(a, queue.previous().orElseThrow());
        assertFalse(queue.isShuffle());
    }

    @Test
    void emptyQueueGivesNothing() {
        PlayQueue empty = new PlayQueue();
        assertTrue(empty.isEmpty());
        assertTrue(empty.next().isEmpty());
        assertTrue(empty.previous().isEmpty());
        assertTrue(empty.advanceOnEnd().isEmpty());
    }

    @Test
    void clearEmptiesTheQueue() {
        queue.clear();
        assertTrue(queue.isEmpty());
        assertTrue(queue.current().isEmpty());
    }

    // ----- editing the queue (Queue tab) -----

    @Test
    void upcomingIsWhatPlaysAfterTheCurrentSong() {
        assertEquals(List.of(c), queue.upcoming());
    }

    @Test
    void addToEndAppendsAndRefusesDuplicates() {
        Track d = song("4");
        assertTrue(queue.addToEnd(d));
        assertFalse(queue.addToEnd(d));
        assertFalse(queue.addToEnd(a)); // already in the queue (even if already played)
        assertEquals(List.of(c, d), queue.upcoming());
    }

    @Test
    void playNextInsertsRightAfterTheCurrentSong() {
        Track d = song("4");
        queue.addNext(d);
        assertEquals(List.of(d, c), queue.upcoming());
        assertEquals(d, queue.next().orElseThrow());
    }

    @Test
    void removedUpcomingSongIsSkipped() {
        queue.removeUpcoming(c);
        assertTrue(queue.upcoming().isEmpty());
        assertEquals(b, queue.current().orElseThrow()); // the playing song is untouched
        queue.removeUpcoming(b);                         // the current song cannot be removed
        assertEquals(b, queue.current().orElseThrow());
    }

    @Test
    void jumpToMovesThePositionAndKeepsTheRest() {
        assertEquals(a, queue.jumpTo(a).orElseThrow());
        assertEquals(List.of(b, c), queue.upcoming());
        assertTrue(queue.jumpTo(song("99")).isEmpty());
    }

    @Test
    void clearUpcomingKeepsOnlyTheCurrentSong() {
        queue.clearUpcoming();
        assertEquals(b, queue.current().orElseThrow());
        assertTrue(queue.upcoming().isEmpty());
        assertTrue(queue.next().isEmpty());
    }

    @Test
    void editingWorksWhileShuffled() {
        queue.setShuffle(true);
        Track d = song("4");
        queue.addNext(d);
        assertEquals(d, queue.upcoming().get(0));
        queue.removeUpcoming(d);
        assertEquals(2, queue.upcoming().size()); // a and c are still waiting
    }
}
