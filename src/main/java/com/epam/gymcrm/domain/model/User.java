package com.epam.gymcrm.domain.model;

/**
 * Account data shared by trainees and trainers. The password field holds the stored hash; only the profile
 * returned right after registration carries the plain generated password, once. toString never prints the password.
 */
public record User(String firstName, String lastName, String username,
                   String password, boolean isActive) {

    public static User of(String firstName, String lastName) {
        return new User(firstName, lastName, null, null, false);
    }

    public User withCredentials(String username, String password) {
        return new User(firstName, lastName, username, password, true);
    }

    public User withNames(String firstName, String lastName) {
        return new User(firstName, lastName, username, password, isActive);
    }

    public User withPassword(String password) {
        return new User(firstName, lastName, username, password, isActive);
    }

    public User withActive(boolean isActive) {
        return new User(firstName, lastName, username, password, isActive);
    }

    @Override
    public String toString() {
        return "User{firstName='" + firstName + "', lastName='" + lastName
                + "', username='" + username + "', isActive=" + isActive + "}";
    }
}
