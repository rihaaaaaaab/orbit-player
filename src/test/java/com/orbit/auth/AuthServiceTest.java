package com.orbit.auth;

import com.orbit.dao.UserDao;
import com.orbit.exception.AuthException;
import com.orbit.exception.DataAccessException;
import com.orbit.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the account rules with a fake in-memory DAO: no MySQL, no JavaFX. */
class AuthServiceTest {

    /** A tiny UserDao that keeps everything in a Map (the same idea as a fake in a mock-based test). */
    private static final class FakeUserDao implements UserDao {
        final Map<String, Account> accounts = new HashMap<>();
        int nextId = 1;

        @Override
        public void init() {
        }

        @Override
        public User create(String email, String displayName, String passwordHash) throws DataAccessException {
            if (accounts.containsKey(email)) {
                throw new DataAccessException("taken");
            }
            User user = new User(nextId++, email, displayName);
            accounts.put(email, new Account(user, passwordHash));
            return user;
        }

        @Override
        public Optional<Account> findByEmail(String email) {
            return Optional.ofNullable(accounts.get(email));
        }

        @Override
        public void updateDisplayName(int userId, String displayName) {
            accounts.replaceAll((name, account) -> account.user().id() == userId
                    ? new Account(account.user().withDisplayName(displayName), account.passwordHash())
                    : account);
        }

        @Override
        public void updatePasswordHash(int userId, String passwordHash) {
            accounts.replaceAll((name, account) -> account.user().id() == userId
                    ? new Account(account.user(), passwordHash)
                    : account);
        }

        @Override
        public void delete(int userId) {
            accounts.values().removeIf(account -> account.user().id() == userId);
        }

        @Override
        public Optional<byte[]> findAvatar(int userId) {
            return Optional.empty();
        }

        @Override
        public void updateAvatar(int userId, byte[] pngBytes) {
        }

        @Override
        public com.orbit.model.UserSettings findSettings(int userId) {
            return com.orbit.model.UserSettings.DEFAULT;
        }

        @Override
        public void updateSettings(int userId, com.orbit.model.UserSettings settings) {
        }

        @Override
        public List<String> findLikedArtists(int userId) {
            return List.of();
        }

        @Override
        public void likeArtist(int userId, String artistName) {
        }

        @Override
        public void unlikeArtist(int userId, String artistName) {
        }
    }

    private FakeUserDao dao;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        dao = new FakeUserDao();
        auth = new AuthService(dao);
    }

    @Test
    void registerThenLoginWorks() throws Exception {
        User registered = auth.register("Rihab@Mail.com", "Rihab G", "secret1");
        User loggedIn = auth.login("rihab@mail.com", "secret1");

        assertEquals(registered, loggedIn);
        assertEquals("rihab@mail.com", loggedIn.email());   // stored in lower case
        assertEquals("Rihab G", loggedIn.displayName());
    }

    @Test
    void emailIsCaseInsensitiveAtLogin() throws Exception {
        auth.register("rihab@mail.com", "", "secret1");
        assertEquals("rihab@mail.com", auth.login("  RIHAB@Mail.COM ", "secret1").email());
    }

    @Test
    void blankDisplayNameFallsBackToTheEmail() throws Exception {
        assertEquals("rihab", auth.register("rihab@mail.com", "   ", "secret1").displayName()); // part before the @
    }

    @Test
    void thePasswordIsStoredHashedNotInClear() throws Exception {
        auth.register("rihab@mail.com", "", "secret1");
        String stored = dao.accounts.get("rihab@mail.com").passwordHash();
        assertFalse(stored.contains("secret1"));
        assertTrue(PasswordHasher.verify("secret1", stored));
    }

    @Test
    void badEmailsAreRejected() {
        for (String bad : new String[]{"rihab", "no@dot", "@mail.com", "two@@mail.com", "has space@mail.com", "a@b.c d", ""}) {
            assertThrows(AuthException.class, () -> auth.register(bad, "", "secret1"), bad);
        }
    }

    @Test
    void shortPasswordIsRejected() {
        assertThrows(AuthException.class, () -> auth.register("rihab@mail.com", "", "12345"));
    }

    @Test
    void duplicateEmailIsRejectedEvenWithOtherCase() throws Exception {
        auth.register("rihab@mail.com", "", "secret1");
        assertThrows(AuthException.class, () -> auth.register("RIHAB@MAIL.com", "", "other-pass"));
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameMessage() throws Exception {
        auth.register("rihab@mail.com", "", "secret1");

        AuthException wrongPassword = assertThrows(AuthException.class, () -> auth.login("rihab@mail.com", "nope-nope"));
        AuthException unknownUser = assertThrows(AuthException.class, () -> auth.login("ghost@mail.com", "secret1"));

        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
    }

    @Test
    void changePasswordNeedsTheOldOne() throws Exception {
        User user = auth.register("rihab@mail.com", "", "secret1");

        assertThrows(AuthException.class, () -> auth.changePassword(user, "wrong-one", "newsecret"));
        auth.changePassword(user, "secret1", "newsecret");

        assertThrows(AuthException.class, () -> auth.login("rihab@mail.com", "secret1"));
        assertEquals(user, auth.login("rihab@mail.com", "newsecret"));
    }

    @Test
    void newPasswordMustRespectTheRule() throws Exception {
        User user = auth.register("rihab@mail.com", "", "secret1");
        assertThrows(AuthException.class, () -> auth.changePassword(user, "secret1", "abc"));
    }

    @Test
    void changeDisplayNameReturnsTheUpdatedUser() throws Exception {
        User user = auth.register("rihab@mail.com", "", "secret1");

        User renamed = auth.changeDisplayName(user, "  New Name ");

        assertEquals("New Name", renamed.displayName());
        assertEquals("New Name", auth.login("rihab@mail.com", "secret1").displayName());
        assertThrows(AuthException.class, () -> auth.changeDisplayName(user, "   "));
    }

    @Test
    void deleteAccountNeedsThePassword() throws Exception {
        User user = auth.register("rihab@mail.com", "", "secret1");

        assertThrows(AuthException.class, () -> auth.deleteAccount(user, "wrong-one"));
        assertTrue(dao.findByEmail("rihab@mail.com").isPresent());

        auth.deleteAccount(user, "secret1");
        assertTrue(dao.findByEmail("rihab@mail.com").isEmpty());
    }
}
