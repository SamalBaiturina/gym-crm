package com.epam.gymcrm.component;

import com.epam.gymcrm.infrastructure.messaging.KafkaWorkloadReporter;
import com.epam.gymcrm.infrastructure.web.logging.TransactionIdFilter;
import com.jayway.jsonpath.JsonPath;
import io.cucumber.java.en.Then;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks of the records Gym CRM writes to the workload topic for the Trainer Workload service. The producer sends
 * after the database transaction is committed and does not block the request, so the steps wait for the record.
 */
public class WorkloadRecordSteps {

    private static final Duration WAIT = Duration.ofSeconds(15);
    /** How long a step watches the topic to be sure that nothing was sent. */
    private static final Duration QUIET = Duration.ofSeconds(2);

    private final GymCrmScenarioState state;

    public WorkloadRecordSteps(GymCrmScenarioState state) {
        this.state = state;
    }

    /** The key is the trainer's username; the value is the JSON message the workload service reads. */
    @Then("a workload record {word} of {int} minutes on {string} is sent for the trainer {string}")
    public void recordIsSent(String action, int minutes, String date, String trainer) {
        ConsumerRecord<String, String> found = state.getRecordReader().awaitRecord(trainer,
                consumerRecord -> action.equals(read(consumerRecord, "$.actionType"))
                        && String.valueOf(minutes).equals(read(consumerRecord, "$.trainingDuration"))
                        && date.equals(read(consumerRecord, "$.trainingDate")),
                WAIT);
        assertThat(read(found, "$.trainerUsername")).isEqualTo(trainer);
        state.setLastRecord(found);
    }

    @Then("the workload record names the trainer {string} {string} as active")
    public void recordNamesTrainer(String firstName, String lastName) {
        assertThat(read(state.getLastRecord(), "$.trainerFirstName")).isEqualTo(firstName);
        assertThat(read(state.getLastRecord(), "$.trainerLastName")).isEqualTo(lastName);
        assertThat(read(state.getLastRecord(), "$.isActive")).isEqualTo("true");
    }

    /** The record and the HTTP response carry the same transaction id, so the logs of both services can be joined. */
    @Then("the workload record carries the transaction id of the response")
    public void recordCarriesTransactionId() {
        Header header = state.getLastRecord().headers().lastHeader(KafkaWorkloadReporter.TRANSACTION_ID_HEADER);
        assertThat(header).isNotNull();
        assertThat(new String(header.value(), StandardCharsets.UTF_8))
                .isEqualTo(state.getLastResponse().getResponse().getHeader(TransactionIdFilter.HEADER));
    }

    @Then("no workload record is sent for the trainer {string}")
    public void noRecordIsSent(String trainer) {
        assertThat(state.getRecordReader().anyRecordWithin(trainer, consumerRecord -> true, QUIET)).isFalse();
    }

    @Then("no workload record {word} is sent for the trainer {string}")
    public void noRecordOfActionIsSent(String action, String trainer) {
        assertThat(state.getRecordReader().anyRecordWithin(trainer,
                consumerRecord -> action.equals(read(consumerRecord, "$.actionType")), QUIET)).isFalse();
    }

    private static String read(ConsumerRecord<String, String> consumerRecord, String jsonPath) {
        return String.valueOf((Object) JsonPath.read(consumerRecord.value(), jsonPath));
    }
}
