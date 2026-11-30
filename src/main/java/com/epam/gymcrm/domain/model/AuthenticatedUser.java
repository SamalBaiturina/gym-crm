package com.epam.gymcrm.domain.model;

import com.epam.gymcrm.domain.exception.ForbiddenOperationException;
import com.epam.gymcrm.domain.exception.ValidationException;

import java.util.Locale;

/**
 * Who is calling: the username, the role and whether the account is active. It is the result of
 * authentication and holds no password, so the password is not passed around after it has been checked.
 */
public record AuthenticatedUser(String username, Role role, boolean active) {

    public AuthenticatedUser {
        if (username == null || username.isBlank()) {
            throw new ValidationException("username is required");
        }
        if (role == null) {
            throw new ValidationException("role is required");
        }
    }

    /**
     * Stops an operation that belongs to another role.
     *
     * @throws ForbiddenOperationException if the user does not have the expected role
     */
    public void requireRole(Role expected) {
        if (role != expected) {
            throw new ForbiddenOperationException(
                    "This operation is available only to a " + expected.name().toLowerCase(Locale.ROOT));
        }
    }
}
