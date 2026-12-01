package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.port.out.PasswordVerifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Implements the {@link PasswordVerifier} port with the same {@link AuthenticationManager} as the login, so a
 * password check outside the login is counted for the brute-force protection and refused for a blocked user.
 */
@Component
public class AuthenticationManagerPasswordVerifier implements PasswordVerifier {

    private final AuthenticationManager authenticationManager;

    public AuthenticationManagerPasswordVerifier(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    /**
     * @throws org.springframework.security.core.AuthenticationException if the password is wrong or the user is
     *         blocked
     */
    @Override
    public void verify(String username, String password) {
        authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    }
}
