# Eureka Discovery Server

Service registry of the Gym CRM system. Gym CRM and the Trainer Workload service register here
under their logical names (`spring.application.name`) and look each other up by these names,
so no host names or ports of other services are hard-coded.

- Spring Boot 3.5, Spring Cloud 2025.0 (Netflix Eureka Server)
- Port 8761 (`SERVER_PORT` changes it)
- A single server: it does not register in itself, and self-preservation is off,
  so an instance that stops sending heartbeats is removed from the registry.

## Run

```
mvn spring-boot:run
```

- Dashboard with the registered services: http://localhost:8761
- Health: http://localhost:8761/actuator/health

In Docker it runs as the `eureka-server` container of the root `compose.yml` (see the root `README.md`);
the other containers reach it at `http://eureka-server:8761/eureka/`.

## Test

```
mvn clean test
```
