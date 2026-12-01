package com.epam.gymcrm.infrastructure.web;

import com.epam.gymcrm.domain.model.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Logout with JWT: the token of the request stops working, other tokens of the user keep working. */
class LogoutTest extends ControllerTestBase {

    @BeforeEach
    void johnHasAnAccount() {
        givenAccount("John.Smith", Role.TRAINEE, true);
    }

    @Test
    void logoutIs204AndTheTokenStopsWorking() throws Exception {
        String token = bearer("John.Smith");

        mockMvc.perform(post("/logout").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("UNAUTHORIZED"));
    }

    @Test
    void anotherTokenOfTheSameUserKeepsWorking() throws Exception {
        String loggedOut = bearer("John.Smith");
        String otherDevice = bearer("John.Smith");

        mockMvc.perform(post("/logout").header(HttpHeaders.AUTHORIZATION, loggedOut))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, otherDevice))
                .andExpect(status().isOk());
    }

    @Test
    void logoutWithoutATokenIs401() throws Exception {
        mockMvc.perform(post("/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("UNAUTHORIZED"));
    }

    @Test
    void aLoggedOutTokenCannotLogOutAgain() throws Exception {
        String token = bearer("John.Smith");
        mockMvc.perform(post("/logout").header(HttpHeaders.AUTHORIZATION, token));

        mockMvc.perform(post("/logout").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aDeactivatedUserCanLogOut() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, false);

        mockMvc.perform(post("/logout").header(HttpHeaders.AUTHORIZATION, bearer("John.Smith")))
                .andExpect(status().isNoContent());
    }

    @Test
    void onlyPostLogsOut() throws Exception {
        String token = bearer("John.Smith");

        mockMvc.perform(get("/logout").header(HttpHeaders.AUTHORIZATION, token));

        mockMvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
    }
}
