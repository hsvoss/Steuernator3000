# syntax=docker/dockerfile:1
#
# Steuernator3000 – Frontend-Image (React/Rsbuild, ausgeliefert über nginx)
#
# Build-Kontext ist das Repo-Root, weil der API-Client aus api/openapi.yaml
# generiert wird (npm run generate:api → ../api/openapi.yaml):
#
#   docker build -f frontend/Dockerfile -t steuernator3000-frontend .

# ---------------------------------------------------------------------------
# Stage 1: Build mit Node 22
# ---------------------------------------------------------------------------
FROM node:25-alpine AS build
WORKDIR /src/frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund

COPY api/openapi.yaml /src/api/openapi.yaml
COPY frontend/ ./
# "prebuild" erzeugt den API-Client (generate:api) automatisch
RUN npm run build

# ---------------------------------------------------------------------------
# Stage 2: Auslieferung mit nginx
# ---------------------------------------------------------------------------
FROM nginx:1.27-alpine AS runtime

COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/frontend/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -q -O /dev/null http://127.0.0.1/healthz || exit 1
