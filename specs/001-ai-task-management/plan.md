# Implementation Plan: AI-Powered Task Management

**Branch**: `001-ai-task-management` | **Date**: 2026-12-14 | **Spec**: [spec.md](./spec.md)

**Input**: Approved feature specification and project constitution

## Summary

Deliver a private, individual-user task management web application with verified
accounts, JWT-protected REST access, task CRUD, categories, fixed Kanban statuses,
deadline reminders, consent-gated AI recommendations, and per-user analytics. Use a
React frontend, a Java/Spring Boot modular monolith, and PostgreSQL. Keep mail and AI
providers behind ports; use a database-backed reminder/outbox worker rather than
introducing a message broker at the specified 100-concurrent-user scale.

## Technical Context

**Language/Version**: Java 21 LTS (approved fallback per `research.md` matching installed JDK 21); TypeScript for the React client.

**Primary Dependencies**: Spring Boot 4.1.0; Spring MVC, Security, Validation, Data
JPA, OAuth2 Resource Server/Jose, and Mail; Flyway; PostgreSQL JDBC driver.
Frontend: React, Vite, React Router, Vitest, React Testing Library. Use native `fetch`
for REST calls; do not add a global state library without a demonstrated need.

**Storage**: PostgreSQL 19 as the system of record; versioned SQL migrations.

**Testing**: Spring Boot Test/JUnit, PostgreSQL Testcontainers, frontend unit and
interaction tests, browser-level user journey tests, API contract checks, and
load/security tests for measurable requirements.

**Target Platform**: Browser client and provider-neutral Linux server deployment
behind TLS. Email and AI integrations are replaceable external adapters.

**Project Type**: Greenfield web application; this repository currently contains
Spec Kit documentation only and no application code or dependency manifests.

**Performance Goals**: With 100 concurrent active users, at least 95% of task-list
and Kanban-board views are ready for use within 2 seconds. At least 95% of eligible
deadline reminders are dispatched within 5 minutes of their scheduled times.

**Constraints**: All owned data access is scoped to the authenticated user. JWT
signature, issuer, audience, and expiry are validated. Secrets are externally
configured. External AI processing is disabled until explicit, versioned user consent.
Error responses do not disclose secrets or stack traces. No email, AI, or hosting
vendor is selected.

**Scale/Scope**: One individual account per user; 100 concurrent active users as the
initial load target; six user journeys, twelve functional requirements, and five
non-functional requirements. No teams, recurring tasks, native mobile app, or
customizable reminder schedules.

## Constitution Check

| Principle or constraint | Design response | Gate |
|---|---|---|
| Java/Spring Boot, React, PostgreSQL, REST | These are the only application stack components selected. | PASS |
| Clean architecture and SOLID | Backend uses domain, application, inbound, and outbound adapter boundaries with dependencies directed inward. | PASS |
| JWT and per-user authorization | Spring Security validates JWTs; owner identity is derived from the authenticated principal and applied to every owned-data operation. | PASS |
| No hardcoded credentials; security and privacy | Passwords/tokens are stored as hashes; signing keys and provider credentials are supplied through deployment secrets; AI calls are consent-gated. | PASS |
| Exception handling, unit and integration tests | Central Problem Details mapping; domain unit tests and PostgreSQL-backed integration tests are required. | PASS |
| Modular code, documentation, and minimal dependencies | One deployable backend, native browser fetch, no initial cache/broker/orchestrator, and documented REST/data contracts. | PASS |

**Gate result**: PASS. No constitutional violations are proposed. Availability,
recovery, observability, and rate-limit targets remain product/operations decisions
and are recorded as release risks rather than invented requirements.

## System Architecture

```text
Browser
  React + TypeScript
       │ same-origin HTTPS, /api/v1
       ▼
Spring Boot modular monolith
  REST adapters → application use cases → domain
       ├── PostgreSQL persistence adapter
       ├── reminder scheduler + transactional email outbox
       ├── email provider adapter
       └── consent-gated AI provider adapter
```

The initial system is one backend deployable with independently testable modules.
The scheduler and outbox worker run within that service and claim work transactionally
from PostgreSQL. Add a separate worker or broker only if measured throughput exceeds
the database-backed approach. The frontend is a static React application. A same-origin
TLS ingress serves the frontend and forwards `/api/v1` to the backend, simplifying
cookie and cross-origin policy.

### Frontend Architecture

- Organize UI by feature: authentication, tasks, categories, board, notifications,
  recommendations, analytics, and shared account/security flows.
- Keep REST access in a typed API client; use native `fetch`, handle RFC 9457 errors,
  and centralize token refresh and sign-out behavior.
