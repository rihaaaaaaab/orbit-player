package com.orbit.model;

/**
 * What the user is searching for: a song title, an artist, or an album. It decides how the text
 * typed in the search box is turned into a Deezer query.
 *
 * <p><b>Java concept:</b> an <b>enum with behavior</b>: each constant has its own label and
 * overrides {@link #toQuery(String)}. No {@code switch} or {@code if} is needed where the type is
 * used: {@code type.toQuery(text)} always does the right thing (polymorphism). The method is pure
 * text work, so it is unit tested without internet.
 *
 * <p>Deezer understands "advanced search": {@code artist:"daft punk"} only matches the artist
 * field, {@code album:"discovery"} only the album field.
 */
public enum SearchType {

    SONG("Songs") {
        @Override
        public String toQuery(String text) {
            return clean(text); // a plain query searches titles and artists together
        }
    },
    ARTIST("Artists") {
        @Override
        public String toQuery(String text) {
            return "artist:\"" + clean(text) + "\"";
        }
    },
    ALBUM("Albums") {
        @Override
        public String toQuery(String text) {
            return "album:\"" + clean(text) + "\"";
        }
    };

    private final String label;

    SearchType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** @param text what the user typed @return the query to send to the music source */
    public abstract String toQuery(String text);

    /** Quotes inside the text would break the advanced syntax, so they are removed. */
    private static String clean(String text) {
        return text.replace("\"", "").strip();
    }
}
