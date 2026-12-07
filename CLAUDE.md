# Gym CRM System

Backend for a gym: trainees, trainers and their trainings. Java 21, Maven, Spring Boot, Spring Security (JWT), Hibernate (JPA), PostgreSQL.
This file is the technical context for AI assistants. Setup instructions and the API reference are in `README.md`.

## Repository layout

Independent Maven projects in one repository (no parent POM, each is built from its own folder):

- `/` (root): Gym CRM, the main service. Everything below in this file is about it unless a section says otherwise.
- `eureka-server/`: Eureka Discovery Server (`@EnableEurekaServer`, port 8761). No business code; it does not register itself.
  Gym CRM and the Trainer Workload service register in it.
- `trainer-workload-service/`: Trainer Workload service (package `com.epam.gymcrm.workload`). Keeps each trainer's training
  minutes per year and month in memory. Same hexagonal layout as Gym CRM: `domain` (records `TrainerWorkload`, `YearSummary`,
  `MonthSummary`, `ActionType`, exceptions), `application` (`WorkloadService`, the `WorkloadUpdate` command,
  the `TrainerWorkloadRepository` port), `infrastructure` (`InMemoryTrainerWorkloadRepository` on a `ConcurrentHashMap`).
  A change of one trainer goes through `TrainerWorkloadRepository.compute`, so two updates of the same trainer never overwrite each other.
  The minutes of a month never go below zero; a month or year left with zero minutes is removed.
  REST API (`infrastructure.web`): `WorkloadController` under `/api/v1/workloads` (`POST` an added or deleted training, `GET /{username}`,
  `GET /{username}/years/{year}/months/{month}`), DTOs in `dto`, `GlobalExceptionHandler` and `ApiError` in `error` (same JSON errors as Gym CRM,
  never a stack trace), `TransactionIdFilter` and `RestCallLoggingFilter` in `logging`. `TransactionIdFilter` keeps the `X-Transaction-Id`
  sent by Gym CRM, so one operation has the same id in the logs of both services.
  Security (`infrastructure.security`): an OAuth 2.0 resource server. Every API call needs a service token from Gym CRM
  in `Authorization: Bearer`: a JWT signed with HS256 and the shared secret `workload.security.jwt.secret` (`SERVICE_JWT_SECRET`,
  at least 32 bytes, a default only in the `local` profile, which is the default profile), with `iss` = `gym-crm` and
  `aud` = `trainer-workload-service`. Scope `workload.write` may `POST`, `workload.read` may `GET`; `/actuator/health` and `/actuator/info`
  are open. `JsonSecurityErrorHandler` answers 401 and 403 in the `ApiError` format. Controller tests use `jwt()` from
  spring-security-test; `SecurityIntegrationTest` checks real tokens (wrong secret, issuer, audience, expired).
  It is a Eureka client registered as `trainer-workload-service`; the `@SpringBootTest` tests set `eureka.client.enabled=false`.

Spring Cloud versions come from the `spring-cloud-dependencies` BOM. The release train must match the Spring Boot version
(Spring Boot 3.5.x uses Spring Cloud 2025.0.x); never mix versions from different trains.

## Build and test

| Task | Command |
| --- | --- |
| Run all tests | `mvn clean test` |
| Build | `mvn clean package` |
| Run the application | `mvn spring-boot:run` |
| Tests and the 80% coverage check | `mvn clean verify` |
| Run all services in Docker | `docker compose up -d --build` (settings in `.env`, see `.env.example`) |

- Database: PostgreSQL, database `gymcrm`. `src/main/resources/db/schema.sql` creates the tables
  and inserts the training types.
- The database password comes from the `DB_PASSWORD` environment variable. Never put it into a file.
- Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`: it checks the schema and never changes it.
- Tests use in-memory H2. The JaCoCo report is written to `target/site/jacoco` during `mvn test`;
  the 80% line coverage check runs in `mvn verify`.

## Docker

- `compose.yml` runs four containers: `db` (PostgreSQL), `eureka-server`, `trainer-workload-service` and `app` (Gym CRM).
  Each application has its own two-stage `Dockerfile` (Maven build, then a JRE image, non-root user) in its folder and its own
  `.dockerignore`. The root `.dockerignore` excludes `eureka-server/` and `trainer-workload-service/` from the Gym CRM build.
- Settings come from `.env` (template: `.env.example`): `DB_PASSWORD`, `JWT_SECRET`, `SERVICE_JWT_SECRET`. Gym CRM and the
  Trainer Workload service run with the `dev` profile, so none of them has a default value there.
- The services reach Eureka at `EUREKA_URL=http://eureka-server:8761/eureka/` (the Compose service name) and each other by their
  names in Eureka. Never put an IP address or a host of another service into a configuration.
