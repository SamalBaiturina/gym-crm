package com.epam.gymcrm.infrastructure.workload;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkloadTimeoutsTest {

    @Test
    void positiveTimeoutsAreAccepted() {
        WorkloadTimeouts timeouts = new WorkloadTimeouts(Duration.ofSeconds(2), Duration.ofSeconds(3));

        assertThat(timeouts.connect()).isEqualTo(Duration.ofSeconds(2));
        assertThat(timeouts.read()).isEqualTo(Duration.ofSeconds(3));
    }

    @Test
    void missingOrNonPositiveTimeoutStopsTheStart() {
        assertThatThrownBy(() -> new WorkloadTimeouts(null, Duration.ofSeconds(3)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("connect");
        assertThatThrownBy(() -> new WorkloadTimeouts(Duration.ofSeconds(2), Duration.ZERO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("read");
    }
}
