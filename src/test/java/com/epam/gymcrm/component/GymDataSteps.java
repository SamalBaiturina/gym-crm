package com.epam.gymcrm.component;

import com.epam.gymcrm.support.GymCrmApi;
import com.epam.gymcrm.support.RegisteredUser;
import io.cucumber.java.en.Given;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Steps that prepare the gym data of a scenario through the API: the trainers of a trainee and the trainings.
 * They use their own token, so the caller of the scenario does not change.
 */
public class GymDataSteps {

    private final GymCrmApi api;
    private final GymCrmScenarioState state;

    public GymDataSteps(GymCrmApi api, GymCrmScenarioState state) {
        this.api = api;
        this.state = state;
    }

    /** @param trainers the usernames of the trainers, separated by commas */
    @Given("the trainee {string} has the trainers {string}")
    public void traineeHasTrainers(String trainee, String trainers) {
        String list = Arrays.stream(trainers.split(","))
                .map(String::strip)
                .map(username -> "{\"username\":\"" + username + "\"}")
                .collect(Collectors.joining(","));
        MvcResult result = api.send(HttpMethod.PUT, "/trainees/" + trainee + "/trainers",
                "{\"trainers\":[" + list + "]}", tokenOf(trainee));
        GymCrmApi.requireStatus(result, 200, "assigning trainers to " + trainee);
    }

    @Given("the trainee {string} has a training with {string} on {string} of {int} minutes")
    public void traineeHasTraining(String trainee, String trainer, String date, int minutes) {
        MvcResult result = api.send(HttpMethod.POST, "/trainings",
                GymCrmApi.trainingBody(trainee, trainer, "Training on " + date, date, minutes), tokenOf(trainee));
        GymCrmApi.requireStatus(result, 200, "adding a training of " + trainee);
    }

    private String tokenOf(String username) {
        RegisteredUser user = state.user(username);
        return api.login(user.username(), user.password());
    }
}
