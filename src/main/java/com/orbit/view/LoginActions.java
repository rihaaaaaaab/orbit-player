package com.orbit.view;

/**
 * What the login screen can ask the application to do.
 *
 * <p><b>Pattern:</b> MVC, same idea as {@link LibraryActions}: the view defines the interface,
 * the controller implements it. The view never knows what a database or a password hash is.
 */
public interface LoginActions {

    default void onLogin(String email, String password) {
    }

    default void onRegister(String email, String displayName, String password) {
    }
}
