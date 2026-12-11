package com.epam.gymcrm.application.port.out;

/**
 * Reports added and deleted trainings to the Trainer Workload service. The services call this port and
 * do not know how the report travels: the infrastructure layer sends it over HTTP.
 */
public interface WorkloadReporter {

    /** Tells the Trainer Workload service that a training of a trainer was added or deleted. */
    void report(WorkloadChange change);
}
