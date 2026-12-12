package com.epam.gymcrm.infrastructure.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka settings of Gym CRM. Spring Boot creates the producer and the {@code KafkaTemplate} from
 * {@code spring.kafka.*} (the address, JSON for the value, acks=all); this class only declares the topic.
 * Spring's {@code KafkaAdmin} creates it at start-up if it does not exist yet; an existing topic is left as it is.
 */
@Configuration
@EnableConfigurationProperties(WorkloadMessagingProperties.class)
public class KafkaConfig {

    /** The workload topic with the configured number of partitions and copies. */
    @Bean
    public NewTopic workloadTopic(WorkloadMessagingProperties properties) {
        return TopicBuilder.name(properties.topic())
                .partitions(properties.partitions())
                .replicas(properties.replicas())
                .build();
    }
}
