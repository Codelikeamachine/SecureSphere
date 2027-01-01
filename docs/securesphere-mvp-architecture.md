# SecureSphere MVP Architecture

## Product direction

SecureSphere is a tenant-isolated product security workspace. The first delivery keeps the existing Spring Boot and React/Vite stack to reduce migration risk, but introduces explicit organization ownership and tenant-scoped product access. The current `Project` concept is the MVP product record; it will be renamed only after API clients and database migrations support a safe compatibility period.

## MVP boundaries

The MVP includes organization onboarding and memberships, tenant-scoped product management, asynchronous scans of uploaded or manually entered manifests, OSV-backed findings, assignment and status workflows, scan history, and scheduled rescans of stored inventory. Repository OAuth, email invitations, evidence/comments, exports, and SAST/secret/container scanning remain later increments.

## Logical architecture

```text
React workspace
  -> REST API / Spring Security
     -> Identity and organization membership
     -> Product management (existing Project persistence, tenant-owned)
     -> Scan orchestration (async worker pool and scan history)
     -> Dependency inventory and finding lifecycle
     -> OSV advisory provider and NVD CVE search
        -> H2 / PostgreSQL
```

HTTP endpoints validate the product and persist both a scan-history job and its validated dependency input before returning. A database-backed dispatcher claims queued jobs under a row lock and hands them to a bounded worker pool. Workers heartbeat during long OSV calls; expired leases return to the queue after worker loss. Successful scans persist the inventory snapshot and findings, and record completion or failure. Repository source code is not fetched or executed.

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

Implemented:

- `POST /api/v1/auth/register`: create initial user and organization owner membership.
- `GET /api/v1/organizations`: list the authenticated user's organization memberships.
- `GET|POST /api/v1/organizations/{id}/members`: view and add registered organization members (role-gated).
- `GET|POST /api/v1/products` (compatible aliases: `/api/v1/projects`): list or create products within the user's organization.
- `GET|POST|DELETE /api/v1/products/{id}/members`: manage product assignments.
- Scan routes under `/api/v1/scan`: queue manifest/manual scans and inspect their status/results.
- `GET /api/v1/vulnerabilities`: list organization-scoped findings; assignment and status routes manage remediation.

Planned:

- `POST /api/v1/products/{id}/repositories`: initiate provider authorization and link a repository.
- `POST /api/v1/products/{id}/repositories`: initiate provider authorization and link a repository.
- Tenant-paginated/filterable finding collections, report exports, and richer remediation evidence.

All collection endpoints should converge on a common page envelope, validation errors should retain the existing API error format, and OpenAPI remains the API reference.

## Incremental roadmap

1. **Foundation and SCA:** organization membership, tenant-scoped products, manifest inventory, OSV matching, and scan history are implemented.
2. **Remediation and automation:** assignment, status transitions, audit events, bounded async scans, and daily UTC rescans are implemented; expand coverage and failure recovery tests.
3. **Enterprise integrations:** GitHub App/OAuth, invitations, comments/evidence, exports, MFA/policies, and SAST/secret/container modules.

Each phase adds persisted data, server-side authorization, tests, and UI states together. Demo data must be explicitly labelled; operational metrics are never fabricated.
