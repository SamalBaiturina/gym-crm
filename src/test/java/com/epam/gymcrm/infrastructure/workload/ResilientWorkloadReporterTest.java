package com.epam.gymcrm.infrastructure.workload;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.ResourceAccessException;

import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The decorator with a stand-in circuit breaker: the tests check what the decorator itself decides
 * (when to call, what happens on a failure, which transaction id the call carries), not Resilience4j.
 */
@ExtendWith(MockitoExtension.class)
class ResilientWorkloadReporterTest {

    private static final WorkloadChange CHANGE = new WorkloadChange("Anna.Brown", "Anna", "Brown", true,
            LocalDate.of(2026, 12, 10), 60, WorkloadChange.Action.ADD);

    /** Runs the call on the calling thread and falls back on any exception, like a closed circuit breaker. */
    private static final CircuitBreaker SAME_THREAD = new CircuitBreaker() {
        @Override
        public <T> T run(Supplier<T> toRun, Function<Throwable, T> fallback) {
            try {
                return toRun.get();
            } catch (RuntimeException e) {
                return fallback.apply(e);
            }
        }
    };

    /** Runs the call on another thread, as a circuit breaker with a time limiter does. */
    private static final CircuitBreaker OTHER_THREAD = new CircuitBreaker() {
        @Override
        public <T> T run(Supplier<T> toRun, Function<Throwable, T> fallback) {
            try {
                return CompletableFuture.supplyAsync(toRun).get();
            } catch (Exception e) {
                return fallback.apply(e);
            }
        }
    };

    @Mock
    private RestWorkloadReporter delegate;
    @Mock
    private CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    private ResilientWorkloadReporter reporter(CircuitBreaker circuitBreaker) {
        when(circuitBreakerFactory.create("workload")).thenReturn(circuitBreaker);
        return new ResilientWorkloadReporter(delegate, circuitBreakerFactory);
    }

    @AfterEach
    void cleanUp() {
        MDC.clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void outsideATransactionTheChangeIsReportedAtOnce() {
        reporter(SAME_THREAD).report(CHANGE);

        verify(delegate).report(CHANGE);
    }

    @Test
    void failedCallEndsInTheFallbackAndIsNotThrown() {
        ResilientWorkloadReporter reporter = reporter(SAME_THREAD);
        doThrow(new ResourceAccessException("Read timed out")).when(delegate).report(CHANGE);

        assertThatNoException().isThrownBy(() -> reporter.report(CHANGE));
    }

    @Test
    void insideATransactionTheChangeWaitsForTheCommit() {
        ResilientWorkloadReporter reporter = reporter(SAME_THREAD);
        TransactionSynchronizationManager.initSynchronization();

        reporter.report(CHANGE);
        verifyNoInteractions(delegate);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(delegate).report(CHANGE);
    }

    @Test
    void rolledBackTransactionReportsNothing() {
        ResilientWorkloadReporter reporter = reporter(SAME_THREAD);
        TransactionSynchronizationManager.initSynchronization();

        reporter.report(CHANGE);
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(delegate);
    }

    @Test
    void transactionIdTravelsWithTheCallToAnotherThread() {
        ResilientWorkloadReporter reporter = reporter(OTHER_THREAD);
        AtomicReference<String> seenByTheCall = new AtomicReference<>();
        doAnswer(invocation -> {
            seenByTheCall.set(MDC.get("transactionId"));
            return null;
        }).when(delegate).report(CHANGE);
        MDC.put("transactionId", "tx-7");

        reporter.report(CHANGE);

        assertThat(seenByTheCall.get()).isEqualTo("tx-7");
        assertThat(MDC.get("transactionId")).isEqualTo("tx-7");
    }
}
