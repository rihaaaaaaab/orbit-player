package com.orbit.exception;

/**
 * Thrown by the DAO layer when a database operation fails.
 *
 * <p><b>Java concept:</b> <i>exception translation</i>. JDBC throws {@code SQLException},
 * a low-level technical exception. The DAO catches it and rethrows this one, with a
 * readable message, so the rest of the app does not depend on JDBC.
 */
public class DataAccessException extends Exception {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
