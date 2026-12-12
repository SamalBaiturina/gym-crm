package com.epam.gymcrm.infrastructure.messaging;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WorkloadMessageTest {

    private static final WorkloadChange DELETE = new WorkloadChange("Ivan.Petrov", "Ivan", "Petrov", false,
            LocalDate.of(2026, 12, 5), 45, WorkloadChange.Action.DELETE);

    @Test
    void fromTakesEveryFieldOfTheChange() {
        assertThat(WorkloadMessage.from(DELETE)).isEqualTo(new WorkloadMessage("Ivan.Petrov", "Ivan", "Petrov",
                false, LocalDate.of(2026, 12, 5), 45, "DELETE"));
    }

    @Test
    void toStringLeavesOutTheTrainersName() {
        assertThat(WorkloadMessage.from(DELETE).toString())
                .contains("Ivan.Petrov", "2026-12-05", "45", "DELETE")
                .doesNotContain("trainerFirstName", "trainerLastName");
    }
}
