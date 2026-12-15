# Gym CRM System

Gym CRM built with Spring Boot and Hibernate (JPA) on PostgreSQL.
Manages trainees, trainers and trainings through a REST API.

## Repository layout

Gym CRM is one of three microservices of the system, and each has its own repository:

| Repository | Service | Port |
| --- | --- | --- |
| https://github.com/SamalBaiturina/gym-crm (this one) | Gym CRM, the main service described in this file | 8080 |
| https://github.com/SamalBaiturina/eureka-server | Eureka Discovery Server: the registry where the services find each other by name | 8761 |
| https://github.com/SamalBaiturina/trainer-workload-service | Trainer Workload: each trainer's training minutes per month, stored in MongoDB | 8081 |

Gym CRM reports the added and deleted trainings to the Trainer Workload service through Apache Kafka
(asynchronous messages, see [Trainer Workload integration](#trainer-workload-integration)); both services register in Eureka.
This repository also holds the `compose.yml` that runs the whole system, Kafka and MongoDB included.

## Tech stack

- Java 21, Maven
- Spring Boot 3.5 (Spring Framework 6.2): web (MVC, embedded Tomcat), data JPA, validation, Actuator
- Spring for Apache Kafka: the producer of the workload records
- Spring Security: stateless authentication with JWT (signed with HS256 by the Nimbus JOSE library), BCrypt password hashing
- Jackson (JSON), Hibernate Validator (request validation)
- Hibernate with PostgreSQL, HikariCP connection pool
- SLF4J + Logback, JUnit 5, Mockito, Spring MockMvc, H2 and an embedded Kafka broker (tests only), JaCoCo
- Swagger (OpenAPI) annotations on the controllers

## Architecture

Hexagonal (onion) layout, dependencies point towards the domain model:

- `domain.model` - records (`Trainee`, `Trainer`, `Training`, `TrainingType`, `User`), value objects (`AuthenticatedUser`, `Role`, training search criteria), read models (`TraineeProfile`, `TrainerProfile`) and the `UserProfile` interface shared by trainee and trainer
- `domain.exception` - `ValidationException` (400), `NotFoundException` (404), `ForbiddenOperationException` (403)
- `application.port.out` - DAO interfaces (`ProfileDao` is the part common to the trainee and trainer DAOs), `UsageMetrics`, the port through which the services report business events to be counted, `PasswordHasher`, the port through which the services hash passwords, and `PasswordVerifier`, the port through which the password change checks the old password
- `application.service` - business logic, validation, transactions (`@Transactional`); `AbstractProfileService` holds the account logic shared by trainees and trainers (registration returns a `Registered` result: the profile, which keeps only the password hash, and the generated password); `AccountService` changes the password through the service of the caller's role; `AuthenticationService` finds the account of a username for the security layer and records every password check (log and failure counter); `LoginAttemptService` blocks a username for 5 minutes after 3 failed password checks in a row
- `infrastructure.persistence` - Hibernate DAOs (`AbstractProfileDao` is their common base), JPA entities (`entity` package) and one mapper per entity (`mapper` package)
- `infrastructure.monitoring` - the custom Actuator health indicators and the Micrometer implementation of `UsageMetrics`
- `infrastructure.security` - Spring Security: `SecurityConfig` (the filter chain and the access rules), `JwtService` (issues and checks tokens), `JwtAuthenticationFilter`, `AccountUserDetailsService`, `JsonSecurityErrorHandler` (401 and 403 in JSON), `JwtLogoutHandler` and `RevokedTokenStore` (logout), `CorsConfig` (which web pages may call the API from a browser), `AuthenticationEventListener`, `LoginBlockingAuthenticationManager` (refuses a blocked username before the password check), `PasswordEncoderConfig` (the BCrypt `PasswordEncoder` bean), `SpringPasswordHasher`, the implementation of `PasswordHasher`, and `AuthenticationManagerPasswordVerifier`, the implementation of `PasswordVerifier`
- `infrastructure.web` - the REST layer: `controller`, `dto`, `error` (global exception handler), `logging` (servlet filters, registered as Spring beans)
- `infrastructure.messaging` - the Kafka producer of the workload records: `KafkaWorkloadReporter` (implements the `WorkloadReporter` port), `WorkloadMessage` (the JSON contract with the Trainer Workload service), `KafkaConfig` (declares the topic) and `WorkloadMessagingProperties` (`gymcrm.workload.messaging.*`)

JPA entities are separate classes in the infrastructure layer, so the domain model stays free of persistence annotations.
Ports that change data (`delete`, `updateTrainers`, saving a `Training`) take domain objects instead of ids, so a row loaded by a service is not loaded again by the DAO.
Controllers call the services directly and know nothing about Hibernate.

## Database

Create a database and run the schema:

```sql
CREATE DATABASE gymcrm;
```

then execute `src/main/resources/db/schema.sql` against `gymcrm`.
The other environments use their own databases (`gymcrm_dev`, `gymcrm_stg`, `gymcrm_prod`), see [Environments](#environments).
The script creates the tables and fills the constant `training_type` table
(`1 FITNESS`, `2 YOGA`, `3 ZUMBA`, `4 STRETCHING`, `5 RESISTANCE`).

Connection settings depend on the environment, see [Environments](#environments).
Hibernate runs with `ddl-auto: validate`: it checks the schema but does not change it.

Passwords are stored only as BCrypt hashes; every hash has its own random salt inside it, so the same password gives a different hash each time.
Accounts created before hashing was introduced have a plain-text password and cannot log in: delete the old data
(`docker compose down -v` for Docker, or delete the rows of the `users`, `trainee`, `trainer`, `training` and `trainee_trainer` tables) and register again.

## Run

```
export DB_PASSWORD=your_password
mvn spring-boot:run
```

The `local` profile has a development JWT secret, so `JWT_SECRET` is optional here; every other profile requires it (see Environments).

This starts the `local` profile. The API listens on port 8080 (use `--server.port=9090` to change it).
An executable jar is built with `mvn clean package` and started with `java -jar target/gym-crm-1.0-SNAPSHOT.jar`.

## Docker

All parts of the system run in containers described in `compose.yml`:

| Container | Compose service | What it is | Published port |
| --- | --- | --- | --- |
| `gym-crm-db` | `db` | PostgreSQL 16 with the `gymcrm_dev` database | none |
| `gym-crm-mongo` | `mongo` | MongoDB 8.0 with the `trainer_workload` database of the Trainer Workload service | 27017 (this machine only) |
| `gym-crm-kafka` | `kafka` | Apache Kafka 3.9, one node in KRaft mode (no ZooKeeper) | 9094 (for programs on this machine) |
| `gym-crm-kafka-ui` | `kafka-ui` | Kafka UI: topics, records, consumer groups | 8090 |
| `gym-crm-eureka` | `eureka-server` | Eureka Discovery Server | 8761 (dashboard) |
| `gym-crm-workload` | `trainer-workload-service` | Trainer Workload service | none |
| `gym-crm-app` | `app` | Gym CRM | 8080 |

- Each service has its own `Dockerfile` in its own repository. The images are built in two stages (Maven build, then a JRE image)
  and run as a non-root user.
- Eureka and the Trainer Workload service are built from their own repositories, cloned next to this one:
  `compose.yml` builds them from `../eureka-server` and `../trainer-workload-service`.
- The services find Eureka by its Compose service name (`EUREKA_URL=http://eureka-server:8761/eureka/`) and Kafka by
  `KAFKA_BOOTSTRAP_SERVERS=kafka:9092`. No IP address of another service is configured anywhere.
- Kafka has two listeners: `kafka:9092` for the containers and `localhost:9094` for the services started on this machine
  with `mvn spring-boot:run`. Automatic topic creation is off; the services create the topics with the right number of partitions.
- Every container has a health check on `/actuator/health` (`pg_isready` for PostgreSQL, a ping for MongoDB). The start order follows them
  (`depends_on` with `condition: service_healthy`): the databases, Kafka and Eureka first, then the two services.
  Gym CRM does not wait for the Trainer Workload service: it only writes to Kafka.
- The Trainer Workload service publishes no port. It finds MongoDB by the Compose service name
  (`MONGODB_URI=mongodb://workload:<MONGO_PASSWORD>@mongo:27017/trainer_workload?authSource=admin`); the MongoDB port 27017 is
  published to this machine only (`127.0.0.1`), for a service started with Maven and for a MongoDB client.
- Gym CRM and the Trainer Workload service use the `dev` profile, so every secret must come from the environment.
  No credentials are stored in a `Dockerfile`, in an image or in git.

Requirements: Docker Desktop (or Docker Engine with the Compose plugin).

### Get the code

Clone the three repositories into the same folder:

```
git clone https://github.com/SamalBaiturina/gym-crm.git
git clone https://github.com/SamalBaiturina/eureka-server.git
git clone https://github.com/SamalBaiturina/trainer-workload-service.git
cd gym-crm
```

The result is `gym-crm/`, `eureka-server/` and `trainer-workload-service/` side by side. The commands below run in `gym-crm/`.

### Configure

```
cp .env.example .env
```

Open `.env` and set:

- `DB_PASSWORD`: the password of the database user `postgres`.
- `JWT_SECRET`: signs the users' tokens.
- `MONGO_PASSWORD`: the password of the MongoDB user `workload`; it is part of a connection URL, so use only letters and digits.
- `SERVICE_JWT_SECRET`: protects the read-only REST API of the Trainer Workload service; it must differ from `JWT_SECRET`.

Both secrets must be at least 32 characters long; generate a random one with:

```
openssl rand -base64 48
```

The `.env` file is listed in `.gitignore` and is never committed.

### Build and run

```
docker compose up -d --build
```

On the first start PostgreSQL creates the `gymcrm_dev` database and runs `src/main/resources/db/schema.sql`.
The containers start one after another as their dependencies become healthy, so allow about two minutes.

### Verify

```
docker compose ps
curl localhost:8080/actuator/health
```

All containers must be `running`, and those with a health check `healthy`. The Eureka dashboard at http://localhost:8761 lists `GYM-CRM` and
`TRAINER-WORKLOAD-SERVICE`. Kafka UI at http://localhost:8090 shows the topics `trainer-workload` and
`trainer-workload-dlt` (3 partitions each) and the consumer group `trainer-workload-service`.

Register a trainer and a trainee and add a training, then check that the Trainer Workload service received it:

```
TRAINER=$(curl -s -X POST localhost:8080/trainers -H "Content-Type: application/json" \
  -d '{"firstName":"Lena","lastName":"Orlova","specializationId":2}')
TRAINER_USERNAME=$(echo "$TRAINER" | sed 's/.*"username":"\([^"]*\)".*/\1/')
TRAINEE=$(curl -s -X POST localhost:8080/trainees -H "Content-Type: application/json" \
  -d '{"firstName":"Max","lastName":"Kim","dateOfBirth":"2000-01-01","address":"Astana"}')
TRAINEE_USERNAME=$(echo "$TRAINEE" | sed 's/.*"username":"\([^"]*\)".*/\1/')
TOKEN=$(echo "$TRAINEE" | sed 's/.*"token":"\([^"]*\)".*/\1/')

curl -i -H "Authorization: Bearer $TOKEN" -X POST localhost:8080/trainings \
  -H "Content-Type: application/json" -H "X-Transaction-Id: docker-add-1" \
  -d "{\"traineeUsername\":\"$TRAINEE_USERNAME\",\"trainerUsername\":\"$TRAINER_USERNAME\",\"trainingName\":\"Yoga\",\"trainingDate\":\"2027-01-15\",\"trainingDuration\":60}"

docker logs gym-crm-workload | grep docker-add-1
```

The log line `[docker-add-1] ... ADD 60 min for trainer ...` shows that the training reached the workload service
through Kafka with the same transaction id. In Kafka UI the record is in the topic `trainer-workload`.

The services do not depend on each other: stop the workload service, add a training (still `200`), start the service again,
and it reads the record that waited in the topic:

```
docker compose stop trainer-workload-service
curl -i -H "Authorization: Bearer $TOKEN" -X POST localhost:8080/trainings \
  -H "Content-Type: application/json" -H "X-Transaction-Id: docker-add-2" \
  -d "{\"traineeUsername\":\"$TRAINEE_USERNAME\",\"trainerUsername\":\"$TRAINER_USERNAME\",\"trainingName\":\"Run\",\"trainingDate\":\"2027-01-16\",\"trainingDuration\":30}"
docker compose start trainer-workload-service
sleep 60
docker logs gym-crm-workload | grep docker-add-2
```

An invalid record goes to the dead-letter topic. Write one without `trainerFirstName` straight into Kafka:

```
docker exec -i gym-crm-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 \
  --topic trainer-workload --property parse.key=true --property key.separator='|' <<'RECORD'
bad.trainer|{"trainerUsername":"bad.trainer","trainerLastName":"X","isActive":true,"trainingDate":"2027-01-15","trainingDuration":60,"actionType":"ADD"}
RECORD
docker logs gym-crm-workload | grep "moved to trainer-workload-dlt"
```

The record is in the topic `trainer-workload-dlt` in Kafka UI, with the header `dlt-reason`
(`trainerFirstName: must not be blank`).

The workload service keeps its data in MongoDB. Look at the document of a trainer and at the indexes (the password is taken
from the container's own environment, so you do not type it):

```
docker exec gym-crm-mongo sh -c 'mongosh --quiet -u workload -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin trainer_workload --eval "db.trainer_workloads.find().toArray()"'
docker exec gym-crm-mongo sh -c 'mongosh --quiet -u workload -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin trainer_workload --eval "db.trainer_workloads.getIndexes()"'
```

The first command shows one document per trainer with `years` and `months`, the second the index `first_name_last_name_idx`
on `firstName` and `lastName`. The data survives a restart of the service:

```
docker compose restart trainer-workload-service
docker exec gym-crm-mongo sh -c 'mongosh --quiet -u workload -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin trainer_workload --eval "db.trainer_workloads.countDocuments()"'
```

### Logs and shell

```
docker logs gym-crm-app            # add -f to follow; gym-crm-workload, gym-crm-kafka, gym-crm-eureka, gym-crm-db likewise
docker compose logs
docker exec -it gym-crm-app sh
```

The applications write their logs to standard output.

### Stop and restart

```
docker compose stop app            # stop only Gym CRM
docker compose start app           # start it again, it reconnects to the database and to Eureka
docker compose down                # remove the containers, the data stays in the pgdata and mongodata volumes
docker compose down -v             # also delete the data of both databases
```

Kafka keeps its records inside its container, so `docker compose down` deletes them; `stop` and `start` keep them.

The Trainer Workload service keeps its data in MongoDB (the `mongodata` volume), so its minutes survive a restart of its container
and `docker compose down`; only `docker compose down -v` deletes them.

## Environments

The application has four Spring profiles: `local`, `dev`, `stg` and `prod`. Each one has its own file with the database
settings in `src/main/resources` (`application-local.yml`, `application-dev.yml`, `application-stg.yml`, `application-prod.yml`);
`application.yml` holds the settings common to all of them. Without an active profile, `local` is used.

| Profile | Database | Host | User | Password | Connection pool |
|---------|----------|------|------|----------|-----------------|
| `local` | `gymcrm` | `localhost` | `postgres` | `DB_PASSWORD`, default `postgres` | 5 |
| `dev` | `gymcrm_dev` | `DB_HOST`, default `localhost` | `DB_USER`, default `postgres` | `DB_PASSWORD`, required | 5 |
| `stg` | `gymcrm_stg` | `DB_HOST`, default `localhost` | `DB_USER`, default `postgres` | `DB_PASSWORD`, required | 10 |
| `prod` | `gymcrm_prod` | `DB_HOST`, default `localhost` | `DB_USER`, default `postgres` | `DB_PASSWORD`, required | 20 |

Create the database of the environment and run the schema script against it (see Database).
The JWT secret comes from `JWT_SECRET` (at least 32 bytes). Only `local` has a default secret, meant for development;
`dev`, `stg` and `prod` do not start without it.
The web pages allowed to call the API from a browser come from `CORS_ALLOWED_ORIGINS` (comma-separated, see CORS);
the default is `http://localhost:3000`, a front end running locally.
Passwords are read from environment variables and are never committed. Only `local` has a default password;
`dev`, `stg` and `prod` have none: set `DB_PASSWORD`, otherwise the database rejects the connection and the application
does not start, so a misconfigured deployment fails at once.

Kafka is set per profile too:

| Profile | Kafka (`spring.kafka.bootstrap-servers`) | Topic replicas |
|---------|------------------------------------------|----------------|
| `local` | `localhost:9094` | 1 |
| `dev` | `KAFKA_BOOTSTRAP_SERVERS`, default `localhost:9094` | 1 |
| `stg` | `KAFKA_BOOTSTRAP_SERVERS`, required | `KAFKA_TOPIC_REPLICAS`, default 3 |
| `prod` | `KAFKA_BOOTSTRAP_SERVERS`, required | `KAFKA_TOPIC_REPLICAS`, default 3 |

Select a profile in one of three ways (set `DB_PASSWORD` first for `dev`, `stg` and `prod`):

```
mvn spring-boot:run -Dspring-boot.run.profiles=dev
java -jar target/gym-crm-1.0-SNAPSHOT.jar --spring.profiles.active=dev
SPRING_PROFILES_ACTIVE=dev java -jar target/gym-crm-1.0-SNAPSHOT.jar
```

The active profile is written at the start of the log: `The following 1 profile is active: "dev"`.

## Monitoring

Spring Boot Actuator exposes three endpoints on the application port (all other Actuator endpoints are closed):

| Endpoint | What it shows |
|----------|---------------|
| `GET /actuator/health` | Overall status and the status of every check |
| `GET /actuator/info` | Application name and description |
| `GET /actuator/prometheus` | Metrics in the Prometheus format |

The probes `/actuator/health/liveness` and `/actuator/health/readiness` are available too.

Besides the standard checks (database, disk space), the application has two health indicators of its own:

- `trainingTypes`: `UP` if the training types table is filled (trainers cannot be registered without it), `DOWN` if it is empty or cannot be read. Detail: `count`.
- `connectionPool`: state of the HikariCP connection pool. `DOWN` when all connections are busy and callers wait for one. Details: `active`, `idle`, `total`, `max`, `waiting`.

The application also counts three business events. They are custom Prometheus metrics (counters) and appear in `/actuator/prometheus`:

| Metric | What it counts |
|--------|----------------|
| `gymcrm_registrations_total{role="trainee"}` and `{role="trainer"}` | Created accounts, one series per role |
| `gymcrm_trainings_added_total` | Trainings saved |
| `gymcrm_auth_failures_total` | Failed password checks (login and password change) with an unknown username or a wrong password |

A counter starts at 0 when the application starts and grows until the next restart.

The Actuator endpoints do not need a token and are not written to the REST call log.
In a real deployment they must be closed from outside (a separate management port or a firewall).

## Trainer Workload integration

Gym CRM reports every added or deleted training to the Trainer Workload service (https://github.com/SamalBaiturina/trainer-workload-service),
which counts each trainer's training minutes per month. The report is a record in the Apache Kafka topic `trainer-workload`:
Gym CRM writes it and goes on, the workload service reads it when it can (asynchronous communication).

- `POST /trainings` reports the new training (`ADD`).
- `DELETE /trainees/{username}` deletes the trainee's trainings by cascade and reports the ones that have not taken place
  yet, today or later (`DELETE`): their minutes leave the trainers' workload. Past trainings stay counted, the trainers did work them.
- The record is sent after the database transaction commits, so a rolled-back change is never reported.

The record:

- key: the trainer's username. Records with the same key go to the same partition and are read in order, so the trainings
  of one trainer are applied in the order they happened;
- value: JSON text (`WorkloadMessage`), without Java type headers, so the consumer does not depend on Gym CRM's classes:

  ```json
  {"trainerUsername":"ivan.petrov","trainerFirstName":"Ivan","trainerLastName":"Petrov","isActive":true,
   "trainingDate":"2027-01-15","trainingDuration":60,"actionType":"ADD"}
  ```

- header `transactionId`: the transaction id of the current request, so one operation has the same id in the logs of both services.

The producer (`KafkaWorkloadReporter`, `spring.kafka.producer.*`):

- `acks=all` and idempotence on: the broker confirms the record only when it is stored, and a resend never makes a duplicate;
- the topic is created at startup with 3 partitions (`gymcrm.workload.messaging.*`); the workload service declares the same topic;
- when Kafka is down, the user's request still succeeds (the training is saved, the trainee is deleted): the send waits
  at most 3 seconds for Kafka (`max.block.ms`), gives up after 10 seconds (`delivery.timeout.ms`), and the failure is logged
  at ERROR with the training it was about; only that workload report is lost;
- a sent record is logged at INFO with its partition and offset.

The workload service validates every record; an invalid one (a missing field, an unknown action, broken JSON) goes to the
dead-letter topic `trainer-workload-dlt`, see its README.

Start the services locally: Kafka and MongoDB (`docker compose up -d kafka mongo`), the Eureka server, the Trainer Workload service
(it needs `MONGODB_URI` with the password from `.env`, see its README) and Gym CRM
(`mvn spring-boot:run` in the folder of each repository), or all of them at once with Docker, see [Docker](#docker).
The Eureka dashboard at http://localhost:8761 shows `GYM-CRM` and `TRAINER-WORKLOAD-SERVICE` once they have registered (up to 30 seconds).

## REST API

### Authentication

The API uses JSON Web Tokens (JWT). Registration and login return a token; every other call sends it in the header:

```
Authorization: Bearer <token>
```

- Public endpoints (no token): `POST /trainees`, `POST /trainers`, `POST /login` and the Actuator endpoints.
- A token is valid for 30 minutes. It is signed by the application (HS256), so it cannot be changed or forged,
  but its content is only encoded, not encrypted: it carries the username, the role and the times, nothing secret.
- On every request the account is loaded again (so a deactivation takes effect at once) with one query: the role in the token says
  whether to look in the trainees or the trainers. Only the login, which knows just the username, may look in both.
- No token, an invalid or expired token, or a token of a deleted account: `401` with `WWW-Authenticate: Bearer`.
- Login with an unknown username or a wrong password: `401` with the same message, so the response does not reveal which usernames exist.
- Brute-force protection: after 3 failed password checks in a row (login or password change) the username is blocked for 5 minutes.
  Every login and password change of it gets `429` with a `Retry-After` header (seconds), even with the right password.
  An unknown username is blocked the same way, so the answer does not reveal which usernames exist. A successful check clears the count.
  The counts are kept in memory: they are lost on a restart and are not shared between several instances.
- A deactivated user can log in, but gets `403` on every endpoint except `PATCH .../active`, so he can switch himself back on.
- The user can work only with his own data: for `/trainees/{username}` and `/trainers/{username}` the username in the path must be the one from the token, otherwise `403`.
  A training can be added only by its trainee or its trainer.
- The application keeps no session: every request is checked by its token alone.
- Logout: `POST /logout` with the token answers `204` and revokes that token: from then on it gets `401`, although it has not expired.
  The application remembers only the id (`jti`) of a revoked token, and only until the token would expire anyway.
  Other tokens of the same user (for example on another device) keep working. Without a valid token the logout answers `401`.
  Revoked tokens are kept in memory: after a restart they are accepted again until they expire (at most 30 minutes).

### CORS

A browser lets a web page call an API on another origin (scheme, host and port) only if the API allows it.
The allowed origins are set in `gymcrm.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`, default `http://localhost:3000`).

- Allowed methods: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`; allowed request headers: `Authorization`, `Content-Type`, `X-Transaction-Id`.
- The page may read the response headers `X-Transaction-Id`, `Retry-After` and `WWW-Authenticate`.
- No cookies are used (the token travels in the `Authorization` header), so credentials are not allowed.
- The browser's preflight request (`OPTIONS`) is answered before authentication, so it needs no token;
  the answer is cached by the browser for an hour. A preflight from another origin gets `403`.
- Error responses (401, 403, 429) carry the CORS headers too, so the page can read them.

### Endpoints

| # | Method and path | What it does | Auth |
|---|-----------------|--------------|------|
| 1 | `POST /trainees` | Register a trainee, returns `{username, password, token}` | no |
| 2 | `POST /trainers` | Register a trainer (`specializationId` is a training type id), returns `{username, password, token}` | no |
| 3 | `POST /login` | Log in, body `{"username": "...", "password": "..."}`, returns `{token}` | no |
| 4 | `PUT /login` | Change the password, body `{"oldPassword": "...", "newPassword": "..."}` | yes |
| 5 | `POST /logout` | Log out: the token of the request stops working, `204` | yes |
| 6 | `GET /trainees/{username}` | Trainee profile with his trainers | yes |
| 7 | `PUT /trainees/{username}` | Update the trainee profile | yes |
| 8 | `DELETE /trainees/{username}` | Delete the trainee (hard delete, his trainings are deleted too) | yes |
| 9 | `GET /trainers/{username}` | Trainer profile with his trainees | yes |
| 10 | `PUT /trainers/{username}` | Update the trainer profile (the specialization is not changed) | yes |
| 11 | `GET /trainees/{username}/not-assigned-trainers` | Active trainers that are not assigned to the trainee | yes |
| 12 | `PUT /trainees/{username}/trainers` | Replace the trainee's trainers, body `{"trainers": [{"username": "..."}]}` | yes |
| 13 | `GET /trainees/{username}/trainings` | Trainee's trainings, filters: `periodFrom`, `periodTo` (`yyyy-MM-dd`), `trainerName`, `trainingType` | yes |
| 14 | `GET /trainers/{username}/trainings` | Trainer's trainings, filters: `periodFrom`, `periodTo`, `traineeName` | yes |
| 15 | `POST /trainings` | Add a training | yes |
| 16 | `PATCH /trainees/{username}/active` | Switch the trainee's active flag on every call, body `{"isActive": true}` (required) | yes |
| 17 | `PATCH /trainers/{username}/active` | Switch the trainer's active flag on every call, body `{"isActive": true}` (required) | yes |
| 18 | `GET /training-types` | All training types | yes |

Notes:

- The username and the password are generated on registration (`First.Last`, with a serial number if taken; 10 random characters). The password is returned only once: the database keeps only its BCrypt hash, so it cannot be shown again.
- A new password may be at most 72 bytes long, because BCrypt uses only the first 72 bytes.
- `PATCH .../active` switches the flag to the opposite value on every call (it is not idempotent, as the task requires). The `isActive` field is required in the body, but the result does not depend on it.
- A training type is sent as an id when a trainer is registered and returned as `{"id": 2, "name": "YOGA"}`.
  The type of a new training is the specialization of its trainer.
- The name filters match the first name only. All filters are optional.
- "Not assigned trainers" are only active trainers.
- Registration returns `200` with the credentials and a token.
- Training types are available only with a token, so register a trainee first, then ask `GET /training-types` for the ids.

### Examples

```bash
# register a trainee, the response has the generated username and password and a token
curl -X POST localhost:8080/trainees -H "Content-Type: application/json" \
  -d '{"firstName":"John","lastName":"Smith","dateOfBirth":"2000-01-01","address":"Astana"}'

# register a trainer with the YOGA specialization (id 2)
curl -X POST localhost:8080/trainers -H "Content-Type: application/json" \
  -d '{"firstName":"Anna","lastName":"Brown","specializationId":2}'

# log in, the response is {"token": "..."}; keep the token in a shell variable
TOKEN=$(curl -s -X POST localhost:8080/login -H "Content-Type: application/json" \
  -d '{"username":"John.Smith","password":"PASSWORD"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')

# profile of the trainee
curl -H "Authorization: Bearer $TOKEN" localhost:8080/trainees/John.Smith

# assign trainers
curl -H "Authorization: Bearer $TOKEN" -X PUT localhost:8080/trainees/John.Smith/trainers \
  -H "Content-Type: application/json" -d '{"trainers":[{"username":"Anna.Brown"}]}'

# add a training
curl -H "Authorization: Bearer $TOKEN" -X POST localhost:8080/trainings -H "Content-Type: application/json" \
  -d '{"traineeUsername":"John.Smith","trainerUsername":"Anna.Brown","trainingName":"Morning yoga","trainingDate":"2026-11-01","trainingDuration":60}'

# trainings of the trainee in a period
curl -H "Authorization: Bearer $TOKEN" "localhost:8080/trainees/John.Smith/trainings?periodFrom=2026-01-01&trainingType=YOGA"

# change the password
curl -H "Authorization: Bearer $TOKEN" -X PUT localhost:8080/login -H "Content-Type: application/json" \
  -d '{"oldPassword":"PASSWORD","newPassword":"NEW_PASSWORD"}'

# log out; the same token now gets 401
curl -H "Authorization: Bearer $TOKEN" -X POST localhost:8080/logout
```

### Errors

Every error has the same JSON body and never contains a stack trace:

```json
{"type": "VALIDATION_ERROR", "details": ["firstName must not be blank"]}
```

| Status | `type` | When |
|--------|--------|------|
| 400 | `VALIDATION_ERROR` | invalid body, parameter or business rule (for example an unknown training type id) |
| 400 | `MALFORMED_REQUEST` | the body is missing or is not valid JSON |
| 401 | `UNAUTHORIZED` | no valid token, or a wrong username or password at login or password change |
| 403 | `FORBIDDEN` | the path username is not the caller's, the account is deactivated, or the caller may not add this training |
| 404 | `NOT_FOUND` | the trainee, trainer or training type does not exist |
| 429 | `TOO_MANY_ATTEMPTS` | the username is blocked for 5 minutes after 3 failed password checks; `Retry-After` gives the seconds left |
| 500 | `INTERNAL_ERROR` | unexpected error (the details are only in the server log) |

Other errors of Spring MVC (wrong method `405`, wrong content type `415`) and the 401 and 403 answers of Spring Security use the same body.

### API documentation

The controllers are annotated with Swagger (OpenAPI) annotations: a tag per controller and a summary, description and possible responses per endpoint.

## Logging

- Every request gets a transaction id. It is taken from the `X-Transaction-Id` header if the caller sent a valid one (up to 64 characters: letters, digits, `.`, `_`, `-`), otherwise a UUID is generated. The id is written in every log line of the request (the square brackets in the log pattern) and is returned in the `X-Transaction-Id` response header.
- Every REST call is logged in one line: method, path, status and time. The level depends on the status: INFO below 400, WARN for 4xx, ERROR for 5xx.
- The query string and the request and response bodies (the error message for a failed call) can hold personal data, so they are logged in a second line at DEBUG only. Production logs at INFO do not contain them.
- Passwords and tokens (`password`, `oldPassword`, `newPassword`, `token`) are masked as `***`, headers are never logged (so `Authorization` is never in the log), long bodies are cut after 1000 characters.
  A request rejected before its body was read (for example 401) has no body in the DEBUG line.
- The application logs at INFO by default; DEBUG for `com.epam.gymcrm` is switched on in tests (`src/test/resources/logback-test.xml`) and can be switched on for a run with `--logging.level.com.epam.gymcrm=DEBUG`.
- Failures in the services and DAOs (validation, entity not found) are logged as WARN with the username or id before the exception is thrown.
- Every password check is logged: INFO when it passes, WARN with the username when it fails. Blocking a username and every refused attempt of a blocked username are logged as WARN. A rejected token and a denied access are logged as WARN; the token itself is never logged.
- Calls to `/actuator/**` are not logged: health checks and metric scrapes come every few seconds.

## Tests

```
mvn clean test
```

There are three levels of tests:

| Level | What runs | Where | Command |
| --- | --- | --- | --- |
| Unit | one class, the rest mocked | `src/test/java/com/epam/gymcrm/{application,domain,infrastructure}` | `mvn test` |
| Component | the whole Gym CRM on H2 and an embedded Kafka broker, BDD scenarios in Cucumber | `features/component`, steps in `com.epam.gymcrm.component` | `mvn test` |
| Integration | Gym CRM with the real Trainer Workload service, Kafka and MongoDB in Docker (Testcontainers), Cucumber | `features/integration`, steps in `com.epam.gymcrm.integration` | `mvn verify -Pintegration` |

### Component tests (Cucumber)

The scenarios are written in Gherkin (Given / When / Then) in `src/test/resources/features/component`, one file per endpoint.
`GymCrmComponentTest` runs them as a JUnit 5 suite, so `mvn test` and `mvn verify` run them with the unit tests and JaCoCo
counts their coverage. The whole application runs: the filters, the security chain with real tokens, the controllers,
the services, Hibernate on in-memory H2 and the Kafka producer on an embedded broker. A scenario registers its users
through the API, calls the API as a guest or as a logged-in user, and checks the response and the records sent to the
workload topic. Before every scenario the database is emptied, so the scenarios do not depend on each other.

Every feature file has a tag for its endpoint, every scenario a tag for its kind:

| Tag | Endpoint |
| --- | --- |
| `@registration` | `POST /trainees`, `POST /trainers` |
| `@login` | `POST /login`, `PUT /login`, `POST /logout` |
| `@trainee-profile` | `GET`, `PUT`, `DELETE /trainees/{username}`, `PATCH /trainees/{username}/active` |
| `@trainee-trainers` | `GET /trainees/{username}/not-assigned-trainers`, `PUT /trainees/{username}/trainers` |
| `@trainer-profile` | `GET`, `PUT /trainers/{username}`, `PATCH /trainers/{username}/active` |
| `@trainings` | `POST /trainings`, `GET /trainees/{username}/trainings`, `GET /trainers/{username}/trainings` |
| `@training-types` | `GET /training-types` |
| `@positive`, `@negative`, `@edge-case` | the kind of scenario |
| `@security` | login, tokens and access rules (401, 403, 429) |

```
mvn test -Dtest=GymCrmComponentTest                                          # all component scenarios
mvn test -Dtest=GymCrmComponentTest -Dcucumber.filter.tags="@trainings"      # one endpoint
mvn test -Dtest=GymCrmComponentTest -Dcucumber.filter.tags="@security"       # login and access rules
mvn test -Dtest=GymCrmComponentTest -Dcucumber.filter.tags="@trainings and @negative"
```

The report is written to `target/cucumber/gym-crm-component.html`.

### Integration tests (Cucumber + Testcontainers)

The scenarios in `src/test/resources/features/integration` check that the two services work together: a training added
through Gym CRM's REST API travels through Kafka to the Trainer Workload service and shows up in its REST API; a training
that Gym CRM rejects never arrives; deleting a trainee takes the minutes away. Gym CRM runs inside the test (on H2);
Kafka, MongoDB and the Trainer Workload service run in Docker. The workload image is built from the Dockerfile of the
`trainer-workload-service` repository, which must be cloned next to this one (or give its folder with
`-Dworkload.project.dir=...`). The first run builds the image and takes a few minutes.

They need a running Docker, so they run only with the `integration` Maven profile (Failsafe plugin, class `GymCrmIntegrationIT`):

```
mvn verify -Pintegration                                                     # all tests, then the integration scenarios
mvn -Pintegration test-compile failsafe:integration-test failsafe:verify     # only the integration scenarios
mvn -Pintegration test-compile failsafe:integration-test failsafe:verify -Dcucumber.filter.tags="@negative"
```

The report is written to `target/cucumber/gym-crm-integration.html`.

### Unit tests

- Service tests use Mockito mocks.
- Controller tests use `@WebMvcTest`: the real controllers, the Spring Security chain with real tokens, the filters and the exception handler, with mocked services.
- `SecurityRulesTest` checks the access rules: no token, a broken, foreign or expired token, another user's data, a deactivated account.
- `CorsTest` checks the preflight from an allowed and from a foreign origin and the CORS headers on normal and error responses.
- `LogoutTest` checks that a logged-out token gets `401`, while another token of the same user still works.
- `LoginAttemptServiceTest` checks the brute-force rules with a test clock: the block after the third failure, its end after 5 minutes, the reset after a success.
- `JwtServiceTest` checks that tokens carry the username and that changed, foreign and expired tokens are rejected.
- DAO tests use `@DataJpaTest` on in-memory H2.
- `QueryCountTest` uses Hibernate statistics to check that the training lists run one query each (no N+1)
  and that saving a training or changing trainers does not load the trainee and trainers again.
- `ServiceLoggingTest` checks that failures are logged as warnings with the username; the logging filters have their own tests.
- `ApiDocumentationTest` checks that every controller and endpoint has its OpenAPI description.
- `EnvironmentProfilesTest` checks that every profile points to its own database and its own Kafka.
- `KafkaWorkloadReporterTest` checks the record (topic, key, value, header), the send after commit, nothing on rollback and
  the logs of a sent and of a failed record; `KafkaWorkloadReporterIntegrationTest` sends to an embedded Kafka broker
  (`@EmbeddedKafka`) and reads the JSON back, so no running Kafka is needed.
- The health indicators are unit tested with Mockito; `MicrometerUsageMetricsTest` checks the counters on an in-memory registry and `UsageMetricsReportingTest` checks that the services report the events (and only successful ones).
- `mvn clean verify` runs the tests and fails if line coverage drops below 80%.
- JaCoCo report: `target/site/jacoco/index.html`.
