package com.epam.gymcrm.infrastructure.web;

import com.epam.gymcrm.application.service.AccountService;
import com.epam.gymcrm.application.service.AuthenticationService;
import com.epam.gymcrm.application.service.LoginAttemptService;
import com.epam.gymcrm.application.service.TraineeService;
import com.epam.gymcrm.application.service.TrainerService;
import com.epam.gymcrm.application.service.TrainingService;
import com.epam.gymcrm.application.service.TrainingTypeService;
import com.epam.gymcrm.application.service.UserAccount;
import com.epam.gymcrm.domain.model.Role;
import com.epam.gymcrm.infrastructure.security.AccountUserDetailsService;
import com.epam.gymcrm.infrastructure.security.CorsConfig;
import com.epam.gymcrm.infrastructure.security.JsonSecurityErrorHandler;
import com.epam.gymcrm.infrastructure.security.JwtLogoutHandler;
import com.epam.gymcrm.infrastructure.security.JwtService;
import com.epam.gymcrm.infrastructure.security.PasswordEncoderConfig;
import com.epam.gymcrm.infrastructure.security.RevokedTokenStore;
import com.epam.gymcrm.infrastructure.security.SecurityConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.when;

/**
 * Base class for the controller tests. {@code @WebMvcTest} starts only the web layer: the controllers,
 * the error handler and the two logging filters. The imported classes add the real Spring Security chain
 * with JWT, so every request goes through the same authentication and access rules as in the application.
 * The services are replaced with mocks, which Spring resets after every test. All subclasses share one context.
 */
@WebMvcTest
@Import({SecurityConfig.class, JwtService.class, AccountUserDetailsService.class,
        JsonSecurityErrorHandler.class, PasswordEncoderConfig.class,
        RevokedTokenStore.class, JwtLogoutHandler.class, CorsConfig.class})
abstract class ControllerTestBase {

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected JwtService jwtService;

    @MockitoBean
    protected AuthenticationService authenticationService;
    @MockitoBean
    protected AccountService accountService;
    @MockitoBean
    protected TraineeService traineeService;
    @MockitoBean
    protected TrainerService trainerService;
    @MockitoBean
    protected TrainingService trainingService;
    @MockitoBean
    protected TrainingTypeService trainingTypeService;
    @MockitoBean
    protected LoginAttemptService loginAttemptService;

    /** The role of every account given in this test, so that its token carries the right role. */
    private final Map<String, Role> roles = new HashMap<>();

    /**
     * Lets the JWT filter find the account of the username. Without it a token of this user is rejected
     * with 401, as for a deleted account.
     */
    protected void givenAccount(String username, Role role, boolean active) {
        givenAccount(new UserAccount(username, "unused-hash", role, active));
    }

    /** The account is found both ways: by username (login) and by username and role (a request with a token). */
    protected void givenAccount(UserAccount account) {
        when(authenticationService.findAccount(account.username())).thenReturn(Optional.of(account));
        when(authenticationService.findAccount(account.username(), account.role())).thenReturn(Optional.of(account));
        roles.put(account.username(), account.role());
    }

    /**
     * The value of the Authorization header with a fresh valid token of the user. The role in the token is the
     * one of {@code givenAccount}, TRAINEE for a user that was not given.
     */
    protected String bearer(String username) {
        return "Bearer " + jwtService.issue(username, roles.getOrDefault(username, Role.TRAINEE));
    }
}
