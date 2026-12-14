package com.epam.gymcrm.infrastructure.workload;

import com.epam.gymcrm.application.port.out.WorkloadChange;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

/**
 * The reporter with a real RestClient whose requests go to a mock server instead of the network,
 * so the test sees exactly what would be sent to the Trainer Workload service.
 */
class RestWorkloadReporterTest {

    private static final String URL = "http://trainer-workload-service/api/v1/workloads";
    private static final WorkloadChange CHANGE = new WorkloadChange("Ivan.Petrov", "Ivan", "Petrov", true,
            LocalDate.of(2026, 12, 5), 60, WorkloadChange.Action.ADD);

    private MockRestServiceServer server;
    private RestWorkloadReporter reporter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://trainer-workload-service");
        server = MockRestServiceServer.bindTo(builder).build();
        ServiceTokenIssuer issuer = new ServiceTokenIssuer(new WorkloadClientProperties(
                "http://trainer-workload-service",
                new WorkloadClientProperties.Token("a-secret-that-is-long-enough-for-hs256-0123",
                        "trainer-workload-service", Duration.ofMinutes(5))));
        reporter = new RestWorkloadReporter(builder.build(), issuer);
    }

    @AfterEach
    void clearLoggingContext() {
        MDC.clear();
    }

    @Test
    void reportPostsTheContractBodyWithAServiceTokenAndTheTransactionId() {
        MDC.put("transactionId", "tx-42");
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", startsWith("Bearer ey")))
                .andExpect(header("X-Transaction-Id", "tx-42"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.trainerUsername").value("Ivan.Petrov"))
                .andExpect(jsonPath("$.trainerFirstName").value("Ivan"))
                .andExpect(jsonPath("$.trainerLastName").value("Petrov"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.trainingDate").value("2026-12-05"))
                .andExpect(jsonPath("$.trainingDuration").value(60))
                .andExpect(jsonPath("$.actionType").value("ADD"))
                .andRespond(withSuccess());

        reporter.report(CHANGE);

        server.verify();
    }

    @Test
    void withoutATransactionIdTheHeaderIsNotSent() {
        server.expect(requestTo(URL))
                .andExpect(headerDoesNotExist("X-Transaction-Id"))
                .andRespond(withSuccess());

        reporter.report(CHANGE);

        server.verify();
    }

    @Test
    void errorAnswerOfTheServiceIsThrown() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> reporter.report(CHANGE)).isInstanceOf(RestClientException.class);
    }

    @Test
    void rejectedTokenIsThrown() {
        server.expect(requestTo(URL)).andRespond(withUnauthorizedRequest());

        assertThatThrownBy(() -> reporter.report(CHANGE)).isInstanceOf(RestClientException.class);
    }
}
