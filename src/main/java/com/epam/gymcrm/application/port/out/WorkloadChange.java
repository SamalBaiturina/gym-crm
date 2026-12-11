package com.epam.gymcrm.application.port.out;

import com.epam.gymcrm.domain.model.Training;
import com.epam.gymcrm.domain.model.User;

import java.time.LocalDate;

/**
 * A training that was added or deleted, with the trainer it belongs to: what the Trainer Workload
 * service needs to recount the trainer's minutes of the month.
 *
 * @param trainerUsername  the trainer's username
 * @param trainerFirstName the trainer's first name
 * @param trainerLastName  the trainer's last name
 * @param active           whether the trainer's account is active
 * @param trainingDate     the day of the training
 * @param trainingDuration the training's length in minutes
 * @param action           ADD for a new training, DELETE for a deleted one
 */
public record WorkloadChange(String trainerUsername, String trainerFirstName, String trainerLastName,
                             boolean active, LocalDate trainingDate, int trainingDuration, Action action) {

    /** What happened to the training. */
    public enum Action {
        /** The training was added: its minutes count. */
        ADD,
        /** The training was deleted: its minutes no longer count. */
        DELETE
    }

    /** The change for a training of the trainer. */
    public static WorkloadChange of(Training training, Action action) {
        User trainer = training.trainer().user();
        return new WorkloadChange(trainer.username(), trainer.firstName(), trainer.lastName(), trainer.isActive(),
                training.trainingDate(), training.trainingDuration(), action);
    }
}
