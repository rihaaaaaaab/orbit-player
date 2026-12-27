package com.orbit.audio;

/**
 * Observer interface: anything that wants to react to the music implements this.
 *
 * <p><b>Pattern:</b> Observer. The player (the "subject") does not know who is
 * listening: it just calls {@link #onSpectrum} on every registered listener.
 * The visualizer is one listener; later the lyrics or a VU meter could be others.
 *
 * <p><b>Java concept:</b> a {@code @FunctionalInterface} has exactly one method,
 * so a listener can be written as a lambda: {@code levels -> draw(levels)}.
 */
@FunctionalInterface
public interface SpectrumListener {

    /**
     * @param levels one value per frequency band, from 0.0 (silence) to 1.0 (loudest).
     *               Index 0 = bass, last index = treble.
     */
    void onSpectrum(float[] levels);
}
