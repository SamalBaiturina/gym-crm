package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.LoginAttemptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;

import java.time.Duration;
import java.util.Optional;

/**
 * A decorator around the real {@link AuthenticationManager}: it refuses the password check of a username that
 * {@link LoginAttemptService} has blocked, before the account is loaded or the password compared. The check depends
 * only on the username, so an unknown username is blocked the same way and the answer does not reveal which
 * usernames exist. A refused attempt reaches no provider, publishes no event and is not counted as a new failure.
 */
public class LoginBlockingAuthenticationManager implements AuthenticationManager {

    private static final Logger log = LoggerFactory.getLogger(LoginBlockingAuthenticationManager.class);

    private final AuthenticationManager delegate;
    private final LoginAttemptService loginAttemptService;

    public LoginBlockingAuthenticationManager(AuthenticationManager delegate, LoginAttemptService loginAttemptService) {
        this.delegate = delegate;
        this.loginAttemptService = loginAttemptService;
    }

    /**
     * @throws LoginBlockedException if the username is blocked, even when the password is right
     */
    @Override
    public Authentication authenticate(Authentication authentication) {
        String username = authentication.getName();
        Optional<Duration> remaining = loginAttemptService.remainingBlock(username);
        if (remaining.isPresent()) {
            LoginBlockedException blocked = new LoginBlockedException(remaining.get());
            log.warn("Password check refused: username={} is blocked for {} more seconds",
                    username, blocked.retryAfterSeconds());
            throw blocked;
        }
        return delegate.authenticate(authentication);
    }
}
