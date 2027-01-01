# SecureSphere

**Secure Every Product. Manage Every Risk.**

An incremental product security workspace for organizations to register software products and manage security risk.

## Checklist

- [x] Add a GitHub-friendly README structure
- [x] Add a clear architecture diagram (Mermaid)
- [x] Add local run instructions for backend and frontend
- [x] Add configuration and environment variable reference
- [x] Add testing, observability, and contribution sections

## Table Of Contents

- [Overview](#overview)
- [Architecture Diagram](#architecture-diagram)
- [Tech Stack](#tech-stack)
- [Repository Structure](#repository-structure)
- [Quick Start](#quick-start)
- [Configuration](#configuration)
- [API Overview](#api-overview)
- [Database And Migrations](#database-and-migrations)
- [Observability](#observability)
- [Testing](#testing)
- [Roadmap](#roadmap)
- [Contributing](#contributing)

## Overview

SecureSphere is a full-stack platform with:

- A Spring Boot backend for authentication, organization membership, product management, and vulnerability workflows.
- A React + Vite frontend for the product workspace, scan workflows, admin views, and CVE exploration.
- Persistence with JPA + Liquibase migrations.
- Metrics exposure through Spring Actuator and Prometheus.

The working MVP includes organization onboarding, organization-scoped products, member enrollment for registered accounts, product assignments, tenant-checked APIs, database-backed scan jobs with worker leases, npm/Maven/pinned-Python dependency discovery, OSV advisory matching, persistent scan history and findings, assignment/status workflows, daily queued rescans of recorded inventory, and NVD CVE search. Repository OAuth, email invitations, comments/evidence, export reports, and SAST/secret/container scanners remain future increments. Advisory coverage depends on OSV data; a scan is not a guarantee that a product is secure.

## Architecture Diagram

```mermaid
flowchart LR
    U[User Browser] --> FE[Frontend\nReact + Vite]
    FE --> API[Backend API\nSpring Boot]
    API --> SEC[Security Layer\nJWT + Spring Security]
    SEC --> SVC[Application Services\nScan + Tracking + Findings]
    SVC --> QUEUE[(Database-backed scan queue)]
    QUEUE --> WORKER[Bounded workers\nwith expiring leases]
    WORKER --> SVC
    SVC --> DB[(H2 / PostgreSQL)]
    SVC --> OSV[OSV API]
    SVC --> NVD[NVD CVE API]
    API --> ACT["/actuator/prometheus"]
    PROM[Prometheus] --> ACT
```

Detailed architecture and request flows: `docs/architecture.md`.

## Tech Stack

Backend:

- Java 25
- Spring Boot 4.2.x
- Spring Security (JWT)
- Spring Data JPA + Hibernate
- Liquibase
- H2 / PostgreSQL
- Spring Actuator + Micrometer Prometheus

Frontend:

- React 18
- TypeScript
- Vite 8
- Axios
- React Router
- Ant Design + Tailwind CSS

## Repository Structure

```text
SecureSphere/
src/main/java/com/securesphere/       # backend controllers, services, security, repositories, models
src/main/resources/                   # application properties, log config, Liquibase changelog
src/test/                             # backend tests
frontend/                             # React + Vite application and frontend tests
Docker/                               # Dockerfile, compose file, helper scripts
docs/                                 # architecture and project docs
prometheus.yml                        # Prometheus scraping configuration
```

## Quick Start

### 1) Run Backend

Prerequisites:

- JDK 25 (the Maven compiler targets Java 25)
- Maven or Maven Wrapper

```powershell
Set-Location "C:\Users\armaa\OneDrive\Documents\SecureSphere"
.\mvnw.cmd spring-boot:run
```

Backend URL: `http://localhost:8080`

### 2) Run Frontend

Prerequisites:

- Node.js 22.12+ and npm 10.9+
- npm

```powershell
Set-Location "C:\Users\armaa\OneDrive\Documents\SecureSphere\frontend"
npm ci
npm run dev
```

Frontend URL: `http://localhost:3000`

### 3) Optional: Docker Stack

The repository includes `Docker/docker-compose.yml` for PostgreSQL, backend app, and Prometheus.

```powershell
Set-Location "C:\Users\armaa\OneDrive\Documents\SecureSphere\Docker"
Copy-Item .env.example .env
# Replace POSTGRES_PASSWORD and JWT_SECRET in .env with unique random values before starting.
docker compose up --build
```

`Docker/.env` is ignored by Git. Never commit it; use your deployment secret manager outside local development.

## Configuration

Primary backend config: `src/main/resources/application.properties`

### Important Environment Variables

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | JDBC datasource URL | H2 file database at `./data/securesphere` |
| `DB_DRIVER` | JDBC driver class | `org.h2.Driver` |
| `DB_USERNAME` | DB username | `sa` |
| `DB_PASSWORD` | DB password | empty |
| `JWT_SECRET` | JWT signing key (32+ bytes) | random per-process development key; required in production |
| `JWT_ACCESS_TOKEN_TTL_SECONDS` | Access token TTL | `900` |
| `REFRESH_TOKEN_TTL_HOURS` | Refresh token TTL | `168` |
| `AUTH_COOKIE_SECURE` | Secure cookie toggle | `false` |
| `NVD_API_KEY` | NVD API key | empty |
| `OSV_BASE_URL` | OSV API endpoint | `https://api.osv.dev/v1` |
| `DAILY_SCAN_CRON` | Daily scan time in UTC | `0 0 2 * * *` |
| `SCAN_POLL_DELAY_MS` | Database scan queue poll interval | `1000` |
| `SCAN_RECOVERY_DELAY_MS` | Expired scan lease recovery interval | `30000` |
| `SCAN_WORKER_LEASE_SECONDS` | Time before a silent worker's job is requeued | `900` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated web origins | local Vite origins |

Set a private random `JWT_SECRET` for persistent local sessions. The production profile refuses to start without it and enables secure refresh cookies.

Frontend API base URL is controlled by `VITE_API_URL` (used in `frontend/src/services/apiClient.ts`).

## API Overview

Representative endpoints:

- Auth: `/api/v1/auth/*`
- Organizations: `/api/v1/organizations`
- Products: `/api/v1/products` (compatible with `/api/v1/projects`)
- Scan: `/api/scan/*`, `/api/v1/scan/*`
- Projects: `/api/projects`, `/api/v1/projects`
- Dashboard: `/api/dashboard/summary`, `/api/v1/dashboard/summary`
- Vulnerabilities: `/api/vulnerabilities/*`, `/api/v1/vulnerabilities/*`

Swagger UI (when running backend locally):

- `http://localhost:8080/swagger-ui/index.html`

## Database And Migrations

- Liquibase changelog: `src/main/resources/db/changelog/db.changelog-master.xml`
- Core entities include users, roles, organizations, memberships, products (persisted as projects), dependencies, scan history, vulnerability findings, refresh tokens, notifications, and audit logs.
- The default file database is now `data/securesphere.mv.db`. When upgrading an existing H2 install, stop the app and rename `data/vulnerability_tracker.mv.db` to `data/securesphere.mv.db`.
- Existing Docker PostgreSQL volumes keep their original database. Stop the app, then copy it once to the new name with `docker compose exec postgres psql -U securesphere -d postgres -c "CREATE DATABASE securesphere WITH TEMPLATE vulnerability_tracker OWNER securesphere;"`. This leaves the original database intact. If you changed `POSTGRES_USER` or `POSTGRES_DB` in `.env`, use those values in the command.

## Observability

- Actuator endpoints are enabled for health/metrics/prometheus in `application.properties`.
- Prometheus scrape configuration is in `prometheus.yml`.

## Testing

Backend test command:

```powershell
Set-Location "C:\Users\armaa\OneDrive\Documents\SecureSphere"
.\mvnw.cmd clean verify
```

`verify` runs the backend tests and generates the JaCoCo HTML coverage report at `target/site/jacoco/index.html`.

Frontend tests and checks:

```powershell
Set-Location "C:\Users\armaa\OneDrive\Documents\SecureSphere\frontend"
npm ci
npm run test:coverage
npm run type-check
npm run lint
npm run build
```

The frontend HTML coverage report is generated at `frontend/coverage/index.html`. CI archives both backend and frontend coverage reports. Coverage is reported but percentage thresholds are not currently enforced.

## Roadmap

- GitHub App/OAuth repository connections and safe archive retrieval.
- Invitations, teams, comments, remediation evidence, and finding history.
- Scan cancellation, configurable retry/backoff policies, and operational queue management.
- Rich reports and exports, notification preferences, and audit log administration.
- Add Gradle, Go, .NET, richer Python lockfile parsing, SAST, and secret scanning.
- Add deployment manifests for staging/production environments.
