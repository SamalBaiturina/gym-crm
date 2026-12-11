package com.epam.gymcrm.infrastructure.workload;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

/** Body of POST /api/v1/workloads: the contract of the Trainer Workload service. */
public record WorkloadRequest(String trainerUsername, String trainerFirstName, String trainerLastName,
                       @JsonProperty("isActive") boolean isActive,
                       @JsonFormat(pattern = "yyyy-MM-dd") LocalDate trainingDate,
                       int trainingDuration, String actionType) {

    /** The request for a workload change. */
    public static WorkloadRequest from(WorkloadChange change) {
        return new WorkloadRequest(change.trainerUsername(), change.trainerFirstName(), change.trainerLastName(),
                change.active(), change.trainingDate(), change.trainingDuration(), change.action().name());
    }
}
