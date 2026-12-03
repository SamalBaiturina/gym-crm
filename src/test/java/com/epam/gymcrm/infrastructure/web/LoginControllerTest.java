package com.epam.gymcrm.infrastructure.web;

import com.epam.gymcrm.application.service.UserAccount;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import com.epam.gymcrm.infrastructure.security.LoginBlockedException;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login and password change. The passwords are checked by Spring Security against real BCrypt hashes. */
class LoginControllerTest extends ControllerTestBase {

    private static final String PASSWORD = "secret12345";

    @Autowired
    private PasswordEncoder passwordEncoder;

    /** An account whose stored hash really belongs to PASSWORD, so the real password check can pass. */
    private void givenAccountWithPassword(String username, Role role, boolean active) {
        givenAccount(new UserAccount(username, passwordEncoder.encode(PASSWORD), role, active));
    }

    private static String loginBody(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private static String changeBody(String oldPassword, String newPassword) {
        return "{\"oldPassword\":\"" + oldPassword + "\",\"newPassword\":\"" + newPassword + "\"}";
    }

    @Test
    void loginReturnsATokenOfTheUser() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);

        String response = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("John.Smith", PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(response, "$.token");
        assertEquals("John.Smith", jwtService.parse(token).getSubject());
        assertEquals(Role.TRAINEE, jwtService.role(jwtService.parse(token)));
    }

    @Test
    void aDeactivatedUserCanLogInSoThatHeCanActivateHimself() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, false);

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("John.Smith", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void aWrongPasswordIs401() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("John.Smith", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.type").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.details[0]").value("Invalid username or password"));
    }

    @Test
    void anUnknownUsernameGetsTheSameAnswerAsAWrongPassword() throws Exception {
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("nobody", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.details[0]").value("Invalid username or password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"username\":\"John.Smith\"}", "{\"username\":\" \",\"password\":\"x\"}", "not json"})
    void loginRejectsAnIncompleteBody(String body) throws Exception {
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationService);
    }

    @Test
    void changePasswordPassesTheCallerAndBothPasswordsToTheService() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);

        mockMvc.perform(put("/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody(PASSWORD, "newSecret1")))
                .andExpect(status().isOk());

        verify(accountService).changePassword(
                new AuthenticatedUser("John.Smith", Role.TRAINEE, true), PASSWORD, "newSecret1");
    }

    @Test
    void changePasswordOfATrainerPassesTheTrainer() throws Exception {
        givenAccountWithPassword("Anna.Brown", Role.TRAINER, true);

        mockMvc.perform(put("/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("Anna.Brown"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody(PASSWORD, "newSecret1")))
                .andExpect(status().isOk());

        verify(accountService).changePassword(
                new AuthenticatedUser("Anna.Brown", Role.TRAINER, true), PASSWORD, "newSecret1");
    }

    @Test
    void changePasswordWithAWrongOldPasswordIs401() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);
        doThrow(new BadCredentialsException("Bad credentials"))
                .when(accountService).changePassword(any(), any(), any());

        mockMvc.perform(put("/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody("wrong", "newSecret1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.details[0]").value("Invalid username or password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"newPassword\":\"newSecret1\"}", "{\"oldPassword\":\"secret12345\",\"newPassword\":\" \"}"})
    void changePasswordRejectsAnIncompleteBody(String body) throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);

        mockMvc.perform(put("/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("VALIDATION_ERROR"));

        verifyNoInteractions(accountService);
    }

    @Test
    void changePasswordWithoutATokenIs401() throws Exception {
        mockMvc.perform(put("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody(PASSWORD, "newSecret1")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(accountService);
    }

    @Test
    void aDeactivatedUserCannotChangeThePassword() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, false);

        mockMvc.perform(put("/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody(PASSWORD, "newSecret1")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accountService);
    }

    @Test
    void aBlockedUsernameGets429EvenWithTheRightPassword() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);
        when(loginAttemptService.remainingBlock("John.Smith")).thenReturn(Optional.of(Duration.ofSeconds(90)));

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("John.Smith", PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "90"))
                .andExpect(jsonPath("$.type").value("TOO_MANY_ATTEMPTS"));

        verify(authenticationService, never()).passwordAccepted("John.Smith");
    }

    @Test
    void aBlockedUserGets429FromThePasswordChange() throws Exception {
        givenAccountWithPassword("John.Smith", Role.TRAINEE, true);
        doThrow(new LoginBlockedException(Duration.ofMinutes(5)))
                .when(accountService).changePassword(any(), any(), any());

        mockMvc.perform(put("/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody(PASSWORD, "newSecret1")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "300"))
                .andExpect(jsonPath("$.type").value("TOO_MANY_ATTEMPTS"));
    }
}
