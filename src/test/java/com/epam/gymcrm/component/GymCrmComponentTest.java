package com.epam.gymcrm.component;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PUBLISH_QUIET_PROPERTY_NAME;

/**
 * Runs the component scenarios of Gym CRM: every {@code .feature} file in
 * {@code src/test/resources/features/component}, with the steps of this package. It is a JUnit 5 suite, so
 * {@code mvn test} runs it with the other tests and JaCoCo counts its coverage.
 * <p>
 * A part of the scenarios is chosen by tag on the command line, for example one endpoint:
 * <pre>
 * mvn test -Dtest=GymCrmComponentTest                                        # all scenarios
 * mvn test -Dtest=GymCrmComponentTest -Dcucumber.filter.tags="@trainings"    # one endpoint
 * mvn test -Dtest=GymCrmComponentTest -Dcucumber.filter.tags="@security"     # login and access rules only
 * </pre>
 * The HTML report is written to {@code target/cucumber/gym-crm-component.html}.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features/component")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.epam.gymcrm.component")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME,
        value = "pretty, html:target/cucumber/gym-crm-component.html")
@ConfigurationParameter(key = PLUGIN_PUBLISH_QUIET_PROPERTY_NAME, value = "true")
public class GymCrmComponentTest {
}