- Keep the short-lived access token in memory. Do not persist bearer tokens in
  localStorage. Store only the opaque rotating refresh token in a Secure, HttpOnly,
  SameSite cookie.
- Treat route guards as presentation only. Every protected operation is authorized
  by the backend.
- Build the board from three fixed status columns. Support keyboard operation and
  accessible names for interactive controls; verify against the accessibility
  requirements in the spec.
- Show explicit loading, empty, validation, unavailable, and retry states. Do not
  silently substitute empty results for failed requests.

### Backend Architecture

- **Domain**: task, category, status, priority, reminder, notification, and consent
  rules; no Spring or persistence types.
- **Application**: register/verify/reset, task and category commands, board/list
  queries, analytics, consent changes, recommendation generation, and reminder/outbox
  processing.
- **Inbound REST adapter**: versioned controllers, request/response DTOs, validation,
  and authenticated principal mapping.
- **Outbound adapters**: PostgreSQL repositories, email gateway, and AI gateway.
- **Bootstrap/configuration**: Spring Security, dependency wiring, provider
  configuration, health endpoints, and environment-specific configuration.
- Keep controllers thin. Derive `ownerId` from the security principal; never accept
  it as an authoritative request field. Repository methods for owned resources must
  require both resource id and owner id.

### Authentication and Authorization Flow

1. Registration normalizes the email, creates an unverified user, stores a hash of a
   single-use verification token with an expiry, and queues a verification email.
2. Verification consumes the matching token once and marks the account verified.
   Unverified accounts cannot use task features.
3. Login verifies the password with Argon2id and rejects unverified accounts. Issue a
   short-lived signed JWT access token and a rotating opaque refresh token. Validate
   JWT signature, issuer, audience, expiry, and not-before claims.
4. Send the refresh token only in a Secure, HttpOnly, SameSite cookie. Rotate and
   revoke refresh tokens server-side; logout revokes the active refresh session.
   Protect cookie-authenticated refresh/logout operations with same-origin/CSRF
   controls.
5. Password reset uses a single-use, time-limited token stored as a hash. Requests
   for registered and unknown email addresses return the same response. A successful
   reset invalidates existing refresh sessions and outstanding reset tokens.
6. For every task, category, reminder, notification, recommendation, and analytics
   operation, apply the current principal's owner id. Return a non-disclosing not-found
   response for cross-user resource ids. Test all read, write, and delete paths with
   at least two users.
7. AI recommendations require an active consent record tied to a disclosure version.
   Present the exact task fields to be shared before consent; send no account email or
   internal user identifier. Revocation prevents future calls and hides stored
   recommendations.

### Approved Security, Provider, and Operational Configuration (T009, T010, T072, T086)

