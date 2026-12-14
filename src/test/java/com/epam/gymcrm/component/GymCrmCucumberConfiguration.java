package com.epam.gymcrm.component;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.TestPropertySource;

/**
 * The Spring context of the component scenarios. Cucumber starts it once for the whole run and puts its beans
 * into the step classes.
 * <p>
 * The whole application runs as in production: the filters, the Spring Security chain with real tokens, the
 * controllers, the services, the DAOs with Hibernate and the Kafka producer. Only what lies outside the service is
 * replaced: PostgreSQL by in-memory H2 ({@code cucumber-h2.properties}), Kafka by a broker inside the test JVM
 * ({@code @EmbeddedKafka}); Eureka is off. The JWT secret comes from {@code application-local.yml}
 * (the default profile).
 */
@CucumberContextConfiguration
@SpringBootTest(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@TestPropertySource(locations = "classpath:cucumber-h2.properties")
@EmbeddedKafka(partitions = 1)
@AutoConfigureMockMvc
@Import(GymCrmComponentTestConfig.class)
public class GymCrmCucumberConfiguration {
}
