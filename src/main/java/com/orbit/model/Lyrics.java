package com.orbit.model;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The lyrics of a song: either <b>synced</b> (every line has a start time, sorted) or
 * <b>plain</b> (just the text, no timing).
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>Immutability / defensive copy:</b> the constructor copies the list, so nobody
 *       can change the lyrics afterwards by keeping a reference to the original list.</li>
 *   <li><b>Streams:</b> sorting the lines and joining the plain text use streams.</li>
 *   <li><b>Binary search:</b> {@link #indexAt(double)} finds the current line in
 *       O(log n) instead of scanning the whole list 60 times per second.</li>
 *   <li><b>Static factory:</b> {@link #plain(String)} builds the unsynced variant.</li>
 * </ul>
 */
public final class Lyrics {

    private static final Lyrics EMPTY = new Lyrics(List.of(), true);

    private final List<LyricLine> lines;
    private final boolean synced;

    /** Synced lyrics: the lines are sorted by time. */
    public Lyrics(List<LyricLine> lines) {
        this(lines, true);
    }

    private Lyrics(List<LyricLine> lines, boolean synced) {
        this.lines = lines.stream()
                .sorted(Comparator.comparingDouble(LyricLine::time)) // stable: equal times keep their order
                .toList(); // toList() returns an unmodifiable list
        this.synced = synced;
    }

    /** Lyrics without timing (every line gets time 0). */
    public static Lyrics plain(String text) {
        List<LyricLine> lines = text.lines()
                .map(line -> new LyricLine(0, line.strip()))
                .toList();
        return new Lyrics(lines, false);
    }

    public static Lyrics empty() {
        return EMPTY;
    }

    public boolean isSynced() {
        return synced;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public int size() {
        return lines.size();
    }

    public LyricLine get(int index) {
        return lines.get(index);
    }

    public List<LyricLine> getLines() {
        return lines;
    }

    /** All the text, one line per row, without the timing. */
    public String plainText() {
        return lines.stream().map(LyricLine::text).collect(Collectors.joining("\n"));
    }

    /**
     * @return the index of the last line that started at or before {@code seconds},
     *         or -1 if the song has not reached the first line yet
     */
    public int indexAt(double seconds) {
        int low = 0;
        int high = lines.size() - 1;
        int found = -1;
        while (low <= high) {
            int middle = (low + high) >>> 1; // unsigned shift: no overflow for huge lists
            if (lines.get(middle).time() <= seconds) {
                found = middle;      // this line is a candidate, look for a later one
                low = middle + 1;
            } else {
                high = middle - 1;   // too late, look earlier
            }
        }
        return found;
    }
}