- **Security configuration (T009)**: Passwords require 12–128 characters (Argon2id). Access JWT lifetime is 15 minutes (`app.security.jwt.access-ttl=PT15M`); refresh token lifetime is 7 days (`app.security.jwt.refresh-ttl=P7D`); email verification token lifetime is 24 hours; password reset token lifetime is 1 hour. Rate limits default to 10 login attempts / 15 minutes and 5 password-reset requests / 15 minutes (configurable via `app.security.rate-limit.*`).
- **Transactional email provider (T010)**: Vendor binding is explicitly deferred behind the application `EmailGateway` port. Production/dev uses Spring Mail (`JavaMailSender`) over TLS/STARTTLS SMTP configured via environment variables (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`); tests use an in-memory capture adapter. Outbox delivery uses bounded exponential backoff (max 5 attempts), dedupe keys, AES-GCM encrypted `protected_payload` purged after `SENT` (retention: token-bearing payloads purged immediately on send, outbox metadata retained 30 days), and logs only non-sensitive `last_error_code` values (never addresses, tokens, or task titles).
- **AI provider (T072)**: Vendor binding is explicitly deferred behind the application `AiRecommendationGateway` port, implemented via `java.net.http.HttpClient` against an OpenAI-compatible Chat Completions endpoint (`AI_BASE_URL`, `AI_API_KEY`, `AI_MODEL`, `AI_TIMEOUT`), disabled when unconfigured and always gated by active `AiConsent`. Only consented fields (`taskId`, `title`, `details`, `priority`, `status`, `dueAt`, `isOverdue`) are transmitted; no email address, user ID, or account metadata is sent, and neither prompts nor provider payloads are stored or logged.
- **Concurrent edits & operational SLAs (T086)**: Optimistic `version` mismatches return `409 Conflict` (`ProblemDetail`) with reload/retry guidance in the UI. Availability, backup retention, RPO/RTO, and alert-threshold SLAs are explicitly deferred to pre-release operations sign-off; readiness probes and non-sensitive Micrometer metrics (`api latency`, `reminder lag`, `email failures`, `ai errors`) are included.

Token lifetimes, password length limits, and rate-limit thresholds are externalized
in `application.yml` and profile overrides.

### Persistence and Data Model

The schema and constraints are detailed in [data-model.md](./data-model.md). Use UUID
identifiers, UTC instants for scheduling, and store the applicable IANA time-zone id
for interpreting user-entered deadlines. Use database constraints for status/priority
sets, unique normalized email, and same-owner relationships. Add indexes for
`(owner_id, status, due_at)`, `(owner_id, created_at)`, and pending reminder/outbox
claim queries after validating the query plans.

Every query on user-owned records includes `owner_id`; composite foreign keys prevent
cross-user category/task relationships. PostgreSQL row-level security is not initially
enabled because it adds pooled-connection context and database-role complexity; it can
be reconsidered if direct database clients or stronger isolation needs arise.

Use Flyway versioned SQL migrations. Production migration execution is a controlled
deployment step with a least-privilege runtime database role. Do not modify schema
manually in shared environments.

### Reminders, Notifications, and Recommendations

- Create two reminder events for each eligible task: due time minus 24 hours and the
  due time. Skip a past 24-hour event if the task is created inside that window.
- A deadline edit cancels pending events for the prior deadline and creates events for
  the new deadline. Completion/deletion cancels unsent events.
- A scheduled worker claims due reminders with a lease/locking transaction and an
  idempotency key. In one transaction it creates the in-app notification and email
  outbox entry. A retry must not duplicate either delivery.
- Retry transient email failures with bounded backoff; retain only a non-sensitive
  error code and attempt metadata. A permanent failure is surfaced operationally.
- Select recommendation candidates only from the current user's incomplete tasks.
  Send the minimum disclosed fields after consent. Validate the AI response against
  the submitted task ids; reject unknown ids and never execute instructions or task
  changes from model output.
- Store concise recommendation reasons, rank, generation time, and dismissal state.
  Do not store raw prompts or provider responses. If AI is unavailable or consent is
  absent, task management remains usable and the UI explains recommendations are
  unavailable.

### API, Validation, and Exception Handling

The complete endpoint and payload proposal is in
[contracts/openapi.yaml](./contracts/openapi.yaml). Use `/api/v1`; the frontend and
backend must share that contract. The main resources are authentication, current user,
tasks/board, categories, notifications, AI consent/recommendations, and analytics.

Validate request DTOs at the boundary and domain invariants in application/domain
services. Reject blank task titles, unsupported statuses/priorities, invalid date
ranges, malformed email addresses, and category/task references owned by another user.
Use parameterized database operations. Use optimistic version checks for task edits
and return `409 Conflict` on stale updates rather than silently overwriting another
edit; the conflict UX is a pending product decision.

Map validation, authentication, authorization, not-found, conflict, dependency
unavailable, and unexpected errors to RFC 9457 `application/problem+json`. Include a
stable problem type/code and request correlation id; exclude credentials, token values,
task content, SQL, stack traces, and provider payloads. Log sanitized security and
operational events.

### Dependencies

| Area | Proposed dependency | Reason |
|---|---|---|
| Backend runtime | Spring Boot Web MVC, Validation, Security, Data JPA | REST, boundary validation, JWT authorization, and PostgreSQL persistence. |
| JWT validation | Spring Security OAuth2 Resource Server and JOSE | Standard JWT decoding and signature/claim validation. |
| Database | PostgreSQL JDBC driver and Flyway | Required database and versioned SQL schema changes. |
| Email | Spring Mail or a small provider adapter using the provider's supported interface | Verification, reset, and deadline emails; choose the provider after deployment constraints are known. |
| AI | JDK HTTP client through an application-owned port | Avoid a vendor SDK until provider, retention, and data-processing terms are approved. |
| Frontend | React, TypeScript, Vite, React Router | Component UI, type-checked REST client, browser build, and feature navigation. |
| Frontend tests | Vitest and React Testing Library | Fast component and interaction verification. |
| Backend tests | Spring Boot Test/JUnit and Testcontainers PostgreSQL | Domain/API tests and integration against PostgreSQL rather than a substitute database. |
| Browser tests | Playwright | Verify registration, task ownership, board, notifications, and consent journeys end to end. |

Do not add Redis, a message broker, a search engine, a separate analytics store, or a
microservice framework for the initial target. Re-evaluate only with measured evidence.

### Testing Strategy

1. **Domain unit tests**: task transitions, overdue rules, completion analytics,
   category deletion semantics, reminder schedule calculation, and consent gate.
2. **Application tests**: use-case behavior with fake email/AI ports, retries,
   idempotency, reset/verification token expiry and reuse, and owner scoping.
3. **Backend integration tests**: Spring MVC/security, migrations, constraints,
   repository ownership, notification/outbox transactions, and optimistic conflicts
   using PostgreSQL Testcontainers.
4. **Contract tests**: validate request/response shapes and errors against
   `contracts/openapi.yaml`.
5. **Frontend tests**: form validation, loading/error/empty states, fixed Kanban
   columns, consent disclosure/revocation, keyboard interaction, and analytics display.
6. **End-to-end tests**: register/verify/login/reset; user A cannot read or change
   user B's task; create/edit/delete tasks; move statuses; verify notifications,
   recommendation consent, and per-user analytics.
7. **Security tests**: invalid/expired JWTs, unverified login, reset-token enumeration,
   refresh rotation/revocation, CSRF/origin checks, cross-user identifiers, AI call
   blocked before consent, and no secret/task data in logs.
8. **Load tests**: exercise task-list and board views at 100 concurrent active users;
   verify at least 95% are ready within 2 seconds. Verify at least 95% of eligible
   reminders are dispatched within 5 minutes under the same test profile.

### Deployment Architecture

- Serve the static frontend and `/api/v1` through a TLS-terminated, same-origin
  ingress. Apply restrictive security headers and a content security policy.
- Deploy the Spring Boot application as a Linux service/container with externalized
  configuration. Begin with one service deployment; allow additional stateless API
  replicas while retaining DB-claimed reminder work.
- Use PostgreSQL with TLS connections, encryption at rest, restricted network access,
  least-privilege migration/runtime roles, and managed backups. Backup retention,
  recovery point, recovery time, and availability targets require operations approval
  before production.
- Supply JWT signing keys and email/AI credentials from deployment secret management,
  never from source files or frontend configuration.
- Separate development, test, and production configuration. Run migrations as a
  controlled release step. Health checks cover application readiness and database
  connectivity; expose minimal metrics for API latency, reminder lag, delivery
  failures, and AI dependency errors without user content.
- No cloud provider, email provider, AI provider, or orchestration platform is selected
  by this plan.

### Risks and Pending Decisions

| Risk / decision | Mitigation or required follow-up |
|---|---|
| Email delivery is delayed or unavailable | Transactional outbox, idempotency, bounded retries, delivery-lag monitoring; select a provider and verify its delivery/retention terms. |
| AI provider processes sensitive task content | Clear versioned consent, minimum payload, no account identifiers, no prompt logging, revoke handling; approve provider retention and processing terms before launch. |
| Cross-user data exposure | Derive owner from JWT principal, owner-scope every repository operation, composite ownership constraints, and two-user integration tests. |
| Stale or duplicate reminders after edits/retries | Cancel old schedule generation, unique idempotency keys, leased claims, and task state re-check before dispatch. |
| Performance target is exceeded | Load test at 100 active users, index observed queries, paginate task lists; no cache or broker until measurements justify them. |
| Concurrent task edits | Optimistic version checks prevent lost updates; product must approve conflict messaging and retry behavior. |
| Production readiness lacks service-level objectives | Decide availability, backup retention, recovery point/time, rate limits, and operational alert thresholds before production release. |
| Provider/stack version drift | Pin supported patch versions and lockfiles at implementation start; review framework security updates regularly. |

## Project Structure

### Documentation (this feature)

```text
specs/001-ai-task-management/
├── plan.md
├── research.md
├── data-model.md
├── contracts/
│   └── openapi.yaml
├── quickstart.md
└── tasks.md              # Created by /speckit-tasks, not by this command
```

### Source Code (proposed greenfield layout)

```text
backend/
├── pom.xml
└── src/
    ├── main/java/com/aitaskmanager/
    │   ├── domain/
    │   ├── application/
    │   ├── adapters/in/rest/
    │   ├── adapters/out/persistence/
    │   ├── adapters/out/email/
    │   ├── adapters/out/ai/
    │   └── bootstrap/
    ├── main/resources/db/migration/
    └── test/java/com/aitaskmanager/
        ├── unit/
        └── integration/
frontend/
├── package.json
└── src/
    ├── app/
    ├── features/
    │   ├── auth/
    │   ├── tasks/
    │   ├── board/
    │   ├── notifications/
    │   ├── recommendations/
    │   └── analytics/
    ├── shared/api/
    └── shared/ui/
```

**Structure Decision**: Use two top-level projects because the React browser client
and Spring Boot backend have independent build/test toolchains. Keep the backend a
single modular deployable and isolate vendor integrations behind adapters. Tests live
with their respective projects; contracts and design artifacts remain under this
feature directory.

## Complexity Tracking

No constitution violations or extra deployables are proposed. No complexity exception
is required.
