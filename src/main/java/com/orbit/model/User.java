package com.orbit.model;

/**
 * A person who has an account in Orbit Player. It never contains the password (not even
 * the hash): that part stays inside the DAO and the {@code auth} package.
 *
 * <p><b>Java concept:</b> a <b>record</b>: immutable data with constructor, getters,
 * {@code equals}, {@code hashCode} and {@code toString} written by the compiler. To "change"
 * a user (new display name) we create a new record with {@link #withDisplayName(String)}.
 *
 * @param id          primary key in the database
 * @param email       unique login email, lower case (for example "rihab@mail.com")
 * @param displayName the name shown in the window (can contain spaces and capitals)
 */
public record User(int id, String email, String displayName) {

    /** @return a copy of this user with another display name (records are immutable). */
    public User withDisplayName(String newDisplayName) {
        return new User(id, email, newDisplayName);
    }
}
