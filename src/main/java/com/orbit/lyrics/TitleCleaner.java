package com.orbit.lyrics;

/**
 * Cleans a song title before looking for its lyrics: streaming catalogs add things like
 * "(feat. Someone)" or "- Radio Edit" that lyrics databases do not have.
 *
 * <p><b>Java concept:</b> regular expressions with {@code String.replaceAll}; a pure static
 * method, easy to unit test.
 */
public final class TitleCleaner {

    private TitleCleaner() {
    }

    /** "Instant Crush (feat. Julian)" -> "Instant Crush"; "Get Lucky - Radio Edit" -> "Get Lucky". */
    public static String clean(String title) {
        if (title == null) {
            return "";
        }
        String cleaned = title
                .replaceAll("\\s*[(\\[][^)\\]]*[)\\]]", "") // anything in (...) or [...]
                .replaceAll("\\s+-\\s+.*$", "")            // " - Remastered 2011", " - Radio Edit"
                .strip();
        return cleaned.isEmpty() ? title.strip() : cleaned; // never return an empty title
    }
}
