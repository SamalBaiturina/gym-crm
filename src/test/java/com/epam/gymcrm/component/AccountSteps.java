package com.epam.gymcrm.component;

import com.epam.gymcrm.infrastructure.security.JwtProperties;
import com.epam.gymcrm.support.GymCrmApi;
import com.epam.gymcrm.support.GymCrmDatabase;
import com.epam.gymcrm.support.RegisteredUser;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Steps about accounts: registering the users a scenario needs, choosing who the caller is and which token he sends,
 * logging in, changing the password and logging out.
 */
public class AccountSteps {

    private static final String WRONG_PASSWORD = "wrong-password";

    private final GymCrmApi api;
    private final GymCrmDatabase database;
    private final JwtProperties jwtProperties;
    private final GymCrmScenarioState state;

    public AccountSteps(GymCrmApi api, GymCrmDatabase database, JwtProperties jwtProperties,
                        GymCrmScenarioState state) {
        this.api = api;
        this.database = database;
        this.jwtProperties = jwtProperties;
        this.state = state;
    }

    @Given("the trainee {string} {string} is registered")
    public void traineeIsRegistered(String firstName, String lastName) {
        state.addUser(api.registerTrainee(firstName, lastName));
    }

    @Given("the trainer {string} {string} with the specialization {string} is registered")
    public void trainerIsRegistered(String firstName, String lastName, String specialization) {
        state.addUser(api.registerTrainer(firstName, lastName, database.trainingTypeId(specialization)));
    }

    /** The caller logs in with his password and sends the token he gets in every following request. */
    @Given("the caller is {string}")
    public void callerIs(String username) {
        RegisteredUser user = state.user(username);
        state.setAuthorization(api.login(user.username(), user.password()));
    }

    @Given("the caller is a guest")
    public void callerIsGuest() {
        state.setAuthorization(null);
    }

    /**
     * The caller sends a token of the user that must be rejected.
     *
     * @param problem "expired", "signed with another key", "revoked by a logout" or "not a JWT"
     */
    @Given("the caller has a token of {string} that is {string}")
    public void callerHasBrokenToken(String username, String problem) {
        RegisteredUser user = state.user(username);
        String token = switch (problem) {
            case "expired" -> "Bearer " + UserTokens.expired(jwtProperties.secret(), username, user.role());
            case "signed with another key" -> "Bearer " + UserTokens.signedWithAnotherKey(username, user.role());
            case "revoked by a logout" -> revokedToken(user);
            case "not a JWT" -> "Bearer not-a-token";
            default -> throw new IllegalArgumentException("Unknown token problem: " + problem);
        };
        state.setAuthorization(token);
    }

    /** The token from the last response, for example the one a registration returns. */
    @When("the caller uses the token from the response")
    public void callerUsesTokenFromResponse() {
        state.setAuthorization("Bearer " + GymCrmApi.field(state.getLastResponse(), "$.token"));
    }

    @Given("{string} has deactivated the account")
    public void hasDeactivatedTheAccount(String username) {
        RegisteredUser user = state.user(username);
        String token = api.login(user.username(), user.password());
        MvcResult result = api.send(HttpMethod.PATCH, user.profilePath() + "/active", "{\"isActive\":false}", token);
        GymCrmApi.requireStatus(result, 200, "deactivation of " + username);
    }

    @When("{string} logs in with the right password")
    public void logsInWithRightPassword(String username) {
        logsInWithPassword(username, state.user(username).password());
    }

    @When("{string} logs in with the password {string}")
    public void logsInWithPassword(String username, String password) {
        state.setLastResponse(api.send(HttpMethod.POST, "/login", GymCrmApi.loginBody(username, password), null));
    }

    @When("{string} fails to log in {int} times")
    public void failsToLogIn(String username, int times) {
        for (int attempt = 0; attempt < times; attempt++) {
            MvcResult result = api.send(HttpMethod.POST, "/login", GymCrmApi.loginBody(username, WRONG_PASSWORD), null);
            GymCrmApi.requireStatus(result, 401, "failed login of " + username);
        }
    }

    /** The caller gives his current password as the old one. */
    @When("the caller {string} changes the password to {string}")
    public void changesPassword(String username, String newPassword) {
        RegisteredUser user = state.user(username);
        changesPasswordWithOldPassword(user.password(), newPassword);
        if (state.getLastResponse().getResponse().getStatus() == 200) {
            state.addUser(user.withPassword(newPassword));
        }
    }

    @When("the caller changes the password with the old password {string} to {string}")
    public void changesPasswordWithOldPassword(String oldPassword, String newPassword) {
        String body = "{\"oldPassword\":\"" + oldPassword + "\",\"newPassword\":\"" + newPassword + "\"}";
        state.setLastResponse(api.send(HttpMethod.PUT, "/login", body, state.getAuthorization()));
    }

    @When("the caller logs out")
    public void callerLogsOut() {
        state.setLastResponse(api.send(HttpMethod.POST, "/logout", null, state.getAuthorization()));
    }

    @Then("{string} can log in with the password {string}")
    public void canLogInWithPassword(String username, String password) {
        MvcResult result = api.send(HttpMethod.POST, "/login", GymCrmApi.loginBody(username, password), null);
        GymCrmApi.requireStatus(result, 200, "login of " + username);
    }

    @Then("{string} cannot log in with the password {string}")
    public void cannotLogInWithPassword(String username, String password) {
        MvcResult result = api.send(HttpMethod.POST, "/login", GymCrmApi.loginBody(username, password), null);
        GymCrmApi.requireStatus(result, 401, "login of " + username);
    }

    private String revokedToken(RegisteredUser user) {
        String token = api.login(user.username(), user.password());
        GymCrmApi.requireStatus(api.send(HttpMethod.POST, "/logout", null, token), 204, "logout of " + user.username());
        return token;
    }
}
