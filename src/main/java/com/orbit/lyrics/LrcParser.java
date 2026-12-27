package com.orbit.lyrics;

import com.orbit.model.LyricLine;
import com.orbit.model.Lyrics;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the LRC format used for synced lyrics:
 *
 * <pre>
 * [ar:Artist]              (tag: ignored)
 * [00:12.50] First line
 * [00:15.00][01:30.25] A line that repeats
 * </pre>
 *
 * <p><b>Java concepts:</b> regular expressions ({@link Pattern}, {@link Matcher}),
 * {@code String.lines()}, Streams ({@code flatMap}), and a pure static method
 * (no state, so it is trivial to unit test).
 */
public final class LrcParser {

    /** [mm:ss], [mm:ss.xx] or [mm:ss.xxx]: groups = minutes, seconds, fraction (optional). */
    private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");

    /** Word-by-word timestamps of "enhanced LRC", like {@code <00:12.30>}: we drop them. */
    private static final Pattern WORD_TIMESTAMP = Pattern.compile("<\\d+:\\d+(?:[.:]\\d+)?>");

    private LrcParser() {
    }

    /** Parses a whole .lrc text. Lines without a timestamp are ignored. Never returns null. */
    public static Lyrics parse(String lrcText) {
        if (lrcText == null || lrcText.isBlank()) {
            return Lyrics.empty();
        }
        List<LyricLine> lines = lrcText.lines()                 // Stream<String>, one per line
                .flatMap(line -> parseLine(line).stream())      // one text line -> 0..n LyricLine
                .toList();
        return new Lyrics(lines);                               // the constructor sorts by time
    }

    /** A line may start with several timestamps: it is then repeated at each time. */
    private static List<LyricLine> parseLine(String rawLine) {
        String line = rawLine.strip();
        List<Double> times = new ArrayList<>();
        Matcher matcher = TIMESTAMP.matcher(line);
        int position = 0;
        while (position < line.length()) {
            matcher.region(position, line.length());
            if (!matcher.lookingAt()) { // the next characters are not a timestamp: stop
                break;
            }
            times.add(toSeconds(matcher));
            position = matcher.end();
        }
        String text = WORD_TIMESTAMP.matcher(line.substring(position)).replaceAll("").strip();
        return times.stream().map(time -> new LyricLine(time, text)).toList();
    }

    private static double toSeconds(Matcher matcher) {
        double minutes = Integer.parseInt(matcher.group(1));
        double seconds = Integer.parseInt(matcher.group(2));
        // "45" means .45 s, "5" means .5 s, "456" means .456 s: we read the digits after "0."
        double fraction = matcher.group(3) == null ? 0 : Double.parseDouble("0." + matcher.group(3));
        return minutes * 60 + seconds + fraction;
    }
}
