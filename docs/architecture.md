# Architecture

## Checklist

- [x] Define component-level architecture
- [x] Document backend layering and boundaries
- [x] Add runtime sequence diagrams for key flows
- [x] Capture data model and deployment view

## 1) System Context

```mermaid
flowchart LR
    User[User] --> Browser[Browser SPA]
    Browser --> Frontend[React + Vite Frontend]
    Frontend --> Backend[Spring Boot Backend]
    Backend --> DB[(H2 or PostgreSQL)]
    Backend --> NVD[NVD API]
    Backend --> Metrics[/Actuator Prometheus Endpoint/]
    Prometheus[Prometheus] --> Metrics
```

## 2) Logical Components

### Frontend

- Entry/routing: `frontend/src/App.tsx`
- API client and auth token handling: `frontend/src/services/apiClient.ts`
- Page modules: `frontend/src/pages/*`

### Backend

- Controllers: `src/main/java/com/securesphere/controller/*`
- Services: `src/main/java/com/securesphere/service/*`
- Security: `src/main/java/com/securesphere/security/*`
- Persistence: `src/main/java/com/securesphere/repository/*`, `src/main/java/com/securesphere/model/*`
- Configuration: `src/main/java/com/securesphere/config/*`

### Infrastructure

- App config: `src/main/resources/application.properties`
- DB migrations: `src/main/resources/db/changelog/db.changelog-master.xml`
- Container setup: `Docker/docker-compose.yml`
- Metrics scraping: `prometheus.yml`

## 3) Layered Backend View

```text
HTTP Request
  -> Controller
     -> Service
        -> Repository
           -> Database
        -> External NVD API (for CVE enrichment)
```

## 4) Runtime Flow: Authentication

```mermaid
sequenceDiagram
    participant UI as Frontend
    participant AUTH as AuthController
    participant SEC as Spring Security/JWT
    participant DB as Database

    UI->>AUTH: POST /api/v1/auth/login
    AUTH->>SEC: authenticate(credentials)
    SEC-->>AUTH: principal
    AUTH->>DB: persist refresh token
    AUTH-->>UI: access token + HttpOnly refresh cookie

    UI->>AUTH: POST /api/v1/auth/refresh
    AUTH->>DB: validate refresh token
    AUTH-->>UI: new access token
```

## 5) Runtime Flow: Dependency Scan

```mermaid
sequenceDiagram
    participant UI as Frontend
    participant SC as ScanController
    participant PS as PomScannerService
    participant VS as VulnerabilityTrackingService
    participant DB as Database

    UI->>SC: POST /api/v1/scan/upload-pom or /manual
    SC->>PS: parse/scan dependencies
    PS-->>SC: scan results
    SC->>VS: record scan summary
    VS->>DB: persist tracking data
    SC-->>UI: response with vulnerable count + results
```

## 6) Data Model (High-Level)

Key schema entities include:

- `app_user`, `user_role`, `user_account_role`
- `project`, `user_project`
- `dependency`, `vulnerability`, `dependency_vulnerability`, `project_dependency`
- `refresh_token`, `notification`, `audit_log`

Source of truth: `src/main/resources/db/changelog/db.changelog-master.xml`.

## 7) Deployment View

### Local Dev

- Backend: `:8080`
- Frontend: `:3000`
- Frontend proxy forwards `/api` to backend (`frontend/vite.config.ts`)

### Docker Compose

- `postgres` service
- `app` service
- `prometheus` service

Defined in `Docker/docker-compose.yml`.

## 8) Security And Operations Notes

- JWT auth with configurable secret and TTL.
- Refresh token lifecycle managed via backend service and secure cookie configuration.
- Actuator endpoints are exposed for health and metrics.
- Liquibase applies schema changes at startup.
