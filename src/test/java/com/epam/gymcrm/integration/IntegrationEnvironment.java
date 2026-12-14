package com.epam.gymcrm.integration;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/**
 * The part of the system that runs in Docker during the integration scenarios, started once for the whole run with
 * Testcontainers (and removed by it at the end):
 * <pre>
 *  Gym CRM (in the test JVM) ──► Kafka ──► Trainer Workload service ──► MongoDB
 *        H2                       (container)        (container)        (container)
 * </pre>
 * The containers share one Docker network, where they find each other by name ({@code kafka}, {@code mongo}).
 * Gym CRM and the test reach them through the ports Testcontainers publishes on this machine.
 * <p>
 * The Trainer Workload image is built from the Dockerfile of the neighbouring repository
 * ({@code ../trainer-workload-service}, or the folder given by {@code -Dworkload.project.dir=...}).
 * The first build downloads the Maven dependencies and takes a few minutes; Docker keeps the layers for the next run.
 */
final class IntegrationEnvironment {

    /** The secret that signs the service tokens; the workload container gets it as SERVICE_JWT_SECRET. */
    static final String SERVICE_SECRET = "integration-test-service-secret-0123456789";

    private static final Network NETWORK = Network.newNetwork();

    private static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.1"))
            .withNetwork(NETWORK)
            // a second listener for the containers: they reach the broker as kafka:19092
            .withListener("kafka:19092");

    private static final GenericContainer<?> MONGO = new GenericContainer<>(DockerImageName.parse("mongo:8.0"))
            .withNetwork(NETWORK)
            .withNetworkAliases("mongo")
            .withExposedPorts(27017)
            .waitingFor(Wait.forLogMessage(".*Waiting for connections.*", 1));

    private static final GenericContainer<?> WORKLOAD = new GenericContainer<>(
            new ImageFromDockerfile("gym-crm-workload-it", false)
                    .withDockerfile(workloadProjectDir().resolve("Dockerfile")))
            .withNetwork(NETWORK)
            .withExposedPorts(8081)
            .withEnv("SPRING_PROFILES_ACTIVE", "dev")
            .withEnv("KAFKA_BOOTSTRAP_SERVERS", "kafka:19092")
            .withEnv("MONGODB_URI", "mongodb://mongo:27017/trainer_workload")
            .withEnv("SERVICE_JWT_SECRET", SERVICE_SECRET)
            // no Eureka server in this test: the service must not try to register
            .withEnv("EUREKA_CLIENT_ENABLED", "false")
            .dependsOn(KAFKA, MONGO)
            .waitingFor(Wait.forHttp("/actuator/health").forPort(8081).forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));

    private static boolean started;

    private IntegrationEnvironment() {
    }

    /** Starts the containers on the first call; later calls do nothing. */
    static synchronized void start() {
        if (!started) {
            Startables.deepStart(KAFKA, MONGO, WORKLOAD).join();
            started = true;
        }
    }

    /** Kafka as Gym CRM sees it from this machine. */
    static String kafkaBootstrapServers() {
        return KAFKA.getBootstrapServers();
    }

    /** The base URL of the Trainer Workload REST API as the test sees it from this machine. */
    static String workloadUrl() {
        return "http://" + WORKLOAD.getHost() + ":" + WORKLOAD.getMappedPort(8081);
    }

    /** Deletes every workload document, so a scenario starts with an empty workload database. */
    static void deleteAllWorkloads() {
        try {
            var result = MONGO.execInContainer("mongosh", "--quiet", "trainer_workload",
                    "--eval", "db.trainer_workloads.deleteMany({})");
            if (result.getExitCode() != 0) {
                throw new IllegalStateException("Could not empty the workload collection: " + result.getStderr());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not reach the MongoDB container", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while emptying the workload collection", e);
        }
    }

    private static Path workloadProjectDir() {
        Path dir = Path.of(System.getProperty("workload.project.dir", "../trainer-workload-service"))
                .toAbsolutePath().normalize();
        if (!Files.isRegularFile(dir.resolve("Dockerfile"))) {
            throw new IllegalStateException("No Dockerfile in " + dir + ": clone trainer-workload-service next to "
                    + "gym-crm or pass -Dworkload.project.dir=<its folder>");
        }
        return dir;
    }
}
