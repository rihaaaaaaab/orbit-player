package com.orbit.model;

/**
 * The personal settings of a user: accent color and visualizer look. Stored in the user's row so
 * they are restored at the next login.
 *
 * <p><b>Java concept:</b> a record; {@link #DEFAULT} is a shared constant instance (safe to share
 * because a record is immutable).
 *
 * @param theme          the accent color
 * @param visualizerName the name of a {@code VisualizerStyle} (for example "Bars")
 */
public record UserSettings(Theme theme, String visualizerName) {

    public static final UserSettings DEFAULT = new UserSettings(Theme.VIOLET, "Bars");

    public UserSettings withTheme(Theme newTheme) {
        return new UserSettings(newTheme, visualizerName);
    }

    public UserSettings withVisualizer(String newName) {
        return new UserSettings(theme, newName);
    }
}
