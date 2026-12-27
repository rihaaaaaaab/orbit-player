package com.orbit.exception;

/**
 * Thrown when a login, a registration or a password change is refused for a reason the
 * user can fix: wrong password, email already taken, password too short...
 *
 * <p><b>Java concept:</b> a checked custom exception. It is different from
 * {@link DataAccessException} on purpose: "MySQL is down" (technical problem) and "wrong
 * password" (normal situation) are not handled the same way. The message is written to be
 * shown to the user as it is.
 */
public class AuthException extends Exception {

    public AuthException(String message) {
        super(message);
    }
}
