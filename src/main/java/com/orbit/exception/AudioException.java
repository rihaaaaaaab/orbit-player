package com.orbit.exception;

/**
 * Thrown when an audio file cannot be loaded or played.
 *
 * <p><b>Java concept:</b> custom <i>checked</i> exception. Because it extends
 * {@link Exception} (not RuntimeException), the compiler forces callers to
 * handle it with try/catch or declare it with {@code throws}. We use it for
 * failures that can really happen at runtime (missing file, unsupported format).
 */
public class AudioException extends Exception {

    public AudioException(String message) {
        super(message);
    }

    /** Keeps the original error ("cause") so the real reason is not lost. */
    public AudioException(String message, Throwable cause) {
        super(message, cause);
    }
}
