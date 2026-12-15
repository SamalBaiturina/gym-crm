package com.epam.gymcrm.infrastructure.messaging;

import ch.qos.logback.classic.Level;
import com.epam.gymcrm.application.port.out.WorkloadChange;
import com.epam.gymcrm.support.LogCapture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.header.Header;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The reporter with a mocked KafkaTemplate: what is sent, with which key and header, when, and what is logged.
 * {@code KafkaWorkloadReporterIntegrationTest} checks the same against a real broker.
 */
@ExtendWith(MockitoExtension.class)
class KafkaWorkloadReporterTest {

    private static final String TOPIC = "trainer-workload";
    private static final WorkloadChange CHANGE = new WorkloadChange("Anna.Brown", "Anna", "Brown", true,
            LocalDate.of(2026, 12, 10), 60, WorkloadChange.Action.ADD);

    @Mock
    private KafkaTemplate<String, WorkloadMessage> kafkaTemplate;
    @Captor
    private ArgumentCaptor<ProducerRecord<String, WorkloadMessage>> recordCaptor;

    private KafkaWorkloadReporter reporter;

    @BeforeEach
    void setUp() {
        reporter = new KafkaWorkloadReporter(kafkaTemplate, new WorkloadMessagingProperties(TOPIC, 3, 1));
    }

    @AfterEach
    void cleanUp() {
        MDC.clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /** Kafka accepted the record: partition 1, offset 7. */
    @SuppressWarnings("unchecked")
    private void kafkaAccepts() {
        RecordMetadata metadata = mock(RecordMetadata.class);
        when(metadata.topic()).thenReturn(TOPIC);
        when(metadata.partition()).thenReturn(1);
        when(metadata.offset()).thenReturn(7L);
        SendResult<String, WorkloadMessage> result = mock(SendResult.class);
        when(result.getRecordMetadata()).thenReturn(metadata);
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(result));
    }

    private ProducerRecord<String, WorkloadMessage> sentRecord() {
        verify(kafkaTemplate).send(recordCaptor.capture());
        return recordCaptor.getValue();
    }

    @Test
    void recordGoesToTheTopicWithTheTrainerAsItsKey() {
        kafkaAccepts();

        reporter.report(CHANGE);

        ProducerRecord<String, WorkloadMessage> sent = sentRecord();
        assertThat(sent.topic()).isEqualTo(TOPIC);
        assertThat(sent.key()).isEqualTo("Anna.Brown");
        assertThat(sent.value()).isEqualTo(WorkloadMessage.from(CHANGE));
    }

    @Test
    void theTransactionIdOfTheRequestTravelsAsAHeader() {
        kafkaAccepts();
        MDC.put("transactionId", "tx-7");

        reporter.report(CHANGE);

        Header header = sentRecord().headers().lastHeader(KafkaWorkloadReporter.TRANSACTION_ID_HEADER);
        assertThat(new String(header.value(), StandardCharsets.UTF_8)).isEqualTo("tx-7");
        assertThat(MDC.get("transactionId")).isEqualTo("tx-7");
    }

    @Test
    void withoutATransactionIdNoHeaderIsAdded() {
        kafkaAccepts();

        reporter.report(CHANGE);

        assertThat(sentRecord().headers().lastHeader(KafkaWorkloadReporter.TRANSACTION_ID_HEADER)).isNull();
    }

    @Test
    void insideATransactionTheRecordWaitsForTheCommit() {
        kafkaAccepts();
        TransactionSynchronizationManager.initSynchronization();

        reporter.report(CHANGE);
        verifyNoInteractions(kafkaTemplate);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(sentRecord().key()).isEqualTo("Anna.Brown");
    }

    @Test
    void rolledBackTransactionSendsNothing() {
        TransactionSynchronizationManager.initSynchronization();

        reporter.report(CHANGE);
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void acceptedRecordIsLoggedWithItsPartitionAndOffset() {
        kafkaAccepts();

        try (LogCapture logs = new LogCapture(KafkaWorkloadReporter.class)) {
            reporter.report(CHANGE);

            assertThat(logs.messages(Level.INFO)).singleElement().asString()
                    .contains("ADD of 60 min", "username=Anna.Brown", "2026-12-10", "trainer-workload-1", "offset 7");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void failedSendIsLoggedAndNotThrown() {
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new TimeoutException("Topic not present in metadata")));

        try (LogCapture logs = new LogCapture(KafkaWorkloadReporter.class)) {
            assertThatNoException().isThrownBy(() -> reporter.report(CHANGE));

            assertThat(logs.messages(Level.ERROR)).singleElement().asString()
                    .contains("was not sent", "username=Anna.Brown", "Topic not present in metadata");
            assertThat(logs.messages(Level.INFO)).isEmpty();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void exceptionThrownBySendIsLoggedAndNotThrown() {
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenThrow(new KafkaException("Send failed"));

        try (LogCapture logs = new LogCapture(KafkaWorkloadReporter.class)) {
            assertThatNoException().isThrownBy(() -> reporter.report(CHANGE));

            assertThat(logs.messages(Level.ERROR)).singleElement().asString().contains("was not sent");
        }
    }
}
