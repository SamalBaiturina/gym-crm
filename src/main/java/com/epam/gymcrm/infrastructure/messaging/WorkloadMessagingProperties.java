package com.epam.gymcrm.infrastructure.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The workload topic, from {@code gymcrm.workload.messaging.*}. The address of Kafka itself is configured by
 * Spring Boot under {@code spring.kafka.bootstrap-servers}, separately for every profile.
 * The application does not start with a missing or impossible value.
 *
 * @param topic      the topic the Trainer Workload service reads
 * @param partitions how many partitions the topic has; also the most consumers of one group that can read it
 *                   at the same time. Set it once: adding partitions later moves keys to other partitions
 * @param replicas   how many brokers keep a copy of every partition: 1 on a single local broker, 3 in production
 */
@ConfigurationProperties("gymcrm.workload.messaging")
public record WorkloadMessagingProperties(String topic, int partitions, int replicas) {

    public WorkloadMessagingProperties {
        if (topic == null || topic.isBlank()) {
            throw new IllegalStateException("gymcrm.workload.messaging.topic must be set");
        }
        if (partitions < 1) {
            throw new IllegalStateException("gymcrm.workload.messaging.partitions must be at least 1");
        }
        if (replicas < 1) {
            throw new IllegalStateException("gymcrm.workload.messaging.replicas must be at least 1");
        }
    }
}
