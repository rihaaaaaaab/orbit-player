package com.orbit.audio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** JUnit 5 tests: each @Test method checks one behaviour with assertions. */
class SpectrumNormalizerTest {

    @Test
    void silenceFloorBecomesZero() {
        assertEquals(0f, SpectrumNormalizer.normalize(-60f), 0.0001f);
    }

    @Test
    void zeroDecibelsBecomesOne() {
        assertEquals(1f, SpectrumNormalizer.normalize(0f), 0.0001f);
    }

    @Test
    void middleValueIsLinear() {
        assertEquals(0.5f, SpectrumNormalizer.normalize(-30f), 0.0001f);
    }

    @Test
    void outOfRangeValuesAreClamped() {
        assertEquals(0f, SpectrumNormalizer.normalize(-100f), 0.0001f);
        assertEquals(1f, SpectrumNormalizer.normalize(12f), 0.0001f);
    }

    @Test
    void normalizeAllKeepsLengthAndDoesNotModifyInput() {
        float[] input = {-60f, -30f, 0f};
        float[] output = SpectrumNormalizer.normalizeAll(input);
        assertArrayEquals(new float[]{0f, 0.5f, 1f}, output, 0.0001f);
        assertArrayEquals(new float[]{-60f, -30f, 0f}, input, 0.0001f);
    }
}
