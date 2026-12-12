# SecureSphere MVP Architecture

## Product direction

SecureSphere is a tenant-isolated product security workspace. The first delivery keeps the existing Spring Boot and React/Vite stack to reduce migration risk, but introduces explicit organization ownership and tenant-scoped product access. The current `Project` concept is the MVP product record; it will be renamed only after API clients and database migrations support a safe compatibility period.

## MVP boundaries

The first increment establishes organization onboarding, tenant-scoped product management, and a redesigned product workspace. Repository OAuth, background scanning, vulnerability matching, remediation workflow, and reporting follow as separate increments. Until those services are implemented, the UI must not imply that scan results or security metrics are real.

## Logical architecture

```text
React workspace
  -> REST API / Spring Security
     -> Identity and organization membership
     -> Product management (existing Project persistence, tenant-owned)
     -> Scan orchestration (future asynchronous boundary)
     -> Vulnerability findings (future lifecycle module)
        -> PostgreSQL
     -> Repository and advisory providers (future integrations)
```

Long-running repository scans will be dispatched to isolated workers through a queue. HTTP endpoints create and return scan-job identifiers; they do not execute repository content or perform full scans synchronously.

## Tenant and authorization model

- Every organization is an independent tenant.
- Every product belongs to exactly one organization.
- A user receives an organization-scoped membership and role; global user accounts can join multiple organizations.
- Owners, organization admins, and security admins can manage all products in their organization.
- Developers and viewers can access only products explicitly assigned to them.
- Product lookup is always constrained by organization membership; inaccessible products should be indistinguishable from missing products.
- The database foreign keys and service-level checks both enforce tenant boundaries.

The current increment creates the membership and tenant columns. PostgreSQL row-level security is a future defense-in-depth option after the tenant transaction context and connection-pool behavior are established.

Because the legacy schema had no tenant ownership, migration isolates each existing product into a temporary legacy workspace and carries over only that product's existing user assignments. Existing users with no product assignments receive a personal legacy workspace. This avoids inferring that previously unrelated accounts belong to the same tenant; administrators can consolidate products after onboarding.

## Initial relational model

```text
organizations
  id, name, created_at

organization_memberships
  id, organization_id, user_id, role, created_at
  UNIQUE (organization_id, user_id)

products (currently project)
  id, organization_id, name, description, created_at

product_members (existing user_project)
  user_id, project_id

repositories (next increment)
  id, organization_id, product_id, provider, external_id, url, branch,
  encrypted_credential_ref, integration_status, last_sync_at

scan_jobs (next increment)
  id, organization_id, product_id, repository_id, status, requested_by,
  queued_at, started_at, completed_at, error_code

dependencies, vulnerability_advisories (shared intelligence),
vulnerability_findings (tenant-owned), remediation_history, audit_logs
  (later increments)
```

Use database-generated identifiers in this compatibility migration. New independent service boundaries can adopt UUIDs once external identifiers and API contracts are finalized. Findings must reference normalized shared advisory records while keeping assignments, statuses, and notes tenant-scoped.

## API contract outline

Implemented in the first increment:

- `POST /api/v1/auth/register`: create initial user and organization owner membership.
- `GET /api/v1/organizations`: list the authenticated user's organization memberships.
- `GET|POST /api/v1/products` (compatible aliases: `/api/v1/projects`): list or create products within the user's organization.

Planned next:

- `POST /api/v1/products/{id}/repositories`: initiate provider authorization and link a repository.
- `POST /api/v1/products/{id}/scans`: enqueue an authorized scan; return `202 Accepted` and a scan ID.
- `GET /api/v1/scans/{id}`: return tenant-authorized scan status and results.
- `GET /api/v1/vulnerabilities`: paginated, tenant-scoped findings with filters.
- `POST /api/v1/vulnerabilities/{id}/assign` and `PATCH /api/v1/vulnerabilities/{id}/status`.

All collection endpoints should converge on a common page envelope, validation errors should retain the existing API error format, and OpenAPI remains the API reference.

## Incremental roadmap

1. **Foundation:** organization onboarding, organization membership roles, tenant-scoped products, product workspace, tenant-isolation tests.
2. **Repository and SCA:** GitHub App/OAuth integration, credential vault references, safe manifest ingestion, Maven and npm dependency inventory, OSV/NVD advisory normalization and matching.
3. **Remediation:** finding identity/deduplication, assignment, comments, status transitions, verification, audit history, developer views.
4. **Automation:** queued scans, isolated workers, daily UTC schedules, retries, concurrency limits, scan history, notifications.
5. **Enterprise operations:** security dashboards from persisted findings, exports, audit access, policies, MFA, SAST/secret/container modules.

Each phase adds persisted data, server-side authorization, tests, and UI states together. Demo data must be explicitly labelled; operational metrics are never fabricated.
