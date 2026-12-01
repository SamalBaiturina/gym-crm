package com.epam.gymcrm.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The password check outside the login uses the same AuthenticationManager as the login. */
@ExtendWith(MockitoExtension.class)
class AuthenticationManagerPasswordVerifierTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @InjectMocks
    private AuthenticationManagerPasswordVerifier verifier;

    @Test
    void thePasswordIsCheckedByTheAuthenticationManager() {
        verifier.verify("John.Smith", "secret");

        ArgumentCaptor<Authentication> attempt = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(attempt.capture());
        assertEquals("John.Smith", attempt.getValue().getName());
        assertEquals("secret", attempt.getValue().getCredentials());
    }

    @Test
    void aWrongPasswordIsPassedOn() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class, () -> verifier.verify("John.Smith", "wrong"));
    }
}
