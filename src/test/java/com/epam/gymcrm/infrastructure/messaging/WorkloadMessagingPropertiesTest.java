package com.epam.gymcrm.infrastructure.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkloadMessagingPropertiesTest {

    @Test
    void keepsTheSettings() {
        WorkloadMessagingProperties properties = new WorkloadMessagingProperties("trainer-workload", 3, 1);

        assertThat(properties.topic()).isEqualTo("trainer-workload");
        assertThat(properties.partitions()).isEqualTo(3);
        assertThat(properties.replicas()).isEqualTo(1);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void missingTopicStopsTheStart(String topic) {
        assertThatThrownBy(() -> new WorkloadMessagingProperties(topic, 3, 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("gymcrm.workload.messaging.topic");
    }

    @Test
    void noPartitionsStopsTheStart() {
        assertThatThrownBy(() -> new WorkloadMessagingProperties("trainer-workload", 0, 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("partitions");
    }

    @Test
    void noReplicasStopsTheStart() {
        assertThatThrownBy(() -> new WorkloadMessagingProperties("trainer-workload", 3, 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("replicas");
    }
}
