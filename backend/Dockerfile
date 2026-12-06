# syntax=docker/dockerfile:1
#
# Steuernator3000 – Backend-Image (Spring Boot)
#
# Build-Kontext ist das Repo-Root, weil der Build alle Gradle-Module
# (pap-codegen, tax-engine, payroll-core) und api/openapi.yaml benötigt:
#
#   docker build -f backend/Dockerfile -t steuernator3000-backend .
#
# Voraussetzung im backend-Modul: spring-boot-starter-actuator (Healthcheck).

# ---------------------------------------------------------------------------
# Stage 1: Build mit Gradle 8.14.3 / JDK 21
# ---------------------------------------------------------------------------
FROM gradle:8.14.3-jdk21 AS build
WORKDIR /workspace

# Gradle-Konfiguration zuerst kopieren, damit der Dependency-Layer gecacht wird
COPY settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle/libs.versions.toml gradle/libs.versions.toml
COPY pap-codegen/build.gradle.kts pap-codegen/
COPY tax-engine/build.gradle.kts tax-engine/
COPY payroll-core/build.gradle.kts payroll-core/
COPY backend/build.gradle.kts backend/
RUN --mount=type=cache,target=/home/gradle/.gradle/caches \
    gradle --no-daemon :backend:dependencies > /dev/null || true

# Quellen und Contract kopieren und bauen (Tests laufen in der CI, nicht im Image-Build)
COPY api api
COPY pap-codegen pap-codegen
COPY tax-engine tax-engine
COPY payroll-core payroll-core
COPY backend backend
RUN --mount=type=cache,target=/home/gradle/.gradle/caches \
    gradle --no-daemon :backend:bootJar -x test \
 && find backend/build/libs -name '*.jar' ! -name '*-plain.jar' -exec cp {} /workspace/app.jar \; \
 && test -f /workspace/app.jar

# Spring-Boot-Layertools: Abhängigkeiten und Anwendung getrennt in Layer zerlegen
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---------------------------------------------------------------------------
# Stage 2: Runtime mit JRE 21, ohne Root-Rechte
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre AS runtime

RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --home-dir /app --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/extracted/dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=app:app /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/application/ ./

USER app:app
EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    SERVER_PORT=8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
