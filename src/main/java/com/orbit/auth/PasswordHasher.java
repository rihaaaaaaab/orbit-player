package com.orbit.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Turns a password into a safe text to store in the database, and checks a password
 * against that text later. The real password is NEVER stored.
 *
 * <p><b>Why not a simple hash like SHA-256?</b> It is far too fast: an attacker could try
 * billions of passwords per second. PBKDF2 repeats the calculation 120,000 times on purpose,
 * so every guess is slow. A random <b>salt</b> (different for each user) means two users with
 * the same password get different hashes, and prepared tables ("rainbow tables") are useless.
 *
 * <p><b>Java concepts:</b> {@link SecureRandom} (cryptographic random numbers),
 * {@link SecretKeyFactory} (PBKDF2 is built into the JDK, so no external library),
 * {@link Base64} (bytes to text), and {@link MessageDigest#isEqual} (comparison that always
 * takes the same time, so the timing cannot reveal how many bytes matched).
 *
 * <p>Stored format, one text field: {@code pbkdf2$120000$<salt in base64>$<hash in base64>}.
 * Keeping the number of iterations inside the text lets us raise it later without breaking
 * old accounts.
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    /** @return the text to store for this password (a new random salt each time) */
    public static String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = derive(password, salt, ITERATIONS);
        return "pbkdf2$" + ITERATIONS + "$" + encode(salt) + "$" + encode(hash);
    }

    /**
     * @param stored the text produced earlier by {@link #hash(String)}
     * @return true if {@code password} is the one that produced {@code stored}
     */
    public static boolean verify(String password, String stored) {
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !"pbkdf2".equals(parts[0])) {
            return false; // not our format: never accept
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derive(password, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) { // bad number or bad base64
            return false;
        }
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            // PBKDF2 exists in every JDK 21: if this happens the installation is broken.
            throw new IllegalStateException("Password hashing is not available", e);
        } finally {
            spec.clearPassword(); // wipe the password copy from memory
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}
