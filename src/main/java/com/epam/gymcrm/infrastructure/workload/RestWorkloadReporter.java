package com.epam.gymcrm.infrastructure.workload;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import com.epam.gymcrm.application.port.out.WorkloadReporter;
import com.epam.gymcrm.infrastructure.web.logging.TransactionIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Sends the workload changes to the Trainer Workload service: POST /api/v1/workloads with a fresh service token
 * and the transaction id of the current request, so the call has the same id in the logs of both services.
 * The address comes from the RestClient, which finds the service in Eureka by its logical name.
 * A failed call throws a {@link RestClientException}.
 */
@Component
public class RestWorkloadReporter implements WorkloadReporter {

    static final String PATH = "/api/v1/workloads";

    private static final Logger log = LoggerFactory.getLogger(RestWorkloadReporter.class);

    private final RestClient restClient;
    private final ServiceTokenIssuer tokenIssuer;

    public RestWorkloadReporter(RestClient workloadRestClient, ServiceTokenIssuer tokenIssuer) {
        this.restClient = workloadRestClient;
        this.tokenIssuer = tokenIssuer;
    }

    @Override
    public void report(WorkloadChange change) {
        String transactionId = MDC.get(TransactionIdFilter.MDC_KEY);
        log.debug("Reporting {} of {} min for trainer username={} to the workload service",
                change.action(), change.trainingDuration(), change.trainerUsername());
        restClient.post()
                .uri(PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenIssuer.issue())
                .headers(headers -> {
                    if (transactionId != null) {
                        headers.set(TransactionIdFilter.HEADER, transactionId);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(WorkloadRequest.from(change))
                .retrieve()
                .toBodilessEntity();
        log.info("Reported {} of {} min for trainer username={} on {} to the workload service",
                change.action(), change.trainingDuration(), change.trainerUsername(), change.trainingDate());
    }
}