- Every container has a health check; `depends_on` with `condition: service_healthy` starts the database and Eureka first,
  then the Trainer Workload service, then Gym CRM. Only 8080 (Gym CRM) and 8761 (Eureka) are published.

## Configuration

- The application starts from `GymCrmApplication` (`@SpringBootApplication`). Spring Boot auto-configures the web server,
  the data source (HikariCP), JPA and transactions, so there is no hand-written Spring configuration for them.
- `application.yml` holds the settings common to all environments. The database settings are in one file per Spring profile:
  `application-local.yml`, `application-dev.yml`, `application-stg.yml`, `application-prod.yml`.
- `local` is the default profile. Select another one with `--spring.profiles.active=<name>` or `SPRING_PROFILES_ACTIVE`
  (with Maven: `-Dspring-boot.run.profiles=<name>`).
- Every environment has its own database (`gymcrm`, `gymcrm_dev`, `gymcrm_stg`, `gymcrm_prod`) and its own connection pool size.
  Passwords and hosts come from environment variables (`DB_PASSWORD`, `DB_HOST`, `DB_USER`); only `local` has a default password, `dev`, `stg` and `prod` require `DB_PASSWORD`.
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
| `infrastructure.workload` | Client of the Trainer Workload service: `WorkloadClientConfig` (`@LoadBalanced` `RestClient.Builder`, the `workloadRestClient` bean), `WorkloadClientProperties` (`gymcrm.workload.*`), `ServiceTokenIssuer` (service JWTs), `RestWorkloadReporter` (the HTTP call), `ResilientWorkloadReporter` (`@Primary` implementation of `WorkloadReporter`: a decorator with the after-commit send, the circuit breaker and the fallback), `WorkloadTimeouts` (`gymcrm.workload.timeout.*`), `WorkloadRequest` (the body of the workload API) |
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
- `RestWorkloadReporter` posts a `WorkloadRequest` to `gymcrm.workload.base-url` + `/api/v1/workloads`. The base URL is the logical
  name `http://trainer-workload-service`; the `@LoadBalanced` builder resolves it through Eureka. Never configure a host or port of the service.
- Every call gets a new token from `ServiceTokenIssuer`: HS256 with `gymcrm.workload.token.secret` (`SERVICE_JWT_SECRET`, at least 32 bytes,
  a different secret from `JWT_SECRET`; the `local` profile has a default equal to the workload service's), `iss` and `sub` = `gym-crm`,
  `aud` = `gymcrm.workload.token.audience`, scope `workload.write`, lifetime `gymcrm.workload.token.expiration` (5 minutes).
- The transaction id from the MDC goes out in `X-Transaction-Id`; without one the header is not sent.
- The services get `ResilientWorkloadReporter` (`@Primary`), a decorator around `RestWorkloadReporter`:
  inside a transaction it sends after the commit (`TransactionSynchronization.afterCommit`), so a rollback reports nothing;
  the call runs in the Spring Cloud circuit breaker `workload` (Resilience4j, `resilience4j.circuitbreaker.instances.workload`);
  a failed or not permitted call ends in the fallback, a WARN log line, and is never thrown to the service.
  The MDC is copied into the call, so the transaction id survives a thread change.
- Timeouts come from the HTTP client (`SimpleClientHttpRequestFactory`, `gymcrm.workload.timeout.connect` 2 s, `read` 3 s);
  the Resilience4j time limiter and bulkhead are off (`spring.cloud.circuitbreaker.*`), so the call runs on the request's thread.
- `TrainingService.addTraining` reports `ADD` for the saved training. `TraineeService.delete` loads the trainee's trainings
  from today on (its `Clock`, replaceable in tests), deletes the trainee and reports `DELETE` for each of them; past trainings stay counted.
- Tests: `RestWorkloadReporterTest` uses `MockRestServiceServer` bound to a plain `RestClient.Builder` (no Eureka);
  `ServiceTokenIssuerTest` decodes the tokens with the shared secret.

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
- Test names state the behavior, for example `getReturnsTheProfileWithTrainers`.
- Every new behavior needs unit tests, including the rejected paths (401, 403, 404, validation).
- Line coverage must stay at 80% or higher (JaCoCo, checked by `mvn clean verify`).

## Conventions

- Code, comments, commit messages and documentation are in English.
- New classes and public methods get Javadoc.
- Prefer constructor injection and immutable records.
- Do not commit secrets, credentials or local settings.
