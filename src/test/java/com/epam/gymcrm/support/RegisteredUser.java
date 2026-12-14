package com.epam.gymcrm.support;

import com.epam.gymcrm.domain.model.Role;

/**
 * A user registered by a Cucumber scenario through the REST API, with the password the service generated, so that
 * later steps can log in as this user.
 *
 * @param username the generated username
 * @param password the current password: the generated one, or the new one after a password change
 * @param role     TRAINEE or TRAINER
 */
public record RegisteredUser(String username, String password, Role role) {

    /** The same user with a new password, after a successful password change. */
    public RegisteredUser withPassword(String newPassword) {
        return new RegisteredUser(username, newPassword, role);
    }

    /** The first part of the profile path: "/trainees" or "/trainers". */
    public String profilePath() {
        return (role == Role.TRAINEE ? "/trainees/" : "/trainers/") + username;
    }

    /** The password is never printed, for example in a failed assertion. */
    @Override
    public String toString() {
        return "RegisteredUser{username='" + username + "', role=" + role + "}";
    }
}
