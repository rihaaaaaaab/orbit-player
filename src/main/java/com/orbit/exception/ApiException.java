package com.orbit.exception;

/**
 * Thrown when an online service (Deezer, LRCLIB) cannot be reached or answers badly.
 *
 * <p><b>Java concept:</b> custom checked exception. Callers must handle it, which
 * makes "the network can fail" visible in the method signatures
 * ({@code throws ApiException}).
 */
public class ApiException extends Exception {

    public ApiException(String message) {
        super(message);
    }

    public ApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
