package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.LoginAttemptService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginBlockingAuthenticationManagerTest {

    @Mock
    private AuthenticationManager delegate;
    @Mock
    private LoginAttemptService loginAttemptService;
    @InjectMocks
    private LoginBlockingAuthenticationManager manager;

    private final Authentication attempt = UsernamePasswordAuthenticationToken.unauthenticated("John.Smith", "secret");

    @Test
    void aUsernameThatIsNotBlockedGoesToThePasswordCheck() {
        Authentication result = UsernamePasswordAuthenticationToken.authenticated("John.Smith", null, List.of());
        when(loginAttemptService.remainingBlock("John.Smith")).thenReturn(Optional.empty());
        when(delegate.authenticate(attempt)).thenReturn(result);

        assertSame(result, manager.authenticate(attempt));
    }

    @Test
    void aBlockedUsernameIsRefusedWithoutAPasswordCheck() {
        when(loginAttemptService.remainingBlock("John.Smith")).thenReturn(Optional.of(Duration.ofSeconds(120)));

        LoginBlockedException e = assertThrows(LoginBlockedException.class, () -> manager.authenticate(attempt));

        assertEquals(120, e.retryAfterSeconds());
        verifyNoInteractions(delegate);
    }

    @Test
    void theRetryAfterIsRoundedUpToWholeSeconds() {
        assertEquals(91, new LoginBlockedException(Duration.ofMillis(90_200)).retryAfterSeconds());
        assertEquals(1, new LoginBlockedException(Duration.ofMillis(1)).retryAfterSeconds());
    }
}
