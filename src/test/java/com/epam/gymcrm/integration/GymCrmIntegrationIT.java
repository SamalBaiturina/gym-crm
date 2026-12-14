package com.epam.gymcrm.integration;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PUBLISH_QUIET_PROPERTY_NAME;

/**
 * Runs the integration scenarios: Gym CRM together with the real Trainer Workload service, Kafka and MongoDB in
 * Docker ({@link IntegrationEnvironment}). Every {@code .feature} file in
 * {@code src/test/resources/features/integration}, with the steps of this package.
 * <p>
 * The name ends with {@code IT}, so {@code mvn test} and a plain {@code mvn verify} skip it: it needs Docker and
 * builds the workload image. The Maven profile {@code integration} runs it with the Failsafe plugin:
 * <pre>
 * mvn verify -Pintegration                                                         # all tests, then these scenarios
 * mvn -Pintegration test-compile failsafe:integration-test failsafe:verify         # only these scenarios
 * mvn -Pintegration test-compile failsafe:integration-test failsafe:verify -Dcucumber.filter.tags="@negative"
 * </pre>
 * The HTML report is written to {@code target/cucumber/gym-crm-integration.html}.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features/integration")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.epam.gymcrm.integration")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME,
        value = "pretty, html:target/cucumber/gym-crm-integration.html")
@ConfigurationParameter(key = PLUGIN_PUBLISH_QUIET_PROPERTY_NAME, value = "true")
public class GymCrmIntegrationIT {
}
