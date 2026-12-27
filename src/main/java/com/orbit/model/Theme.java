package com.orbit.model;

import javafx.scene.paint.Color;

/**
 * The accent color of the app (buttons, selected tabs, hearts, visualizer, profile header).
 *
 * <p><b>Java concept:</b> an <b>enum with fields</b>: each constant carries its label and color,
 * and {@link #fromName(String)} turns the text stored in the database back into a constant,
 * falling back to {@link #VIOLET} for anything unknown (a safe default instead of an exception).
 */
public enum Theme {

    VIOLET("Violet", "#8b6cff"),
    GREEN("Green", "#1ed760"),
    ORANGE("Orange", "#ff8a3d"),
    PINK("Pink", "#ff5fa2"),
    BLUE("Blue", "#3da5ff");

    private final String label;
    private final Color accent;

    Theme(String label, String hex) {
        this.label = label;
        this.accent = Color.web(hex);
    }

    public String label() {
        return label;
    }

    public Color accent() {
        return accent;
    }

    /** CSS value, for example {@code #8b6cff}. */
    public String hex() {
        return String.format("#%02x%02x%02x",
                Math.round(accent.getRed() * 255), Math.round(accent.getGreen() * 255), Math.round(accent.getBlue() * 255));
    }

    /** CSS value of a see-through version, used for selected rows and tabs. */
    public String softCss() {
        return String.format("rgba(%d, %d, %d, 0.55)",
                Math.round(accent.getRed() * 255), Math.round(accent.getGreen() * 255), Math.round(accent.getBlue() * 255));
    }

    /** @return the theme with this enum name, or VIOLET if the text is null or unknown */
    public static Theme fromName(String name) {
        for (Theme theme : values()) {
            if (theme.name().equalsIgnoreCase(name)) {
                return theme;
            }
        }
        return VIOLET;
    }
}
