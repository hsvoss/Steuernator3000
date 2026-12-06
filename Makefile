# Steuernator3000 – Entwickler-Kommandos
# Aufruf: make <ziel>   (make help listet alle Ziele)

GRADLE_VERSION      ?= 8.14.3
REDOCLY_CLI_VERSION ?= 2.87.0
GRADLEW             := ./gradlew
FRONTEND_DIR        := frontend

.DEFAULT_GOAL := help
.PHONY: help setup wrapper build test run-backend run-frontend docker-up docker-down lint-api clean

help: ## Diese Hilfe anzeigen
	@grep -E '^[a-zA-Z_-]+:.*?## ' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-14s\033[0m %s\n", $$1, $$2}'

wrapper: ## gradle-wrapper.jar einmalig erzeugen (benötigt lokal installiertes Gradle)
	@if [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then \
		command -v gradle >/dev/null 2>&1 || { echo "Gradle nicht gefunden. Bitte Gradle $(GRADLE_VERSION) installieren (z. B. 'brew install gradle' oder 'sdk install gradle $(GRADLE_VERSION)')."; exit 1; }; \
		gradle wrapper --gradle-version $(GRADLE_VERSION); \
	else \
		echo "gradle-wrapper.jar vorhanden."; \
	fi
	@chmod +x gradlew

setup: wrapper ## Wrapper erzeugen und Frontend-Abhängigkeiten installieren
	cd $(FRONTEND_DIR) && npm ci
	cd $(FRONTEND_DIR) && npm run generate:api

build: wrapper ## Backend (alle Gradle-Module) und Frontend bauen
	$(GRADLEW) build
	cd $(FRONTEND_DIR) && npm run build

test: wrapper ## Alle Tests (Gradle + Vitest), Typecheck und Lint
	$(GRADLEW) test
	cd $(FRONTEND_DIR) && npm run typecheck && npm run lint && npm test

run-backend: wrapper ## Backend starten (http://localhost:8080, Swagger UI: /swagger-ui.html)
	$(GRADLEW) :backend:bootRun

run-frontend: ## Frontend-Dev-Server starten
	cd $(FRONTEND_DIR) && npm run dev

docker-up: ## Backend + Frontend als Container starten (Frontend: http://localhost:3000)
	docker compose up --build

docker-down: ## Container stoppen und entfernen
	docker compose down

lint-api: ## api/openapi.yaml mit Redocly CLI prüfen (Konfiguration: redocly.yaml)
	npx --yes @redocly/cli@$(REDOCLY_CLI_VERSION) lint

clean: ## Build-Artefakte löschen
	-$(GRADLEW) clean
	rm -rf $(FRONTEND_DIR)/dist $(FRONTEND_DIR)/src/api/generated
