package com.epam.gymcrm.infrastructure.workload;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * How long Gym CRM waits for the Trainer Workload service, from {@code gymcrm.workload.timeout.*}.
 * Without a limit a slow service would hold a Gym CRM thread for as long as it likes; with many such calls
 * Gym CRM would run out of threads and stop answering too.
 *
 * @param connect how long to wait for the connection to open
 * @param read    how long to wait for the answer once the request is sent
 */
@ConfigurationProperties("gymcrm.workload.timeout")
public record WorkloadTimeouts(Duration connect, Duration read) {

    public WorkloadTimeouts {
        if (connect == null || connect.isZero() || connect.isNegative()) {
            throw new IllegalStateException("gymcrm.workload.timeout.connect must be positive");
        }
        if (read == null || read.isZero() || read.isNegative()) {
            throw new IllegalStateException("gymcrm.workload.timeout.read must be positive");
        }
    }
}
