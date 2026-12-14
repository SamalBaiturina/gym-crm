package com.epam.gymcrm.integration;

import com.epam.gymcrm.support.GymCrmDatabase;
import io.cucumber.java.Before;

/**
 * Runs before every scenario, so the scenarios are independent of each other and of their order: Gym CRM starts
 * with no users and the Trainer Workload service with no workloads.
 */
public class IntegrationHooks {

    private final GymCrmDatabase database;

    public IntegrationHooks(GymCrmDatabase database) {
        this.database = database;
    }

    @Before
    public void startWithEmptyDatabases() {
        database.deleteAllUsers();
        IntegrationEnvironment.deleteAllWorkloads();
    }
}
