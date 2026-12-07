package com.epam.gymcrm.infrastructure.workload;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkloadClientPropertiesTest {

    private static final String SECRET = "a-secret-that-is-long-enough-for-hs256-0123";
    private static final Duration FIVE_MINUTES = Duration.ofMinutes(5);

    @Test
    void validSettingsAreAccepted() {
        WorkloadClientProperties properties = new WorkloadClientProperties("http://trainer-workload-service",
                new WorkloadClientProperties.Token(SECRET, "trainer-workload-service", FIVE_MINUTES));

        assertThat(properties.baseUrl()).isEqualTo("http://trainer-workload-service");
        assertThat(properties.token().expiration()).isEqualTo(FIVE_MINUTES);
    }

    @Test
    void missingBaseUrlOrTokenStopsTheStart() {
        WorkloadClientProperties.Token token = new WorkloadClientProperties.Token(SECRET, "aud", FIVE_MINUTES);

        assertThatThrownBy(() -> new WorkloadClientProperties(" ", token))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("base-url");
        assertThatThrownBy(() -> new WorkloadClientProperties("http://trainer-workload-service", null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("token");
    }

    @Test
    void shortSecretEmptyAudienceOrBadLifetimeStopsTheStart() {
        assertThatThrownBy(() -> new WorkloadClientProperties.Token("short", "aud", FIVE_MINUTES))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("SERVICE_JWT_SECRET");
        assertThatThrownBy(() -> new WorkloadClientProperties.Token(SECRET, "", FIVE_MINUTES))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("audience");
        assertThatThrownBy(() -> new WorkloadClientProperties.Token(SECRET, "aud", Duration.ZERO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("expiration");
    }

    @Test
    void secretIsNeverPrinted() {
        WorkloadClientProperties properties = new WorkloadClientProperties("http://trainer-workload-service",
                new WorkloadClientProperties.Token(SECRET, "trainer-workload-service", FIVE_MINUTES));

        assertThat(properties.toString()).doesNotContain(SECRET);
    }
}
