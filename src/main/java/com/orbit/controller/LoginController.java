package com.orbit.controller;

import com.orbit.auth.AuthService;
import com.orbit.dao.UserDao;
import com.orbit.exception.AuthException;
import com.orbit.exception.DataAccessException;
import com.orbit.model.User;
import com.orbit.service.Background;
import com.orbit.view.LoginActions;
import com.orbit.view.LoginView;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Handles the login screen: checks the account in a background thread, then tells the
 * application who is logged in.
 *
 * <p><b>Patterns / concepts:</b> MVC Controller implementing the view's {@link LoginActions};
 * the database call (and the slow password hashing, about 0.1 s on purpose) runs through
 * {@link Background}, so the window never freezes. The result is a {@link User} handed to a
 * {@link Consumer} callback: this class does not know how the player screen is built
 * ({@code App} does).
 */
public class LoginController implements LoginActions {

    private final LoginView view;
    private final AuthService auth;
    private final UserDao userDao;
    private final Consumer<User> onLoggedIn;
    private boolean tablesReady; // the schema is created once, at the first request

    public LoginController(LoginView view, AuthService auth, UserDao userDao, Consumer<User> onLoggedIn) {
        this.view = view;
        this.auth = auth;
        this.userDao = userDao;
        this.onLoggedIn = onLoggedIn;
        view.setActions(this);
    }

    @Override
    public void onLogin(String email, String password) {
        if (email.isBlank() || password.isEmpty()) {
            view.showError("Enter your email and your password");
            return;
        }
        runRequest(() -> auth.login(email, password));
    }

    @Override
    public void onRegister(String email, String displayName, String password) {
        runRequest(() -> auth.register(email, displayName, password));
    }

    /** Shared by login and register: same busy state, same error handling. */
    private void runRequest(Callable<User> request) {
        view.setBusy(true);
        view.showInfo("Please wait...");
        Background.run(
                () -> {
                    if (!tablesReady) {
                        userDao.init(); // CREATE TABLE IF NOT EXISTS ... (and the small upgrade)
                        tablesReady = true;
                    }
                    return request.call();
                },
                user -> {
                    view.setBusy(false);
                    view.clearPasswords();
                    onLoggedIn.accept(user);
                },
                error -> {
                    view.setBusy(false);
                    view.clearPasswords();
                    view.showError(readableMessage(error));
                });
    }

    /** AuthException: the message is for the user. Database problem: say where to look. */
    private static String readableMessage(Throwable error) {
        if (error instanceof AuthException) {
            return error.getMessage();
        }
        if (error instanceof DataAccessException) {
            return "Database unavailable (is MySQL running? see config.properties): " + error.getMessage();
        }
        return "Unexpected error: " + error.getMessage();
    }
}
