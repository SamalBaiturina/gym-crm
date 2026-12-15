package com.epam.gymcrm.component;

import com.epam.gymcrm.support.GymCrmApi;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Any call of the REST API by the caller of the scenario, and the checks of the response. The request is written in
 * the scenario itself (method, path and JSON body), so the reader sees exactly what goes over the wire.
 */
public class HttpSteps {

    private final GymCrmApi api;
    private final GymCrmScenarioState state;

    public HttpSteps(GymCrmApi api, GymCrmScenarioState state) {
        this.api = api;
        this.state = state;
    }

    @When("the caller sends {word} {string}")
    public void callerSends(String method, String path) {
        state.setLastResponse(api.send(HttpMethod.valueOf(method), path, null, state.getAuthorization()));
    }

    @When("the caller sends {word} {string} with the body:")
    public void callerSendsWithBody(String method, String path, String body) {
        state.setLastResponse(api.send(HttpMethod.valueOf(method), path, body, state.getAuthorization()));
    }

    @Then("the response status is {int}")
    public void responseStatusIs(int status) {
        GymCrmApi.requireStatus(state.getLastResponse(), status, "the last request");
    }

    @Then("the error type is {string}")
    public void errorTypeIs(String type) {
        responseFieldIs("type", type);
    }

    /** Some detail of the error names the field, for example "trainingDuration: must be greater than 0". */
    @Then("the error details mention {string}")
    public void errorDetailsMention(String text) {
        assertThat(GymCrmApi.field(state.getLastResponse(), "$.details")).contains(text);
    }

    /**
     * A field of the JSON body by its JSON path without the leading "$": "lastName", "trainers[0].username",
     * "[0].trainingName" for an array body, "length()" for the size of an array body.
     */
    @Then("the response field {string} is {string}")
    public void responseFieldIs(String field, String expected) {
        assertThat(GymCrmApi.field(state.getLastResponse(), jsonPath(field))).isEqualTo(expected);
    }

    @Then("the response has the field {string}")
    public void responseHasField(String field) {
        assertThat(GymCrmApi.field(state.getLastResponse(), jsonPath(field))).isNotBlank().isNotEqualTo("null");
    }

    @Then("the response header {string} is present")
    public void responseHeaderIsPresent(String header) {
        assertThat(state.getLastResponse().getResponse().getHeader(header)).isNotBlank();
    }

    private static String jsonPath(String field) {
        return field.startsWith("[") ? "$" + field : "$." + field;
    }
}
