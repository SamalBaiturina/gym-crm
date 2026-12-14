package com.epam.gymcrm.integration;

import com.epam.gymcrm.support.GymCrmApi;
import com.epam.gymcrm.support.GymCrmDatabase;
import com.epam.gymcrm.support.RegisteredUser;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashMap;
import java.util.Map;

/**
 * The Gym CRM side of the integration scenarios: users and trainings are created through its REST API, exactly as a
 * client would do it. Cucumber creates this class anew for every scenario, so its fields hold only the scenario's data.
 */
public class GymCrmSteps {

    private final GymCrmApi api;
    private final GymCrmDatabase database;
    private final Map<String, RegisteredUser> users = new HashMap<>();
    private MvcResult lastResponse;

    public GymCrmSteps(GymCrmApi api, GymCrmDatabase database) {
        this.api = api;
        this.database = database;
    }

    @Given("the trainer {string} {string} with the specialization {string} is registered in Gym CRM")
    public void trainerIsRegistered(String firstName, String lastName, String specialization) {
        remember(api.registerTrainer(firstName, lastName, database.trainingTypeId(specialization)));
    }

    @Given("the trainee {string} {string} is registered in Gym CRM")
    public void traineeIsRegistered(String firstName, String lastName) {
        remember(api.registerTrainee(firstName, lastName));
    }

    @Given("{string} has added a training with {string} on {string} of {int} minutes")
    public void hasAddedTraining(String caller, String trainer, String date, int minutes) {
        addsTraining(caller, trainer, date, minutes);
        GymCrmApi.requireStatus(lastResponse, 200, "adding a training");
    }

    /** The caller is the trainee of the training. */
    @When("{string} adds a training with {string} on {string} of {int} minutes")
    public void addsTraining(String trainee, String trainer, String date, int minutes) {
        addsTrainingFor(trainee, trainee, trainer, date, minutes);
    }

    @When("{string} adds a training of {string} with {string} on {string} of {int} minutes")
    public void addsTrainingFor(String caller, String trainee, String trainer, String date, int minutes) {
        String body = GymCrmApi.trainingBody(trainee, trainer, "Training on " + date, date, minutes);
        lastResponse = api.send(HttpMethod.POST, "/trainings", body, tokenOf(caller));
    }

    @When("{string} deletes the own profile")
    public void deletesProfile(String trainee) {
        lastResponse = api.send(HttpMethod.DELETE, "/trainees/" + trainee, null, tokenOf(trainee));
    }

    @Then("Gym CRM answers {int}")
    public void gymCrmAnswers(int status) {
        GymCrmApi.requireStatus(lastResponse, status, "Gym CRM");
    }

    private void remember(RegisteredUser user) {
        users.put(user.username(), user);
    }

    private String tokenOf(String username) {
        RegisteredUser user = users.get(username);
        if (user == null) {
            throw new IllegalStateException("The scenario has not registered " + username);
        }
        return api.login(user.username(), user.password());
    }
}
