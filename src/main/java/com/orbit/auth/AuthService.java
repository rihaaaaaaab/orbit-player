package com.orbit.auth;

import com.orbit.dao.UserDao;
import com.orbit.exception.AuthException;
import com.orbit.exception.DataAccessException;
import com.orbit.model.User;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The rules of accounts: what a valid email or password is, how to register, log in,
 * change a password or delete an account. It sits between the controllers and the
 * {@link UserDao}.
 *
 * <p><b>Why a separate class?</b> These rules are plain Java with no JavaFX and no SQL, so
 * they are unit tested with a fake in-memory {@code UserDao} (see {@code AuthServiceTest}).
 * The controllers only call it; the DAO only stores.
 *
 * <p><b>Java concepts:</b> dependency injection through the constructor (it receives the DAO
 * interface), {@link Pattern} (regular expression), {@link Optional}, checked exceptions
 * ({@link AuthException} for mistakes of the user, {@link DataAccessException} for database
 * problems).
 *
 * <p><b>Security notes:</b> the login error is the same for "unknown user" and "wrong
 * password", so nobody can use the form to discover which emails exist. Passwords are
 * hashed by {@link PasswordHasher} and never stored, logged or returned.
 */
public class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 6;
    private static final Pattern EMAIL_RULE = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final int MAX_DISPLAY_NAME_LENGTH = 50;
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final String BAD_LOGIN = "Wrong email or password";

    private final UserDao userDao;

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    /**
     * Creates an account and returns it (the user is then logged in).
     *
     * @param displayName the name shown in the window; if blank, the part of the email before the @ is used
     * @throws AuthException       a rule is broken (bad email, short password) or the name is taken
     * @throws DataAccessException the database is not available
     */
    public User register(String email, String displayName, String password)
            throws AuthException, DataAccessException {
        String cleanEmail = normalizeEmail(email);
        if (cleanEmail.length() > MAX_EMAIL_LENGTH || !EMAIL_RULE.matcher(cleanEmail).matches()) {
            throw new AuthException("Enter a valid email address (like name@example.com)");
        }
        checkPasswordRule(password);
        String cleanName = cleanDisplayName(displayName, cleanEmail.substring(0, cleanEmail.indexOf('@')));

        if (userDao.findByEmail(cleanEmail).isPresent()) {
            throw new AuthException("An account with this email already exists");
        }
        return userDao.create(cleanEmail, cleanName, PasswordHasher.hash(password));
    }

    /**
     * @return the user if the email and password match
     * @throws AuthException with a deliberately vague message when they do not
     */
    public User login(String email, String password) throws AuthException, DataAccessException {
        Optional<UserDao.Account> account = userDao.findByEmail(normalizeEmail(email));
        if (account.isEmpty() || !PasswordHasher.verify(password, account.get().passwordHash())) {
            throw new AuthException(BAD_LOGIN);
        }
        return account.get().user();
    }

    /** Changes the name shown in the window. @return the updated (new) user object */
    public User changeDisplayName(User user, String newDisplayName) throws AuthException, DataAccessException {
        String cleanName = cleanDisplayName(newDisplayName, null);
        if (cleanName.isEmpty()) {
            throw new AuthException("The name cannot be empty");
        }
        userDao.updateDisplayName(user.id(), cleanName);
        return user.withDisplayName(cleanName);
    }

    /** The old password is required, so someone at an unlocked computer cannot lock you out. */
    public void changePassword(User user, String oldPassword, String newPassword)
            throws AuthException, DataAccessException {
        requirePassword(user, oldPassword);
        checkPasswordRule(newPassword);
        userDao.updatePasswordHash(user.id(), PasswordHasher.hash(newPassword));
    }

    /** Deletes the account and all its data, after asking the password once more. */
    public void deleteAccount(User user, String password) throws AuthException, DataAccessException {
        requirePassword(user, password);
        userDao.delete(user.id());
    }

    // ----- helpers -----

    private void requirePassword(User user, String password) throws AuthException, DataAccessException {
        boolean ok = userDao.findByEmail(user.email())
                .map(account -> PasswordHasher.verify(password, account.passwordHash()))
                .orElse(false);
        if (!ok) {
            throw new AuthException("Wrong password");
        }
    }

    private static void checkPasswordRule(String password) throws AuthException {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new AuthException("Password: at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }

    /** Emails are case-insensitive: "Rihab@Mail.com" and "rihab@mail.com" are the same account. */
    private static String normalizeEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    private static String cleanDisplayName(String displayName, String fallback) {
        String name = displayName == null ? "" : displayName.strip();
        if (name.isEmpty() && fallback != null) {
            return fallback;
        }
        return name.length() > MAX_DISPLAY_NAME_LENGTH ? name.substring(0, MAX_DISPLAY_NAME_LENGTH) : name;
    }
}
