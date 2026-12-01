package com.epam.gymcrm.infrastructure.web;

import com.epam.gymcrm.domain.model.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CORS: which web pages may call the API from a browser. The allowed origin in the tests is the default one,
 * http://localhost:3000.
 */
class CorsTest extends ControllerTestBase {

    private static final String FRONT_END = "http://localhost:3000";

    @Test
    void aPreflightFromTheAllowedOriginIsAnsweredWithoutAToken() throws Exception {
        mockMvc.perform(options("/trainees/John.Smith")
                        .header(HttpHeaders.ORIGIN, FRONT_END)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONT_END))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PUT")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        containsStringIgnoringCase("authorization")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600"));
    }

    @Test
    void aPreflightFromAnotherOriginIsRejected() throws Exception {
        mockMvc.perform(options("/trainees/John.Smith")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void aRequestFromTheAllowedOriginGetsTheCorsHeaders() throws Exception {
        givenAccount("John.Smith", Role.TRAINEE, true);

        mockMvc.perform(get("/training-types")
                        .header(HttpHeaders.ORIGIN, FRONT_END)
                        .header(HttpHeaders.AUTHORIZATION, bearer("John.Smith")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONT_END))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        containsString("X-Transaction-Id")));
    }

    @Test
    void anErrorResponseCarriesTheCorsHeadersToo() throws Exception {
        mockMvc.perform(get("/training-types").header(HttpHeaders.ORIGIN, FRONT_END))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONT_END));
    }

    @Test
    void aRequestFromAnotherOriginGetsNoCorsHeaders() throws Exception {
        mockMvc.perform(get("/training-types").header(HttpHeaders.ORIGIN, "http://evil.example"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
