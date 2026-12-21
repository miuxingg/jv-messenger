# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

`jv-messenger` is a messenger backend in an early stage: Spring Boot 4.2 (Spring Framework 7), Java 21, Maven. The base package is `io.github.miuxingg.jv_messenger` (with an underscore, because `jv-messenger` is not a valid Java package name). The user writes and discusses in Vietnamese.

## Commands

Use the Maven wrapper. There is no linter or formatter configured.

```bash
./mvnw spring-boot:run                      # run locally on :8080 (devtools restarts on recompile)
./mvnw -DskipTests package                  # build target/*.jar
./mvnw test                                 # all tests
./mvnw test -Dtest=JvMessengerApplicationTests              # one test class
./mvnw test -Dtest=JvMessengerApplicationTests#contextLoads # one test method
docker compose up --build                   # app (dev image target) + Postgres 17
DOCKER_TARGET=prod SPRING_PROFILES_ACTIVE=prod docker compose up --build
```

## Architecture

- **Package layout:** feature code lives under `modules/<feature>/` (for example `modules/health`). Cross-cutting web components live under `shared/`, and Spring configuration lives under `config/`.
- **API prefix:** `config/WebMvcConfig` adds the `app.api.prefix` value (`/api/v1`) to every `@RestController` under the `...jv_messenger.modules` package, using `PathMatchConfigurer.addPathPrefix`. So controllers declare only their own path (`@RequestMapping("/health")`, served at `/api/v1/health`). A controller outside `modules` gets no prefix, and nothing reports this. Actuator stays at `/actuator/**`, which matters because the prod Docker `HEALTHCHECK` calls `/actuator/health`.
- **Request logging:** `shared/HttpAccessLogFilter` runs once per request at high precedence. It takes `X-Request-Id` from the request or generates a UUID, puts it in the SLF4J MDC under the key `requestId`, echoes it in the response header, and logs method, path, status, duration and client IP (from `X-Forwarded-For` when present). It logs at error for 5xx, warn for 4xx and info otherwise. The MDC is thread-bound, so work moved to other threads (`@Async`, executors) must copy the MDC context.
- **Configuration:** settings are in `src/main/resources/application.yml`. `application.properties` still holds `spring.application.name`, and `.properties` wins over `.yml` for duplicate keys. App-specific settings go under `app.*` (`app.api.prefix`, `app.jwt.secret`, `app.jwt.access-token-ttl`, `app.jwt.refresh-token-ttl`), not under `server.*`. The Docker images set the profiles `dev` and `prod`, but there are no `application-{profile}.yml` files yet.
- **Docker:** the `Dockerfile` has several stages. `builder` caches `~/.m2`. `extractor` splits the jar into Spring Boot layers. `dev` is a JDK image that exposes 8080 and 5005, but JDWP is not wired into `JAVA_OPTS`. `prod` is a non-root JRE Alpine image that uses ZGC and has a healthcheck. `docker-compose.yaml` passes `SPRING_DATASOURCE_*` to the app and makes it wait for Postgres to report healthy.

## Current state (work in progress)

- `spring-boot-starter-data-jpa` is enabled, but there is no PostgreSQL driver in `pom.xml` and no `spring.datasource` config outside docker-compose. Startup fails until both are added.
- `spring-boot-starter-security` and JJWT 0.12.6 have been added, but there is no `SecurityFilterChain` yet. Spring Security's defaults (HTTP Basic with a generated password) therefore protect every endpoint, including `/api/v1/health`.
- `pom.xml` declares both `spring-boot-starter-web` and `spring-boot-starter-webmvc`. In Boot 4 these overlap.
- The controller class name `HeathController` is a typo.
