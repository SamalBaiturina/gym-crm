package com.epam.gymcrm.infrastructure.web;

import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import com.epam.gymcrm.infrastructure.security.JwtProperties;
import com.epam.gymcrm.infrastructure.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.time.Duration;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The access rules of SecurityConfig, checked with real requests and real tokens. */
class SecurityRulesTest extends ControllerTestBase {

    private static final String ACTIVATION_BODY = "{\"isActive\":true}";

    @Test
    void aRequestWithoutATokenIs401() throws Exception {
        mockMvc.perform(get("/trainees/John.Smith"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.type").value("UNAUTHORIZED"));

        verifyNoInteractions(traineeService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer not-a-token", "Bearer", "Basic Sm9obi5TbWl0aDpzZWNyZXQxMjM0NQ=="})
    void aBrokenTokenOrBasicAuthenticationIs401(String authorization) throws Exception {
        mockMvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(trainingTypeService);
    }

    @Test
    void aTokenSignedWithAnotherKeyIs401() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, true);
        JwtService stranger = new JwtService(
                new JwtProperties("a-key-that-the-application-does-not-know", Duration.ofMinutes(30)));

        mockMvc.perform(get("/training-types")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stranger.issue("John.Smith", Role.TRAINEE)))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(trainingTypeService);
    }

    @Test
    void aValidTokenOfADeletedAccountIs401() throws Exception {
        // no givenAccount: the token is correct, but there is no such account any more
        mockMvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, bearer("John.Smith")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(trainingTypeService);
    }

    @Test
    void anotherUsersDataIs403() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, true);

        mockMvc.perform(get("/trainees/Mike.Jones").header(HttpHeaders.AUTHORIZATION, bearer("John.Smith")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("FORBIDDEN"));

        verifyNoInteractions(traineeService);
    }

    @Test
    void aDeactivatedUserIs403OnHisOwnProfile() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, false);

        mockMvc.perform(get("/trainees/John.Smith").header(HttpHeaders.AUTHORIZATION, bearer("John.Smith")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(traineeService);
    }

    @Test
    void aDeactivatedUserIs403OnEndpointsWithoutAUsername() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, false);

        mockMvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, bearer("John.Smith")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(trainingTypeService);
    }

    @Test
    void aDeactivatedUserMayActivateHimself() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, false);

        mockMvc.perform(patch("/trainees/John.Smith/active")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ACTIVATION_BODY))
                .andExpect(status().isOk());

        verify(traineeService).toggleActive(new AuthenticatedUser("John.Smith", Role.TRAINEE, false));
    }

    @Test
    void nobodyMayActivateSomebodyElse() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, true);

        mockMvc.perform(patch("/trainees/Mike.Jones/active")
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ACTIVATION_BODY))
                .andExpect(status().isForbidden());

        verifyNoInteractions(traineeService);
    }
}
