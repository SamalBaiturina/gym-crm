package com.epam.gymcrm.application.port.out;

/**
 * Checks a user's password against the stored hash with the same rules as the login: a wrong password counts as
 * a failed attempt, and a user blocked after too many of them is refused even with the right password.
 */
public interface PasswordVerifier {

    /**
     * @throws RuntimeException if the password is wrong (the API answers 401) or the user is blocked (429);
     *         the exception comes from the security layer and is translated by the web layer
     */
    void verify(String username, String password);
}
