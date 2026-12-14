package com.epam.gymcrm.integration;

import com.epam.gymcrm.support.GymCrmApi;
import com.epam.gymcrm.support.GymCrmDatabase;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The Spring context of the integration scenarios: the whole Gym CRM application, on in-memory H2
 * ({@code cucumber-h2.properties}), sending its records to the Kafka container. The containers are started before
 * the context, because the context needs the address of Kafka.
 */
@CucumberContextConfiguration
@SpringBootTest
@TestPropertySource(locations = "classpath:cucumber-h2.properties")
@AutoConfigureMockMvc
@Import(IntegrationCucumberConfiguration.Beans.class)
public class IntegrationCucumberConfiguration {

    @DynamicPropertySource
    static void kafka(DynamicPropertyRegistry registry) {
        IntegrationEnvironment.start();
        registry.add("spring.kafka.bootstrap-servers", IntegrationEnvironment::kafkaBootstrapServers);
    }

    /** The helpers of the scenarios; a {@code @TestConfiguration} is not picked up by the component scan. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Beans {

        @Bean
        GymCrmApi gymCrmApi(MockMvc mockMvc) {
            return new GymCrmApi(mockMvc);
        }

        @Bean
        GymCrmDatabase gymCrmDatabase(JdbcTemplate jdbcTemplate) {
            return new GymCrmDatabase(jdbcTemplate);
        }

        @Bean
        WorkloadServiceClient workloadServiceClient() {
            return new WorkloadServiceClient(IntegrationEnvironment.workloadUrl(), IntegrationEnvironment.SERVICE_SECRET);
        }
    }
}
