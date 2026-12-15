# Gym CRM System

Backend for a gym: trainees, trainers and their trainings. Java 21, Maven, Spring Boot, Spring Security (JWT), Hibernate (JPA), PostgreSQL, Spring for Apache Kafka.
This file is the technical context for AI assistants. Setup instructions and the API reference are in `README.md`.

## Repository layout

The system has three microservices, each in its own repository, cloned side by side:

- `gym-crm` (this repository, the root): Gym CRM, the main service. Everything below in this file is about it unless a section says otherwise.
  It also holds `compose.yml`, which runs the whole system, and `.env.example`.
- `../eureka-server` (https://github.com/SamalBaiturina/eureka-server): Eureka Discovery Server, no business code. Gym CRM and the Trainer Workload service register in it.
- `../trainer-workload-service` (https://github.com/SamalBaiturina/trainer-workload-service): keeps each trainer's training minutes per month in MongoDB.
  Gym CRM reports trainings to it only through Kafka (see "Trainer Workload integration").

Each of them has its own `CLAUDE.md`. Never import classes of another service; the JSON of the Kafka record is the only contract.

## Build and test

| Task | Command |
| --- | --- |
| Run all tests | `mvn clean test` |
| Build | `mvn clean package` |
| Run the application | `mvn spring-boot:run` |
| Tests and the 80% coverage check | `mvn clean verify` |
| Component scenarios only (Cucumber), optionally by tag | `mvn test -Dtest=GymCrmComponentTest -Dcucumber.filter.tags="@trainings"` |
| Integration scenarios too (needs Docker and `../trainer-workload-service`) | `mvn verify -Pintegration` |
| Run all services in Docker | `docker compose up -d --build` (settings in `.env`, see `.env.example`) |

- Database: PostgreSQL, database `gymcrm`. `src/main/resources/db/schema.sql` creates the tables
  and inserts the training types.
- The database password comes from the `DB_PASSWORD` environment variable. Never put it into a file.
- Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`: it checks the schema and never changes it.
- Tests use in-memory H2 and an embedded Kafka broker (`@EmbeddedKafka`), so they need no running database or Kafka. The JaCoCo report is written to `target/site/jacoco` during `mvn test`;
  the 80% line coverage check runs in `mvn verify`.

## Docker

- `compose.yml` runs `db` (PostgreSQL), `mongo` (MongoDB 8.0 for the workload service, volume `mongodata`), `kafka` (Apache Kafka 3.9, one KRaft node), `kafka-ui` (port 8090), `eureka-server`,
  `trainer-workload-service` and `app` (Gym CRM).
  Each service has its own two-stage `Dockerfile` (Maven build, then a JRE image, non-root user) in its own repository and its own
  `.dockerignore`. Eureka and the Trainer Workload service are built from their own repositories, cloned next to this one
  (`build: ../eureka-server` and `build: ../trainer-workload-service`).
- Settings come from `.env` (template: `.env.example`): `DB_PASSWORD`, `JWT_SECRET`, `SERVICE_JWT_SECRET` (the workload service's
  read-only API), `MONGO_PASSWORD` (letters and digits only: it is part of the `MONGODB_URI` that Compose gives the workload service). Gym CRM and the
  Trainer Workload service run with the `dev` profile, so none of them has a default value there.
- The services reach Eureka at `EUREKA_URL=http://eureka-server:8761/eureka/` and Kafka at `KAFKA_BOOTSTRAP_SERVERS=kafka:9092`
  (Compose service names). Kafka's second listener `localhost:9094` is for services run with Maven on the host.
  `KAFKA_AUTO_CREATE_TOPICS_ENABLE` is false: topics come from the services' `NewTopic` beans.
- Every container except `kafka-ui` has a health check; `depends_on` with `condition: service_healthy` starts the databases,
  Kafka and Eureka first, then the two services; Gym CRM does not wait for the workload service.
  Published: 8080 (Gym CRM), 8761 (Eureka), 9094 (Kafka), 8090 (Kafka UI), 27017 (MongoDB, `127.0.0.1` only).

## Configuration

- The application starts from `GymCrmApplication` (`@SpringBootApplication`). Spring Boot auto-configures the web server,
  the data source (HikariCP), JPA and transactions, so there is no hand-written Spring configuration for them.
- `application.yml` holds the settings common to all environments. The database settings are in one file per Spring profile:
  `application-local.yml`, `application-dev.yml`, `application-stg.yml`, `application-prod.yml`.
- `local` is the default profile. Select another one with `--spring.profiles.active=<name>` or `SPRING_PROFILES_ACTIVE`
  (with Maven: `-Dspring-boot.run.profiles=<name>`).
- Every environment has its own database (`gymcrm`, `gymcrm_dev`, `gymcrm_stg`, `gymcrm_prod`) and its own connection pool size.
  Passwords and hosts come from environment variables (`DB_PASSWORD`, `DB_HOST`, `DB_USER`); only `local` has a default password, `dev`, `stg` and `prod` require `DB_PASSWORD`.
- Kafka per profile: `spring.kafka.bootstrap-servers` is `localhost:9094` in `local`, `KAFKA_BOOTSTRAP_SERVERS` with that default in `dev`,
  `KAFKA_BOOTSTRAP_SERVERS` required in `stg` and `prod`, where `gymcrm.workload.messaging.replicas` is `KAFKA_TOPIC_REPLICAS` (default 3).
- Actuator exposes only `health`, `info` and `prometheus` (`management.endpoints.web.exposure.include`).
  `SecurityConfig` makes them public, so they need no token.
- JWT settings are under `gymcrm.jwt` (`JwtProperties`): `secret` comes from the `JWT_SECRET` environment variable
  (at least 32 bytes; only `local` has a default), `expiration` is the token lifetime (30 minutes).
  The application does not start without a valid secret.
- Custom metrics: services call the `UsageMetrics` port (`registrationCompleted(role)`, `trainingAdded()`, `authenticationFailed()`),
  `MicrometerUsageMetrics` turns the calls into the counters `gymcrm.registrations{role}`, `gymcrm.trainings.added`,
  `gymcrm.auth.failures`. Services must not import Micrometer. A service test that uses `@InjectMocks` needs `@Mock UsageMetrics`.

## Architecture

Hexagonal (ports and adapters). Dependencies point inward only: `infrastructure` -> `application` -> `domain`.

| Package | Contents |
| --- | --- |
| `domain.model` | Immutable records (`Trainee`, `Trainer`, `Training`, `TrainingType`, `User`), value objects (`AuthenticatedUser`, `Role`, training search criteria) |
| `domain.exception` | `ValidationException`, `NotFoundException`, `ForbiddenOperationException` |
| `application.port.out` | DAO interfaces implemented by the persistence layer, `WorkloadReporter` and `WorkloadChange` (reporting an added or deleted training to the Trainer Workload service), `UsageMetrics` (business events that are counted), `PasswordHasher` (hashing passwords) and `PasswordVerifier` (checking the old password at a password change) |
| `application.service` | Services, use-case commands (`RegisterTrainee`, `RegisterTrainer`, `UpdateTrainee`, `AddTrainingCommand`), read models (`TraineeProfile`, `TrainerProfile`, `UserAccount`), `Registered` (registration result: profile + generated password), `AuthenticationService` (finds the account of a username, records password checks), `AccountService` (password change through the service of the caller's role), `LoginAttemptService` (brute-force protection) |
| `infrastructure.web` | Controllers, DTOs, error handling, request logging filters |
| `infrastructure.persistence` | DAO implementations, JPA entities, mappers |
| `infrastructure.monitoring` | Custom Actuator health indicators, `MicrometerUsageMetrics` (implements `UsageMetrics`) |
| `infrastructure.messaging` | Kafka producer of the workload records: `KafkaWorkloadReporter` (implementation of `WorkloadReporter`: after-commit send, logs, never throws), `WorkloadMessage` (the JSON value, the contract with the workload service), `KafkaConfig` (the `NewTopic` bean), `WorkloadMessagingProperties` (`gymcrm.workload.messaging.*`) |
| `infrastructure.security` | Spring Security: `SecurityConfig` (filter chain, access rules, `AuthenticationManager`), `JwtService`, `JwtProperties`, `JwtAuthenticationFilter`, `AccountUserDetailsService` and `AccountUserDetails`, `JsonSecurityErrorHandler` (401/403 bodies), `JwtLogoutHandler` and `RevokedTokenStore` (logout), `CorsConfig` and `CorsProperties` (CORS), `AuthenticationEventListener`, `LoginBlockingAuthenticationManager` and `LoginBlockedException` (brute-force block), `PasswordEncoderConfig` (BCrypt), `SpringPasswordHasher` (implements `PasswordHasher`), `AuthenticationManagerPasswordVerifier` (implements `PasswordVerifier`) |

Rules:

- Domain models and JPA entities are separate classes, mapped by the mappers in `persistence.mapper`.
- Controllers only map HTTP to a service call and back. Business rules belong to the services.
- Use cases take command objects, not loose arguments.
- The application layer depends on ports, never on JPA, Spring MVC or other infrastructure classes.

## Request flow and security

1. `TransactionIdFilter` puts a `transactionId` into the logging context (MDC) and returns it in a response header.
2. `RestCallLoggingFilter` logs method, path, status and time (level by status); bodies only at DEBUG, passwords and tokens masked. It skips `/actuator` calls.
   Both filters are `@Component` beans; `@Order` keeps this sequence, and both run before the Spring Security chain,
   so rejected requests are logged and carry a transaction id too.
3. The Spring Security filter chain (`SecurityConfig`, stateless, no session, no CSRF):
   the `CorsFilter` (`http.cors()`, configured by the `corsConfigurationSource` bean of `CorsConfig`) comes first:
   it answers the browser's preflight `OPTIONS` without a token and adds the CORS headers to every response, errors included.
   The allowed origins come from `gymcrm.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`).
   `JwtAuthenticationFilter` (placed before `LogoutFilter`) reads `Authorization: Bearer <token>`, checks the token with `JwtService`,
   rejects a token revoked by a logout (`RevokedTokenStore`),
   loads the account through `AccountUserDetailsService` and puts an `AuthenticatedUser` (username, role, active flag; no password)
   into the `SecurityContext` as the principal; the verified `Jwt` is the credentials. Without a valid token the request stays anonymous.
   It is created inside `SecurityConfig` and is not a bean, so Spring Boot does not register it in the servlet container a second time.
   `LogoutFilter` handles `POST /logout` before the access rules: `JwtLogoutHandler` revokes the `jti` of the request's token
   until its expiry and answers 204, or 401 without a valid token. Only that token is revoked; the store is in memory.
4. `AuthorizationFilter` applies the rules of `SecurityConfig`; rejected requests get JSON from `JsonSecurityErrorHandler`
   (401 without a valid token, 403 without the right).
5. The controller receives the caller with `@AuthenticationPrincipal AuthenticatedUser` and passes him to a service.

- Public: `POST /trainees`, `POST /trainers`, `POST /login` and the Actuator endpoints. Everything else needs a token.
- `/trainees/{username}/**` and `/trainers/{username}/**`: only the owner of the username (`#username == authentication.name`),
  and only with an active account (authority `ACCOUNT_ACTIVE`), except `PATCH .../active`, which a deactivated owner may call.
- Any other endpoint needs an active account. A deactivated user can still log in, so that he can activate himself.
- Login and the password change check the password with the `AuthenticationManager` bean
  (`DaoAuthenticationProvider`: `AccountUserDetailsService` + BCrypt). An unknown username and a wrong password give the same 401.
  Every check publishes an event; `AuthenticationEventListener` passes it to `AuthenticationService` (log and failure counter).
- Brute force: `AuthenticationService` passes every result to `LoginAttemptService` (in memory, a `Clock` for tests):
  3 failures in a row block the username for 5 minutes, a success clears the count. The `AuthenticationManager` bean is
  `LoginBlockingAuthenticationManager`, a decorator around the `ProviderManager`: for a blocked username it throws
  `LoginBlockedException` (429 with `Retry-After`) before the account is loaded, so an unknown username is blocked the same way.
  A refused attempt publishes no event and is not counted.
- Registration and login return a JWT (HS256, `sub` = username, `role`, `jti`, `iss` = `gym-crm`, 30 minutes).
  `JwtAuthenticationFilter` loads the account with `AuthenticationService.findAccount(username, role)`: one query per request.
  `findAccount(username)` (trainees, then trainers) is only for the login. A token without a valid role is rejected.
- Services work with an already authenticated user and do not check the password again, except the password change:
  `AbstractProfileService.changePassword(user, oldPassword, newPassword)` checks the old password through the
  `PasswordVerifier` port (the same `AuthenticationManager` as the login, so failures count for the brute-force block).
  `LoginController` calls `AccountService`, which picks the service by role; controllers do not switch on the role.
  A service checks the role (`AuthenticatedUser.requireRole`) and loads the user's own profile.
- Passwords are stored only as BCrypt hashes (the random salt is inside the hash). Services hash passwords
  through the `PasswordHasher` port and must not import Spring Security. `User.password` always holds the hash;
  registration returns the plain generated password separately in `Registered`, once, and the database never holds it.
  A new password longer than 72 bytes is rejected (BCrypt ignores the rest).
- A service test that uses `@InjectMocks` and creates an account or changes a password needs `@Mock PasswordHasher`; one that uses `@InjectMocks AuthenticationService` needs `@Mock LoginAttemptService`; one that changes a password needs `@Mock PasswordVerifier`; `TrainingService` and `TraineeService` tests need `@Mock WorkloadReporter` (and `TraineeService` tests `@Mock TrainingDao`).

## Trainer Workload integration

- Gym CRM and the Trainer Workload service are Eureka clients (`spring-cloud-starter-netflix-eureka-client`, registry at
  `eureka.client.service-url.defaultZone` = `EUREKA_URL`, default `http://localhost:8761/eureka/`, `prefer-ip-address: true`).
  Gym CRM does not call the workload service over HTTP any more.
- `KafkaWorkloadReporter` writes a `ProducerRecord` to `gymcrm.workload.messaging.topic` (`trainer-workload`) through Boot's
  `KafkaTemplate<String, WorkloadMessage>`: key = trainer username (one trainer's records stay in one partition, in order),
  value = `WorkloadMessage` as JSON (`JsonSerializer`, `spring.json.add.type.headers: false`), header `transactionId` from the MDC
  (not sent when the MDC has none).
- Inside a transaction the record is sent after the commit (`TransactionSynchronization.afterCommit`), so a rollback reports nothing.
- The send never throws to the service: a failed future or a thrown `KafkaException` is logged at ERROR; a sent record is
  logged at INFO with partition and offset. The log callback restores the caller's MDC.
- Producer settings in `application.yml`: `acks: all`, `enable.idempotence: true`, `max.block.ms` 3 s (how long a request
  waits for Kafka metadata), `request.timeout.ms` 5 s, `delivery.timeout.ms` 10 s.
- `KafkaConfig` declares the topic (`TopicBuilder`, 3 partitions, `replicas` per profile); `KafkaAdmin` creates it at startup.
  The workload service declares the same topic and its dead-letter topic `trainer-workload-dlt`, and handles invalid records.
- `TrainingService.addTraining` reports `ADD` for the saved training. `TraineeService.delete` loads the trainee's trainings
  from today on (its `Clock`, replaceable in tests), deletes the trainee and reports `DELETE` for each of them; past trainings stay counted.
- Never log the trainer's first and last name; `WorkloadMessage.toString` leaves them out.
- Tests: `KafkaWorkloadReporterTest` mocks `KafkaTemplate` and captures the `ProducerRecord`;
  `KafkaWorkloadReporterIntegrationTest` uses `@EmbeddedKafka` and a plain consumer to read the JSON back.

## Errors

`GlobalExceptionHandler` maps exceptions to an `ApiError` body (`type`, `details`):

| Exception | HTTP status |
| --- | --- |
| `ValidationException`, bean validation failures | 400 |
| Spring Security `AuthenticationException` (wrong password at login or password change) | 401 |
| `ForbiddenOperationException` | 403 |
| `NotFoundException` | 404 |
| `LoginBlockedException` (username blocked after failed password checks) | 429 with `Retry-After` |
| Any other exception | 500 (logged at ERROR) |

Spring's own errors (405, 415 and so on) go through the same handler.
Requests rejected by the security filters never reach Spring MVC: `JsonSecurityErrorHandler` writes the same `ApiError` body for them.

## Persistence

- `AbstractJpaDao` holds the `EntityManager` and the shared username lookup. `AbstractProfileDao` extends it
  for trainees and trainers; `TrainingDaoImpl` extends `AbstractJpaDao` too.
- `TrainingTypeDaoImpl` implements `TrainingTypeDao` directly: training types are a fixed reference table
  filled by the schema script and only read.
- Transactions are declared on the service methods (`@Transactional`, `readOnly = true` for reads).
- A trainer's specialization is set at registration and does not change.

## Logging

- SLF4J with Logback. The pattern includes `[%X{transactionId:-}]`.
- INFO for business events, WARN for rejected operations (failed authentication, validation, forbidden),
  ERROR for unexpected failures, DEBUG for details.
- Never log passwords, tokens or the `Authorization` header. Request and response bodies and the query string
  can hold personal data: they are logged at DEBUG only (INFO has method, path, status and time),
  with `password`, `oldPassword`, `newPassword` and `token` masked.

## Testing

- JUnit 5, Mockito, Spring MockMvc. DAO tests run on in-memory H2 with `@DataJpaTest` (base class `JpaTestBase`).
- Services are tested with plain Mockito. Controllers are tested with `@WebMvcTest` (base class `ControllerTestBase`)
  and mocked services. The base class imports the real security setup: call `givenAccount(username, role, active)`
  and send `bearer(username)` as the `Authorization` header. `SecurityRulesTest` covers the access rules.
  `LoginAttemptService` is a mock there (nobody is blocked); stub `remainingBlock(username)` to test a blocked user.
- Component tests are Cucumber scenarios (BDD) in `src/test/resources/features/component`, one `.feature` file per
  endpoint, tagged with the endpoint (`@trainings`...) and the kind (`@positive`, `@negative`, `@edge-case`, `@security`).
  `GymCrmComponentTest` is the JUnit 5 suite that runs them; `GymCrmCucumberConfiguration` is the only
  `@CucumberContextConfiguration` of the glue package `com.epam.gymcrm.component`: the whole application on H2
  (`cucumber-h2.properties`, training types from `db/test-training-types.sql`) with `@EmbeddedKafka`.
  Shared step state lives in the `@ScenarioScope` bean `GymCrmScenarioState`; hooks empty the database and clear
  the login blocks around every scenario. Requests go through `support/GymCrmApi` (MockMvc).
- Integration tests are Cucumber scenarios in `src/test/resources/features/integration`, glue `com.epam.gymcrm.integration`,
  run by `GymCrmIntegrationIT` only with `-Pintegration` (Failsafe). `IntegrationEnvironment` starts Kafka, MongoDB and
  the Trainer Workload image (built from `../trainer-workload-service/Dockerfile`) with Testcontainers; Gym CRM runs in
  the test JVM. A check of an asynchronous result waits with Awaitility, never `Thread.sleep`.
- A new endpoint gets a `.feature` file with positive, negative and security scenarios.
- Test names state the behavior, for example `getReturnsTheProfileWithTrainers`.
- Every new behavior needs unit tests, including the rejected paths (401, 403, 404, validation).
- Line coverage must stay at 80% or higher (JaCoCo, checked by `mvn clean verify`).

## Conventions

- Code, comments, commit messages and documentation are in English.
- New classes and public methods get Javadoc.
- Prefer constructor injection and immutable records.
- Do not commit secrets, credentials or local settings.
