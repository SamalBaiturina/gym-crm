package com.epam.gymcrm.infrastructure.messaging;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import com.epam.gymcrm.application.port.out.WorkloadReporter;
import com.epam.gymcrm.infrastructure.web.logging.TransactionIdFilter;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;

/**
 * Reports added and deleted trainings to the Trainer Workload service through Kafka.
 * Gym CRM writes a record to the workload topic and goes on: it does not wait for the workload service and
 * does not even need it to be running. Kafka keeps the record, the service reads it when it is ready.
 * <ul>
 *   <li>Inside a transaction the record is sent after the commit, so the workload service never hears about
 *       a training that was rolled back.</li>
 *   <li>The record's key is the trainer's username. Kafka puts all records with the same key into the same
 *       partition, and a partition is read in order: an ADD and a DELETE of one trainer never change places.</li>
 *   <li>The header {@value #TRANSACTION_ID_HEADER} carries the id of the HTTP request, so one operation has
 *       the same id in the logs of both services.</li>
 *   <li>Sending is asynchronous: the result is logged when Kafka answers. If Kafka cannot be reached, the error is
 *       logged and not thrown: the user's request still succeeds, only this workload record is lost.</li>
 * </ul>
 */
@Component
public class KafkaWorkloadReporter implements WorkloadReporter {

    /** Record header with the transaction id of the request. */
    public static final String TRANSACTION_ID_HEADER = "transactionId";

    private static final Logger log = LoggerFactory.getLogger(KafkaWorkloadReporter.class);

    private final KafkaTemplate<String, WorkloadMessage> kafkaTemplate;
    private final String topic;

    public KafkaWorkloadReporter(KafkaTemplate<String, WorkloadMessage> kafkaTemplate,
                                 WorkloadMessagingProperties properties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = properties.topic();
    }

    @Override
    public void report(WorkloadChange change) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(change);
                }
            });
        } else {
            send(change);
        }
    }

    private void send(WorkloadChange change) {
        String transactionId = MDC.get(TransactionIdFilter.MDC_KEY);
        ProducerRecord<String, WorkloadMessage> producerRecord =
                new ProducerRecord<>(topic, change.trainerUsername(), WorkloadMessage.from(change));
        if (transactionId != null) {
            producerRecord.headers().add(TRANSACTION_ID_HEADER, transactionId.getBytes(StandardCharsets.UTF_8));
        }
        log.debug("Sending {} of {} min for trainer username={} to topic {}",
                change.action(), change.trainingDuration(), change.trainerUsername(), topic);
        try {
            kafkaTemplate.send(producerRecord)
                    .whenComplete((result, failure) -> logResult(change, transactionId, result, failure));
        } catch (org.springframework.kafka.KafkaException | org.apache.kafka.common.KafkaException e) {
            logResult(change, transactionId, null, e);
        }
    }

    /**
     * Logs what Kafka answered. Usually runs on the producer's own thread, so the transaction id is put into
     * the log context here again; whatever the thread had there before is put back afterwards.
     */
    private void logResult(WorkloadChange change, String transactionId,
                           SendResult<String, WorkloadMessage> result, Throwable failure) {
        String previous = MDC.get(TransactionIdFilter.MDC_KEY);
        if (transactionId != null) {
            MDC.put(TransactionIdFilter.MDC_KEY, transactionId);
        }
        try {
            if (failure == null) {
                RecordMetadata metadata = result.getRecordMetadata();
                log.info("Sent {} of {} min for trainer username={} on {} to {}-{} at offset {}",
                        change.action(), change.trainingDuration(), change.trainerUsername(), change.trainingDate(),
                        metadata.topic(), metadata.partition(), metadata.offset());
            } else {
                log.error("Kafka unavailable, {} of {} min for trainer username={} on {} was not sent: {}",
                        change.action(), change.trainingDuration(), change.trainerUsername(), change.trainingDate(),
                        NestedExceptionUtils.getMostSpecificCause(failure).toString());
            }
        } finally {
            if (previous == null) {
                MDC.remove(TransactionIdFilter.MDC_KEY);
            } else {
                MDC.put(TransactionIdFilter.MDC_KEY, previous);
            }
        }
    }
}
