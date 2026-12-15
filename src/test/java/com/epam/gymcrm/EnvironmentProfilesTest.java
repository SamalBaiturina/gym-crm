package com.epam.gymcrm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import com.epam.gymcrm.infrastructure.messaging.WorkloadMessagingProperties;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that every Spring profile points to its own database and its own Kafka. Only the configuration
 * files are loaded, so no database and no Kafka are needed.
 */
class EnvironmentProfilesTest {

    @Configuration
    @EnableConfigurationProperties(DataSourceProperties.class)
    static class DataSourcePropertiesOnly {
    }

    /** The environment variables are fixed here, so the result does not depend on the machine. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(DataSourcePropertiesOnly.class)
            .withPropertyValues("DB_HOST=localhost", "DB_USER=postgres", "DB_PASSWORD=secret");

    @Configuration
    @EnableConfigurationProperties({KafkaProperties.class, WorkloadMessagingProperties.class})
    static class KafkaPropertiesOnly {
    }

    private final ApplicationContextRunner kafkaRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(KafkaPropertiesOnly.class)
            .withPropertyValues("KAFKA_BOOTSTRAP_SERVERS=kafka-1.example:9092,kafka-2.example:9092");

    @ParameterizedTest
    @CsvSource({
            "local, jdbc:postgresql://localhost:5432/gymcrm",
            "dev, jdbc:postgresql://localhost:5432/gymcrm_dev",
            "stg, jdbc:postgresql://localhost:5432/gymcrm_stg",
            "prod, jdbc:postgresql://localhost:5432/gymcrm_prod"
    })
    void eachProfileUsesItsOwnDatabase(String profile, String expectedUrl) {
        runner.withPropertyValues("spring.profiles.active=" + profile)
                .run(context -> assertThat(context.getBean(DataSourceProperties.class).getUrl())
                        .isEqualTo(expectedUrl));
    }

    @Test
    void localIsTheDefaultProfile() {
        runner.run(context -> assertThat(context.getBean(DataSourceProperties.class).getUrl())
                .isEqualTo("jdbc:postgresql://localhost:5432/gymcrm"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "local; localhost:9094; 1",
            "dev; kafka-1.example:9092,kafka-2.example:9092; 1",
            "stg; kafka-1.example:9092,kafka-2.example:9092; 3",
            "prod; kafka-1.example:9092,kafka-2.example:9092; 3"
    })
    void eachProfileUsesItsOwnKafka(String profile, String expectedServers, int expectedReplicas) {
        kafkaRunner.withPropertyValues("spring.profiles.active=" + profile)
                .run(context -> {
                    assertThat(context.getBean(KafkaProperties.class).getBootstrapServers())
                            .isEqualTo(List.of(expectedServers.split(",")));
                    WorkloadMessagingProperties messaging = context.getBean(WorkloadMessagingProperties.class);
                    assertThat(messaging.topic()).isEqualTo("trainer-workload");
                    assertThat(messaging.partitions()).isEqualTo(3);
                    assertThat(messaging.replicas()).isEqualTo(expectedReplicas);
                });
    }
}
