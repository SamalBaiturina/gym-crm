package com.epam.gymcrm.domain.model;

import com.epam.gymcrm.domain.exception.ForbiddenOperationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthenticatedUserTest {

    private final AuthenticatedUser trainee = new AuthenticatedUser("John.Smith", Role.TRAINEE, true);

    @Test
    void keepsUsernameRoleAndActiveFlag() {
        assertEquals("John.Smith", trainee.username());
        assertEquals(Role.TRAINEE, trainee.role());
        assertEquals(true, trainee.active());
    }

    @Test
    void requiresUsernameAndRole() {
        assertThrows(IllegalArgumentException.class, () -> new AuthenticatedUser(null, Role.TRAINEE, true));
        assertThrows(IllegalArgumentException.class, () -> new AuthenticatedUser(" ", Role.TRAINEE, true));
        assertThrows(IllegalArgumentException.class, () -> new AuthenticatedUser("John.Smith", null, true));
    }

    @Test
    void requireRole_passesForTheSameRole() {
        assertDoesNotThrow(() -> trainee.requireRole(Role.TRAINEE));
    }

    @Test
    void requireRole_isForbiddenForAnotherRole() {
        ForbiddenOperationException e =
                assertThrows(ForbiddenOperationException.class, () -> trainee.requireRole(Role.TRAINER));

        assertEquals("This operation is available only to a trainer", e.getMessage());
    }

    @Test
    void theNameOfThePrincipalIsTheUsername() {
        assertEquals("John.Smith", trainee.getName());
    }
}
