# syntax=docker/dockerfile:1.7

# --- Stage 1: Build JAR (cache Maven dependencies) ---
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -DskipTests package

# --- Stage 2: Extract Spring Boot layered JAR ---
FROM eclipse-temurin:21-jre AS extractor
WORKDIR /extract
COPY --from=builder /workspace/target/*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# --- Stage 3: Dev image (có JDK/tooling gọn hơn, dễ debug/JDWP) ---
FROM eclipse-temurin:21-jdk AS dev
WORKDIR /app

ENV SPRING_PROFILES_ACTIVE=dev
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"

COPY --from=builder /workspace/target/*.jar /app/app.jar
EXPOSE 8080 5005

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

# --- Stage 4: Prod image (nhẹ, layered, non-root, healthcheck) ---
FROM eclipse-temurin:21-jre-alpine AS prod
WORKDIR /app

ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_TOOL_OPTIONS="-XX:+UseZGC -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

RUN addgroup -S spring && adduser -S spring -G spring

COPY --from=extractor /extract/extracted/dependencies/ ./
COPY --from=extractor /extract/extracted/spring-boot-loader/ ./
COPY --from=extractor /extract/extracted/snapshot-dependencies/ ./
COPY --from=extractor /extract/extracted/application/ ./

USER spring:spring
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=25s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
