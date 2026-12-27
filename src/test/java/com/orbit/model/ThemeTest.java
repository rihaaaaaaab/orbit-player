package com.orbit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeTest {

    @Test
    void unknownOrMissingNamesFallBackToViolet() {
        assertEquals(Theme.VIOLET, Theme.fromName(null));
        assertEquals(Theme.VIOLET, Theme.fromName("nonsense"));
    }

    @Test
    void namesAreFoundWhateverTheCase() {
        assertEquals(Theme.GREEN, Theme.fromName("green"));
        assertEquals(Theme.PINK, Theme.fromName("PINK"));
    }

    @Test
    void cssValuesAreWellFormed() {
        for (Theme theme : Theme.values()) {
            assertTrue(theme.hex().matches("#[0-9a-f]{6}"), theme.hex());
            assertTrue(theme.softCss().startsWith("rgba("), theme.softCss());
        }
        assertEquals("#8b6cff", Theme.VIOLET.hex());
    }

    @Test
    void settingsAreUpdatedByCopy() {
        UserSettings changed = UserSettings.DEFAULT.withTheme(Theme.BLUE).withVisualizer("Dots");
        assertEquals(new UserSettings(Theme.BLUE, "Dots"), changed);
        assertEquals(Theme.VIOLET, UserSettings.DEFAULT.theme()); // the original did not change
    }
}
