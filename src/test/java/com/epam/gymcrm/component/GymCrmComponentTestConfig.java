package com.epam.gymcrm.component;

import com.epam.gymcrm.support.GymCrmApi;
import com.epam.gymcrm.support.GymCrmDatabase;
import io.cucumber.spring.ScenarioScope;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Beans that only the component scenarios need. A {@code @TestConfiguration} is not picked up by the component scan,
 * so the other Spring tests do not get these beans.
 */
@TestConfiguration(proxyBeanMethods = false)
public class GymCrmComponentTestConfig {

    @Bean
    GymCrmApi gymCrmApi(MockMvc mockMvc) {
        return new GymCrmApi(mockMvc);
    }

    @Bean
    GymCrmDatabase gymCrmDatabase(JdbcTemplate jdbcTemplate) {
        return new GymCrmDatabase(jdbcTemplate);
    }

    /** What the steps of one scenario share; Cucumber creates a new one for every scenario. */
    @Bean
    @ScenarioScope
    GymCrmScenarioState gymCrmScenarioState() {
        return new GymCrmScenarioState();
    }
}
