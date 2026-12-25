# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

`jv-messenger` is a messenger backend in an early stage: Spring Boot 4.2 (Spring Framework 7, Hibernate ORM 7), Java 21, Maven and PostgreSQL 17. The base package is `io.github.miuxingg.jv_messenger` (with an underscore, because `jv-messenger` is not a valid Java package name). The user writes and discusses in Vietnamese.

## Commands

Use the Maven wrapper. There is no linter or formatter configured.

```bash
docker compose up -d postgres               # local DB on :5432 (needed by spring-boot:run and the tests)
./mvnw spring-boot:run                      # run locally on :8080 (devtools restarts on recompile)
./mvnw -DskipTests package                  # build target/*.jar
./mvnw test                                 # all tests
./mvnw test -Dtest=JvMessengerApplicationTests              # one test class
./mvnw test -Dtest=JvMessengerApplicationTests#contextLoads # one test method
docker compose up --build                   # app (dev image target) + Postgres
DOCKER_TARGET=prod SPRING_PROFILES_ACTIVE=prod docker compose up --build
```

## Architecture

- **Package layout:** feature code lives under `modules/<feature>/` (`auth`, `users`, `health`). Each feature keeps its controller, service, entity and repository together. Cross-cutting web components live under `shared/`, and Spring configuration lives under `config/`.
- **API prefix:** `config/WebMvcConfig` adds the `app.api.prefix` value (`/api/v1`) to every `@RestController` under the `...jv_messenger.modules` package, using `PathMatchConfigurer.addPathPrefix`. So controllers declare only their own path (`@RequestMapping("/auth")`, served at `/api/v1/auth`). A controller outside `modules` gets no prefix, and nothing reports this. Actuator stays at `/actuator/**`, which matters because the prod Docker `HEALTHCHECK` calls `/actuator/health`.
- **Security (stateless JWT):** `config/SecurityConfig` disables CSRF and sessions. It permits `/api/v1/auth/**`, `/api/v1/health` and `/actuator/health/**`, and requires authentication for everything else. These paths are hard-coded, so they must change if `app.api.prefix` changes. `modules/auth/JwtAuthenticationFilter` runs before `UsernamePasswordAuthenticationFilter`. It reads `Authorization: Bearer <token>`, validates the token with `JwtService` (JJWT, HMAC key from `app.jwt.secret`), checks that the user still exists, and then sets the principal to the user id as a `String` (the token subject). An invalid token never throws: the filter leaves the request anonymous, because an exception thrown in a filter bypasses MVC exception handling and breaks public endpoints too.
- **Tokens:** `AuthService` issues a short-lived access JWT (`app.jwt.access-token-ttl`) and an opaque refresh token (`app.jwt.refresh-token-ttl`). Only the SHA-256 hash of the refresh token is stored, in `refresh_token.token_hash`. `POST /auth/refresh` rotates it: it returns a new pair, and the old refresh token stays valid for 30 more seconds so a lost response or a second tab does not end the session. `RefreshTokenCleaner` deletes expired rows hourly. `RegisterRequest` and `LoginRequest` share the same password rules, so an account whose password breaks them cannot sign in. Passwords are hashed with BCrypt.
- **Database and migrations:** Flyway owns the schema. Migrations live in `src/main/resources/db/migration` as `V<n>__<description>.sql`, and `spring.jpa.hibernate.ddl-auto` is `validate`. Every entity change that affects a table needs a new migration file in the same commit. Never edit a migration that has already been applied; add a new version instead. To draft the SQL for a change, run the app with `--spring.flyway.enabled=false --spring.jpa.hibernate.ddl-auto=none --spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=update --spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target=target/migration-draft.sql`. Use `create` instead of `update` to get the full schema. The draft only covers additions (no drops, renames or type changes), so review it before copying it into a migration.
- **Attachments:** files live in a private Cloudflare R2 bucket and only metadata is in the `attachments` table. The flow is `POST /attachments` (PENDING row and presigned PUT to `tmp/`), the client PUTs the file, then `POST /attachments/{id}/complete` verifies it and moves it to `files/`, and `attachmentIds` is sent with the message. `complete` is deliberately not `@Transactional`, and `spring.jpa.open-in-view` is `false`, so no DB connection is held while waiting for R2. Only JPEG, PNG, GIF and WebP, detected from content, are served inline; everything else is forced to download. `AttachmentCleaner` hourly deletes files that are unsent or whose message was deleted. Business code uses `shared/storage/StorageService`, never the S3 client. The app starts without R2 settings, but the attachment APIs then return 503.
- **Realtime (Socket.IO on `app.socket.port`):** a client connects with `auth: { token }` and joins the room `user:<id>`. Services call `ConversationEventPublisher`, and `SocketListener` emits after commit. Events: `message:created|updated|deleted` carry a `MessageResponse` (system messages included). `conversation:created|updated` go to the active members and `conversation:left` only to the user who left; these carry just `{ conversationId }`, because the conversation looks different to each member, so clients refetch it. Clients send only one event, `typing` with `{ conversationId, typing }`; `TypingSocketHandler` relays it to the other active members as `conversation:typing` with `{ conversationId, userId, typing }` and stores nothing. The sender's id comes from `client.get("userId")`, set when the token is checked, never from the payload.
- **Request logging:** `shared/HttpAccessLogFilter` runs once per request at high precedence. It takes `X-Request-Id` from the request or generates a UUID, puts it in the SLF4J MDC under the key `requestId`, echoes it in the response header, and logs method, path, status, duration and client IP (from `X-Forwarded-For` when present). It logs at error for 5xx, warn for 4xx and info otherwise. The MDC is thread-bound, so work moved to other threads (`@Async`, executors) must copy the MDC context.
- **Configuration:** settings are in `src/main/resources/application.yml`. `application.properties` still holds `spring.application.name`, and `.properties` wins over `.yml` for duplicate keys. App-specific settings go under `app.*`, are bound to records such as `config/JwtProperties` with `@ConfigurationProperties`, and are registered by `@ConfigurationPropertiesScan` on the main class. The datasource URL and credentials default to the local Docker Postgres and can be overridden with `SPRING_DATASOURCE_*`. The Docker images set the profiles `dev` and `prod`, but there are no `application-{profile}.yml` files yet.
- **Docker:** the `Dockerfile` has several stages. `builder` caches `~/.m2`. `extractor` splits the jar into Spring Boot layers. `dev` is a JDK image that exposes 8080 and 5005, but JDWP is not wired into `JAVA_OPTS`. `prod` is a non-root JRE Alpine image that uses ZGC and has a healthcheck. `docker-compose.yaml` passes `SPRING_DATASOURCE_*` to the app and makes it wait for Postgres to report healthy.

## Known issues

- `"/error"` is not in the permitted paths. Spring forwards failed requests there, so any 4xx or 5xx (including 404 on an unknown route) is returned as 403. Unauthenticated requests also get 403 instead of 401, because no `authenticationEntryPoint` is configured.
- `RefreshTokenEntity.id` is a `String` (`VARCHAR(255)` in V1), while `RefreshTokenRepository` declares the id type as `UUID`. Changing the field to `UUID` needs a new migration.
- `RegisterRequest` has no Bean Validation constraints, so `@Valid` on the register endpoint checks nothing. `AuthService.register` throws `IllegalArgumentException` for a duplicate username, which becomes a 500 because there is no `@RestControllerAdvice` yet. It also checks duplicates against the lowercased, trimmed username but saves the raw value.
- `JwtAuthenticationFilter` is a `@Component`, so Spring Boot also registers it as a servlet filter. `OncePerRequestFilter` keeps it from running twice.
- `pom.xml` declares both `spring-boot-starter-web` and `spring-boot-starter-webmvc`. In Boot 4 these overlap.
- The controller class name `HeathController` is a typo.
