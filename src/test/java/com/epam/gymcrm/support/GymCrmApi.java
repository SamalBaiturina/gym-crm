package com.epam.gymcrm.support;

import com.epam.gymcrm.domain.model.Role;
import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.UnsupportedEncodingException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * The REST API of Gym CRM as the Cucumber scenarios use it: any call with an optional JSON body and token, plus the
 * calls that many scenarios need to prepare their data (registration, login, training). The calls go through
 * {@link MockMvc}, so they pass the real filters, the Spring Security chain, the controllers and the error handler,
 * without opening a network port. Shared by the component and the integration scenarios.
 */
public class GymCrmApi {

    private final MockMvc mockMvc;

    public GymCrmApi(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    /**
     * Sends one request.
     *
     * @param authorization the value of the Authorization header, {@code null} for none
     * @param body          the JSON body, {@code null} for none
     */
    public MvcResult send(HttpMethod method, String path, String body, String authorization) {
        MockHttpServletRequestBuilder builder = request(method, path);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (authorization != null) {
            builder.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        try {
            return mockMvc.perform(builder).andReturn();
        } catch (Exception e) {
            throw new IllegalStateException("Request " + method + " " + path + " failed", e);
        }
    }

    /** Registers a trainee with only the required fields. */
    public RegisteredUser registerTrainee(String firstName, String lastName) {
        String body = "{\"firstName\":\"" + firstName + "\",\"lastName\":\"" + lastName + "\"}";
        return registered(send(HttpMethod.POST, "/trainees", body, null), Role.TRAINEE);
    }

    /** Registers a trainer with the training type of the given id as specialization. */
    public RegisteredUser registerTrainer(String firstName, String lastName, long specializationId) {
        String body = "{\"firstName\":\"" + firstName + "\",\"lastName\":\"" + lastName
                + "\",\"specializationId\":" + specializationId + "}";
        return registered(send(HttpMethod.POST, "/trainers", body, null), Role.TRAINER);
    }

    /** Logs the user in and returns the value for the Authorization header. */
    public String login(String username, String password) {
        MvcResult result = send(HttpMethod.POST, "/login", loginBody(username, password), null);
        requireStatus(result, 200, "login of " + username);
        return "Bearer " + field(result, "$.token");
    }

    /** The body of a login request. */
    public static String loginBody(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    /** The body of an add-training request. */
    public static String trainingBody(String trainee, String trainer, String name, String date, int minutes) {
        return "{\"traineeUsername\":\"" + trainee + "\",\"trainerUsername\":\"" + trainer
                + "\",\"trainingName\":\"" + name + "\",\"trainingDate\":\"" + date
                + "\",\"trainingDuration\":" + minutes + "}";
    }

    /** A field of the JSON body of a response, by JSON path. */
    public static String field(MvcResult result, String jsonPath) {
        try {
            return String.valueOf((Object) JsonPath.read(result.getResponse().getContentAsString(), jsonPath));
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("Could not read the response body", e);
        }
    }

    /** Fails the step with the response body when the status is not the expected one. */
    public static void requireStatus(MvcResult result, int status, String what) {
        int actual = result.getResponse().getStatus();
        if (actual != status) {
            String body;
            try {
                body = result.getResponse().getContentAsString();
            } catch (UnsupportedEncodingException e) {
                body = "<unreadable>";
            }
            throw new AssertionError(what + " answered " + actual + " instead of " + status + ": " + body);
        }
    }

    private static RegisteredUser registered(MvcResult result, Role role) {
        requireStatus(result, 200, "registration of a " + role.name().toLowerCase());
        return new RegisteredUser(field(result, "$.username"), field(result, "$.password"), role);
    }
}
