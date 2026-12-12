package com.epam.gymcrm.infrastructure.messaging;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

/**
 * The value of a record in the workload topic: the contract with the Trainer Workload service.
 * It is written as JSON, for example
 * <pre>
 * {"trainerUsername":"Ivan.Petrov","trainerFirstName":"Ivan","trainerLastName":"Petrov","isActive":true,
 *  "trainingDate":"2026-12-05","trainingDuration":60,"actionType":"ADD"}
 * </pre>
 * No Java class name travels with it: the two services share only this JSON format, each has its own class.
 * The message holds no password and no token.
 *
 * @param trainerUsername  the trainer's username, also the record's key
 * @param trainerFirstName the trainer's first name
 * @param trainerLastName  the trainer's last name
 * @param isActive         whether the trainer's account is active
 * @param trainingDate     the day of the training, as yyyy-MM-dd
 * @param trainingDuration the training's length in minutes
 * @param actionType       ADD for a new training, DELETE for a deleted one
 */
public record WorkloadMessage(String trainerUsername, String trainerFirstName, String trainerLastName,
                             @JsonProperty("isActive") boolean isActive,
                             @JsonFormat(pattern = "yyyy-MM-dd") LocalDate trainingDate,
                             int trainingDuration, String actionType) {

    /** The message for a workload change. */
    public static WorkloadMessage from(WorkloadChange change) {
        return new WorkloadMessage(change.trainerUsername(), change.trainerFirstName(), change.trainerLastName(),
                change.active(), change.trainingDate(), change.trainingDuration(), change.action().name());
    }

    /** Without the trainer's name: a message printed by mistake does not put personal data into the log. */
    @Override
    public String toString() {
        return "WorkloadMessage[trainerUsername=" + trainerUsername + ", trainingDate=" + trainingDate
                + ", trainingDuration=" + trainingDuration + ", actionType=" + actionType + "]";
    }
}
