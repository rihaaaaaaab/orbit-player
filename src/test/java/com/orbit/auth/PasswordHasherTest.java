package com.orbit.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void correctPasswordIsAccepted() {
        String stored = PasswordHasher.hash("secret123");
        assertTrue(PasswordHasher.verify("secret123", stored));
    }

    @Test
    void wrongPasswordIsRejected() {
        String stored = PasswordHasher.hash("secret123");
        assertFalse(PasswordHasher.verify("Secret123", stored));
        assertFalse(PasswordHasher.verify("", stored));
    }

    @Test
    void samePasswordGivesDifferentHashesBecauseOfTheRandomSalt() {
        assertNotEquals(PasswordHasher.hash("same"), PasswordHasher.hash("same"));
    }

    @Test
    void storedTextNeverContainsThePassword() {
        assertFalse(PasswordHasher.hash("hunter2hunter2").contains("hunter2"));
    }

    @Test
    void garbageInTheDatabaseIsNeverAccepted() {
        assertFalse(PasswordHasher.verify("x", "not a hash"));
        assertFalse(PasswordHasher.verify("x", "pbkdf2$abc$!!$??"));
        assertFalse(PasswordHasher.verify("x", ""));
    }
}
