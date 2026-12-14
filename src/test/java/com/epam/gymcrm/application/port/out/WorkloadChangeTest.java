package com.epam.gymcrm.application.port.out;

import com.epam.gymcrm.domain.model.Trainee;
import com.epam.gymcrm.domain.model.Trainer;
import com.epam.gymcrm.domain.model.Training;
import com.epam.gymcrm.domain.model.TrainingType;
import com.epam.gymcrm.domain.model.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WorkloadChangeTest {

    @Test
    void ofTakesTheTrainerAndTheTrainingFromTheTraining() {
        Trainer trainer = new Trainer(2L, new User("Ivan", "Petrov", "Ivan.Petrov", "hash", false),
                new TrainingType(1L, "YOGA"));
        Trainee trainee = new Trainee(1L, new User("Anna", "Smirnova", "Anna.Smirnova", "hash", true),
                LocalDate.of(1995, 3, 1), "Astana");
        Training training = new Training(10L, trainee, trainer, "Morning yoga", trainer.specialization(),
                LocalDate.of(2026, 12, 5), 60);

        WorkloadChange change = WorkloadChange.of(training, WorkloadChange.Action.ADD);

        assertThat(change).isEqualTo(new WorkloadChange("Ivan.Petrov", "Ivan", "Petrov", false,
                LocalDate.of(2026, 12, 5), 60, WorkloadChange.Action.ADD));
    }
}
