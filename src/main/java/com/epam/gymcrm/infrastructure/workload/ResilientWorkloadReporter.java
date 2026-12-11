package com.epam.gymcrm.infrastructure.workload;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import com.epam.gymcrm.application.port.out.WorkloadReporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Map;

/**
 * The {@link WorkloadReporter} the services get: a decorator around {@link RestWorkloadReporter} that keeps
 * a broken Trainer Workload service from breaking Gym CRM.
 * <ul>
 *   <li>Inside a transaction the report waits until the transaction commits, so the workload service never
 *       hears about a training that was rolled back.</li>
 *   <li>The call goes through the circuit breaker {@value #CIRCUIT_BREAKER}. After too many failures or slow
 *       calls it opens and calls are not even tried for a while; then a few trial calls decide whether it
 *       closes again.</li>
 *   <li>A failed or skipped call ends in the fallback: a WARN line in the log. Nothing is thrown, so the
 *       user's request still succeeds: the training is saved in Gym CRM, only its workload report is lost.</li>
 * </ul>
 */
@Primary
@Component
public class ResilientWorkloadReporter implements WorkloadReporter {

    static final String CIRCUIT_BREAKER = "workload";

    private static final Logger log = LoggerFactory.getLogger(ResilientWorkloadReporter.class);

    private final WorkloadReporter delegate;
    private final CircuitBreaker circuitBreaker;

    public ResilientWorkloadReporter(RestWorkloadReporter delegate, CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.delegate = delegate;
        this.circuitBreaker = circuitBreakerFactory.create(CIRCUIT_BREAKER);
    }

    @Override
    public void report(WorkloadChange change) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(change);
                }
            });
        } else {
            send(change);
        }
    }

    private void send(WorkloadChange change) {
        // the call may run on another thread; it takes the transaction id of the request with it
        Map<String, String> loggingContext = MDC.getCopyOfContextMap();
        circuitBreaker.run(() -> {
            withLoggingContext(loggingContext, () -> delegate.report(change));
            return null;
        }, failure -> {
            withLoggingContext(loggingContext, () -> fallback(change, failure));
            return null;
        });
    }

    private void fallback(WorkloadChange change, Throwable failure) {
        log.warn("Workload service unavailable, {} of {} min for trainer username={} on {} was not reported: {}",
                change.action(), change.trainingDuration(), change.trainerUsername(), change.trainingDate(),
                failure.toString());
    }

    /** Runs the action with the given logging context and puts the thread's own context back afterwards. */
    private static void withLoggingContext(Map<String, String> context, Runnable action) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        if (context != null) {
            MDC.setContextMap(context);
        }
        try {
            action.run();
        } finally {
            if (previous == null) {
                MDC.clear();
            } else {
                MDC.setContextMap(previous);
            }
        }
    }
}
