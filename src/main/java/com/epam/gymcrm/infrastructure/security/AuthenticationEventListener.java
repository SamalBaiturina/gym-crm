package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.AuthenticationService;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/**
 * Receives the events that the {@code AuthenticationManager} publishes after every password check
 * (login and password change) and passes the result to the application's {@link AuthenticationService}.
 */
@Component
public class AuthenticationEventListener {

    private final AuthenticationService authenticationService;

    public AuthenticationEventListener(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        authenticationService.passwordAccepted(event.getAuthentication().getName());
    }

    /** An unknown username comes here too: Spring Security reports it as bad credentials. */
    @EventListener
    public void onBadCredentials(AuthenticationFailureBadCredentialsEvent event) {
        authenticationService.passwordRejected(event.getAuthentication().getName());
    }
}
