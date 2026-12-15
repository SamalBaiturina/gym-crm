package com.epam.gymcrm.integration;

import com.jayway.jsonpath.JsonPath;
import io.cucumber.java.en.Then;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The Trainer Workload side of the integration scenarios: its REST API is read to see what arrived through Kafka.
 * A training reaches the service asynchronously (Gym CRM → Kafka → listener → MongoDB), so a check waits for the
 * expected state with Awaitility instead of sleeping for a fixed time.
 */
public class WorkloadServiceSteps {

    private static final Duration WAIT = Duration.ofSeconds(30);
    /** How long a check watches that nothing arrives. */
    private static final Duration QUIET = Duration.ofSeconds(5);

    private final WorkloadServiceClient workloadService;

    public WorkloadServiceSteps(WorkloadServiceClient workloadService) {
        this.workloadService = workloadService;
    }

    @Then("the Trainer Workload service shows {int} minutes for {string} in {string}")
    public void showsMinutes(int minutes, String trainer, String month) {
        YearMonth yearMonth = YearMonth.parse(month);
        await().atMost(WAIT).untilAsserted(() -> {
            HttpResponse<String> response = workloadService.getMonth(trainer, yearMonth.getYear(),
                    yearMonth.getMonthValue());
            assertThat(response.statusCode()).isEqualTo(200);
            Integer actual = JsonPath.read(response.body(), "$.trainingSummaryDuration");
            assertThat(actual).isEqualTo(minutes);
        });
    }

    @Then("the Trainer Workload service shows the trainer {string} as {string} {string}, {string}")
    public void showsTrainer(String trainer, String firstName, String lastName, String status) {
        await().atMost(WAIT).untilAsserted(() -> {
            HttpResponse<String> response = workloadService.getWorkload(trainer);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(JsonPath.<String>read(response.body(), "$.trainerFirstName")).isEqualTo(firstName);
            assertThat(JsonPath.<String>read(response.body(), "$.trainerLastName")).isEqualTo(lastName);
            assertThat(JsonPath.<String>read(response.body(), "$.trainerStatus")).isEqualTo(status);
        });
    }

    /** Watches for a while that the trainer never appears in the workload service. */
    @Then("the Trainer Workload service has no workload for {string}")
    public void hasNoWorkload(String trainer) {
        await().during(QUIET).atMost(QUIET.plusSeconds(5))
                .until(() -> workloadService.getWorkload(trainer).statusCode() == 404);
    }

    @Then("the Trainer Workload service refuses to show the workload of {string} without a service token")
    public void refusesWithoutToken(String trainer) {
        assertThat(workloadService.getWorkloadWithoutToken(trainer).statusCode()).isEqualTo(401);
    }
}
