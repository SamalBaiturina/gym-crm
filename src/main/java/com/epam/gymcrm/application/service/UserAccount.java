package com.epam.gymcrm.application.service;

import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import com.epam.gymcrm.domain.model.User;

/**
 * What authentication needs to know about an account: the username, the stored password hash, the role and
 * the active flag. toString never prints the hash.
 */
public record UserAccount(String username, String passwordHash, Role role, boolean active) {

    static UserAccount of(User user, Role role) {
        return new UserAccount(user.username(), user.password(), role, user.isActive());
    }

    /** The caller as the controllers and services see him, without the password hash. */
    public AuthenticatedUser toAuthenticatedUser() {
        return new AuthenticatedUser(username, role, active);
    }

    @Override
    public String toString() {
        return "UserAccount{username='" + username + "', role=" + role + ", active=" + active + "}";
    }
}
