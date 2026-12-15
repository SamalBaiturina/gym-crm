package com.epam.gymcrm.component;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Reads the workload topic the way the Trainer Workload service does: key and value as plain text. It starts at the
 * end of the topic as it was when the reader was opened, so a scenario sees only the records it caused itself.
 * Used by one test thread only.
 */
public class WorkloadRecordReader implements AutoCloseable {

    private static final Duration POLL = Duration.ofMillis(200);

    private final String topic;
    private final Consumer<String, String> consumer;
    private final List<ConsumerRecord<String, String>> received = new ArrayList<>();

    public WorkloadRecordReader(String brokers, String topic) {
        this.topic = topic;
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, brokers,
                ConsumerConfig.GROUP_ID_CONFIG, "component-test-" + UUID.randomUUID(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumer = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        List<TopicPartition> partitions = consumer.partitionsFor(topic).stream()
                .map(info -> new TopicPartition(topic, info.partition()))
                .toList();
        consumer.assign(partitions);
        consumer.seekToEnd(partitions);
        // seekToEnd is lazy: asking for the position fixes the start now, before the scenario sends anything
        partitions.forEach(consumer::position);
    }

    /**
     * The first record with the given key that matches the condition, waiting for it up to the timeout.
     *
     * @throws AssertionError if no such record arrives in time
     */
    public ConsumerRecord<String, String> awaitRecord(String key, Predicate<ConsumerRecord<String, String>> condition,
                                                      Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (true) {
            Optional<ConsumerRecord<String, String>> found = find(key, condition);
            if (found.isPresent()) {
                return found.get();
            }
            if (System.nanoTime() > deadline) {
                throw new AssertionError("No matching record with key " + key + " in " + topic + " within " + timeout
                        + "; records with this key: " + received.stream().filter(r -> key.equals(r.key()))
                        .map(ConsumerRecord::value).toList());
            }
            poll();
        }
    }

    /**
     * Whether a record with the key that matches the condition has arrived, after polling for the given time:
     * the way to check that something was not sent.
     */
    public boolean anyRecordWithin(String key, Predicate<ConsumerRecord<String, String>> condition, Duration time) {
        long deadline = System.nanoTime() + time.toNanos();
        while (System.nanoTime() < deadline) {
            poll();
        }
        return find(key, condition).isPresent();
    }

    @Override
    public void close() {
        consumer.close();
    }

    private Optional<ConsumerRecord<String, String>> find(String key,
                                                          Predicate<ConsumerRecord<String, String>> condition) {
        return received.stream()
                .filter(consumerRecord -> key.equals(consumerRecord.key()))
                .filter(condition)
                .findFirst();
    }

    private void poll() {
        consumer.poll(POLL).forEach(received::add);
    }
}
