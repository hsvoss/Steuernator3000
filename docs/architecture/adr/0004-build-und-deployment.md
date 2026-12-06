# ADR 0004 – Build und Deployment: Gradle-Multimodul, Container, CI

* Status: angenommen
* Datum: 2026-12-04

## Kontext
Das Monorepo enthält reine Java-Module (`pap-codegen`, `tax-engine`, `payroll-core`), eine Spring-Boot-Anwendung
(`backend`), ein React-Frontend (`frontend`) und den API-Contract (`api/openapi.yaml`). Codegenerierung
(PAP-XML → Java, OpenAPI → Spring-Interfaces/TS-Typen) ist Teil jedes Builds. Build, Prüfung und Auslieferung
sollen lokal, in der CI und im Container identisch ablaufen.

## Entscheidung

### Gradle-Multimodul-Build
* Ein Gradle-Build (Kotlin DSL) im Repo-Root, Module über `settings.gradle.kts`; Versionen zentral im
  Version Catalog `gradle/libs.versions.toml`.
* Gemeinsame Konventionen (Toolchain Java 21, UTF-8, JUnit Platform) im Root-`build.gradle.kts`.
* Gradle wird ausschließlich über den Wrapper (Gradle 8.14.3) aufgerufen. Das Wrapper-JAR wird einmalig mit
  `gradle wrapper --gradle-version 8.14.3` erzeugt und eingecheckt.
* Das Frontend bleibt ein eigenständiges npm-Projekt in `frontend/` (kein Gradle-Node-Plugin), um die
  JavaScript-Toolchain nicht an die JVM zu koppeln.

### Container
* `backend/Dockerfile`: Multi-Stage. Build mit `gradle:8.14.3-jdk21` aus dem **Repo-Root als Build-Kontext**
  (alle Module und die Spec werden benötigt), Spring-Boot-Layer-Extraktion, Runtime `eclipse-temurin:21-jre`
  als Nicht-Root-Benutzer, Healthcheck auf `/actuator/health`.
* `frontend/Dockerfile`: Multi-Stage. Build mit `node:22-alpine` (inkl. Client-Generierung aus der Spec),
  Auslieferung mit `nginx:1.27-alpine`; `frontend/nginx.conf` enthält SPA-Fallback, Proxy `/api/` →
  `backend:8080` und Sicherheits-Header (CSP, `X-Frame-Options`, `nosniff`, `Referrer-Policy`).
* `docker-compose.yml` im Root startet beide Dienste (Backend 8080, Frontend 3000). Das Frontend ruft die API
  same-origin über `/api` auf, CORS ist im Container-Betrieb nicht nötig.

### CI (GitHub Actions, `.github/workflows/ci.yml`)
* Drei parallele Jobs: `backend` (Temurin 21, `gradle/actions/setup-gradle` mit Cache, `./gradlew build`),
  `frontend` (Node 22, `npm ci`, `generate:api`, `typecheck`, `lint`, `test`, `build`) und `openapi-lint`
  (Redocly CLI mit `redocly.yaml`, Version fest gepinnt).
* Concurrency-Gruppe je Branch, laufende PR-Builds werden bei neuem Push abgebrochen.
* Fehlt das Wrapper-JAR, erzeugt der Backend-Job es mit der von `setup-gradle` bereitgestellten Gradle-Version.
* Dependabot aktualisiert Gradle-, npm-, GitHub-Actions- und Docker-Basis-Abhängigkeiten.

### Entwickler-Kommandos
* `Makefile` im Root mit den Zielen `setup`, `build`, `test`, `run-backend`, `run-frontend`, `docker-up`,
  `lint-api` als einheitlicher Einstieg.

## Alternativen
* **Maven:** gut etabliert, aber Codegenerierungs-Tasks (pap-codegen) und Multimodul-Konventionen sind in Gradle
  kompakter; der Version Catalog vereinfacht Dependabot-Updates.
* **Buildpacks (`bootBuildImage`):** bequem, aber weniger Kontrolle über Basis-Image, Benutzer und Healthcheck;
  benötigt Docker-Daemon-Zugriff aus Gradle heraus.
* **Frontend über Gradle bauen (node-gradle-plugin):** ein Einstiegspunkt, aber langsamere Feedback-Zyklen für
  Frontend-Entwickler und doppelte Node-Verwaltung.
* **Frontend aus dem Spring-Boot-JAR ausliefern:** ein Container weniger, aber koppelt Release-Zyklen und
  verhindert getrenntes Caching/Skalieren.

## Konsequenzen
* Ein `./gradlew build` reicht, um alle Java-Module inkl. Generierung zu bauen und zu testen.
* Docker-Builds müssen immer aus dem Repo-Root gestartet werden (`-f backend/Dockerfile .`); `.dockerignore`
  hält den Kontext klein.
* Das Backend muss `spring-boot-starter-actuator` einbinden, damit der Container-Healthcheck greift.
* Das Frontend muss ein `package-lock.json` einchecken (`npm ci` in CI und Dockerfile).
* Tests laufen in der CI, nicht im Image-Build (`-x test`), um Images schnell zu bauen.
* Ein späteres Deployment (z. B. Registry-Push, Supabase-Anbindung über Umgebungsvariablen) baut auf diesen Images
  auf und wird in einem eigenen ADR entschieden.
