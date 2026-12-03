package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.AuthenticationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;

import java.util.List;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthenticationEventListenerTest {

    @Mock
    private AuthenticationService authenticationService;
    @InjectMocks
    private AuthenticationEventListener listener;

    @Test
    void aPassedPasswordCheckIsReported() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated("John.Smith", null, List.of());

        listener.onSuccess(new AuthenticationSuccessEvent(authentication));

        verify(authenticationService).passwordAccepted("John.Smith");
    }

    @Test
    void aWrongPasswordIsReported() {
        var attempt = UsernamePasswordAuthenticationToken.unauthenticated("John.Smith", "wrong");

        listener.onBadCredentials(
                new AuthenticationFailureBadCredentialsEvent(attempt, new BadCredentialsException("Bad credentials")));

        verify(authenticationService).passwordRejected("John.Smith");
    }
}
