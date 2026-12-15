package com.epam.gymcrm.component;

import com.epam.gymcrm.application.service.LoginAttemptService;
import com.epam.gymcrm.infrastructure.messaging.WorkloadMessagingProperties;
import com.epam.gymcrm.support.GymCrmDatabase;
import com.epam.gymcrm.support.RegisteredUser;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import org.springframework.kafka.test.EmbeddedKafkaBroker;

/**
 * Runs around every scenario, so the scenarios are independent of each other and of their order: each one starts
 * with no users in the database and a reader of the workload topic that sees only its own records, and ends with
 * no blocked usernames.
 */
public class GymCrmComponentHooks {

    private final GymCrmDatabase database;
    private final EmbeddedKafkaBroker broker;
    private final WorkloadMessagingProperties messaging;
    private final LoginAttemptService loginAttempts;
    private final GymCrmScenarioState state;

    public GymCrmComponentHooks(GymCrmDatabase database, EmbeddedKafkaBroker broker,
                                WorkloadMessagingProperties messaging, LoginAttemptService loginAttempts,
                                GymCrmScenarioState state) {
        this.database = database;
        this.broker = broker;
        this.messaging = messaging;
        this.loginAttempts = loginAttempts;
        this.state = state;
    }

    @Before
    public void startWithEmptyDatabase() {
        database.deleteAllUsers();
        state.setRecordReader(new WorkloadRecordReader(broker.getBrokersAsString(), messaging.topic()));
    }

    /** The failed logins are counted in memory per username; a success clears the count and any block. */
    @After
    public void cleanUp() {
        state.users().stream().map(RegisteredUser::username).forEach(loginAttempts::recordSuccess);
        if (state.getRecordReader() != null) {
            state.getRecordReader().close();
        }
    }
}
