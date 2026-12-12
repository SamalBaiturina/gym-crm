package com.epam.gymcrm.infrastructure.messaging;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gym CRM's side of the message contract, with a real Kafka broker started inside the test JVM
 * ({@code @EmbeddedKafka}). Only the messaging part of the application is started: Spring Boot's Kafka
 * auto-configuration, {@link KafkaConfig} and the reporter. The test reads the record back as plain text,
 * the way the Trainer Workload service gets it.
 */
@SpringBootTest(classes = {KafkaConfig.class, KafkaWorkloadReporter.class},
        properties = {"spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}", "eureka.client.enabled=false"})
@ImportAutoConfiguration(KafkaAutoConfiguration.class)
@EmbeddedKafka(partitions = 1)
class KafkaWorkloadReporterIntegrationTest {

    private static final String TOPIC = "trainer-workload";

    @Autowired
    private KafkaWorkloadReporter reporter;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private KafkaAdmin kafkaAdmin;

    @AfterEach
    void cleanUp() {
        MDC.clear();
    }

    /** Reads the record with the given key from the topic, from the beginning, as plain text. */
    private ConsumerRecord<String, String> readRecord(String key) {
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(props,
                new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            consumer.subscribe(List.of(TOPIC));
            for (int attempt = 0; attempt < 10; attempt++) {
                for (ConsumerRecord<String, String> consumerRecord : consumer.poll(Duration.ofSeconds(1))) {
                    if (key.equals(consumerRecord.key())) {
                        return consumerRecord;
                    }
                }
            }
        }
        throw new AssertionError("No record with key " + key + " in " + TOPIC);
    }

    private static WorkloadChange change(String username) {
        return new WorkloadChange(username, "Anna", "Brown", true, LocalDate.of(2026, 12, 10), 60,
                WorkloadChange.Action.ADD);
    }

    @Test
    void theTopicIsCreatedWithTheConfiguredPartitions() throws Exception {
        try (AdminClient admin = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
            TopicDescription description = admin.describeTopics(List.of(TOPIC)).allTopicNames().get().get(TOPIC);

            assertThat(description.partitions()).hasSize(3);
        }
    }

    @Test
    void recordIsJsonWithTheContractFieldsAndTheTrainerAsKey() {
        reporter.report(change("Anna.Json"));

        ConsumerRecord<String, String> received = readRecord("Anna.Json");
        assertThat(received.value()).contains(
                "\"trainerUsername\":\"Anna.Json\"", "\"trainerFirstName\":\"Anna\"", "\"trainerLastName\":\"Brown\"",
                "\"isActive\":true", "\"trainingDate\":\"2026-12-10\"", "\"trainingDuration\":60",
                "\"actionType\":\"ADD\"");
        assertThat(received.headers().lastHeader("__TypeId__")).isNull();
    }

    @Test
    void recordCarriesTheTransactionIdHeader() {
        MDC.put("transactionId", "tx-42");

        reporter.report(change("Anna.Header"));

        ConsumerRecord<String, String> received = readRecord("Anna.Header");
        assertThat(new String(received.headers().lastHeader(KafkaWorkloadReporter.TRANSACTION_ID_HEADER).value(),
                StandardCharsets.UTF_8)).isEqualTo("tx-42");
    }
}
