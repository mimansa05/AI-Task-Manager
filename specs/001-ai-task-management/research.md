# Research and Design Decisions

**Date**: 2026-12-14  
**Feature**: [spec.md](./spec.md)

This is a greenfield plan: the repository contains Spec Kit documentation but no
application source or dependency manifests. Decisions below follow the approved
specification and constitution; vendor-specific email, AI, and hosting products remain
unselected.

## Runtime and Application Structure

**Decision**: Use Java 25 LTS with the current Spring Boot 4.2.x line, and build a
React single-page application with TypeScript and Vite. Pin exact patch versions in
the dependency manifests when implementation begins.

**Rationale**: Java 25 is an LTS release, and the current Spring Boot requirements list
Java 17 through 27 as compatible. React's component model suits the task, board, and
analytics views. TypeScript adds compile-time checks without adding a runtime service.
Vite provides the frontend build and development workflow.

**Alternatives considered**: Java 21 LTS remains compatible and is a reasonable
fallback if any required dependency has not certified Java 25. A React framework or
larger frontend state library is not justified by the current client-side scope.

**Sources**:
[Oracle Java support roadmap](https://www.oracle.com/java/technologies/java-se-support-roadmap.html),
[Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html),
[React documentation](https://react.dev/learn).

## Backend Boundaries and REST

**Decision**: Start with one Spring Boot modular monolith using domain, application,
inbound adapter, outbound adapter, and bootstrap/configuration boundaries. Define the
public API as OpenAPI 3.1.1 and return errors using RFC 9457 Problem Details.

**Rationale**: This preserves clean architecture and inward dependencies without
introducing multiple deployable services at the specified 100 concurrent users.
Spring Security's resource-server JWT support provides standard token validation.
OpenAPI makes the contract reviewable before implementation; Problem Details gives the
frontend a consistent machine-readable error shape.

**Alternatives considered**: Microservices, a separate authorization service, and an
API gateway are deferred until measured scale or team boundaries justify them. Custom
error envelopes are unnecessary when Problem Details covers the need.

**Sources**:
[Spring Security JWT resource-server documentation](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html),
[OpenAPI 3.1.1](https://spec.openapis.org/oas/v3.1.1.html),
[RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html).

## Authentication and Authorization

**Decision**: Use Spring Security for authentication and authorization. Issue short-lived
signed JWT access tokens and rotate opaque refresh tokens held in Secure, HttpOnly,
SameSite cookies. Persist only a hash of each refresh token. Hash passwords with
Argon2id. Store verification and reset tokens as hashes, enforce expiry and single use,
and return non-enumerating responses for password-reset requests. Require verified
email before task access. Derive the owner id only from the authenticated principal.

**Rationale**: These controls match the constitution's JWT requirement, the approved
email verification and reset behavior, and the strict per-user access rule. The
password-storage and recovery guidance recommends adaptive password hashing, safe
single-use reset tokens, and consistent responses for known and unknown accounts.
Short-lived access tokens limit exposure; refresh rotation supports sign-out and
revocation.

**Alternatives considered**: Browser local storage for long-lived tokens is rejected
because it makes token theft through script injection easier. A third-party identity
provider is not required by the specification and would add a dependency and account
integration scope.

**Sources**:
[Spring Security JWT resource-server documentation](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html),
[OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html),
[OWASP Forgot Password Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html),
[RFC 9700 OAuth 2.0 Security Best Current Practice](https://www.rfc-editor.org/rfc/rfc9700.html).

## PostgreSQL and Schema Evolution

**Decision**: Use PostgreSQL as the system of record and Flyway SQL migrations for
reviewed, version-controlled schema changes. Every tenant-owned table carries an
`owner_id`; application repositories always scope reads and writes by the authenticated
owner. Add composite foreign keys where needed to prevent cross-owner relationships.

**Rationale**: Explicit owner-scoped queries and database constraints directly support
the single-owner authorization rule and remain straightforward with JPA. Versioned
migrations make schema changes repeatable across environments. PostgreSQL row-level
security is available as defense in depth, but is not enabled initially: it adds
connection-context and role-ownership concerns that must be managed carefully with
connection pooling.

**Alternatives considered**: PostgreSQL row-level security can further constrain
queries, but it does not replace application authorization and table owners can
bypass policies unless configured appropriately. A separate cache or search database
is not justified by the stated capacity.

**Sources**:
[PostgreSQL row security](https://www.postgresql.org/docs/current/ddl-rowsecurity.html),
[PostgreSQL SELECT and row locking](https://www.postgresql.org/docs/current/sql-select.html),
[Flyway migrations](https://documentation.red-gate.com/flyway/flyway-concepts/migrations).

## Email, Reminders, and AI Integration

**Decision**: Put email and AI behind application-owned ports with provider adapters.
Use a PostgreSQL-backed reminder schedule and transactional email outbox, with
idempotency keys, bounded retries, and row claims using PostgreSQL locking. Keep the
worker in the Spring Boot deployment initially. Call the AI adapter only after storing
the user's explicit, versioned consent; disclose the task fields shared and send no
email address or internal user identifier.

**Rationale**: This meets the 24-hour and due-time reminders without introducing a
message broker. Database row locking lets workers avoid claiming the same reminder.
Provider ports isolate vendor APIs and allow simulated integrations in tests. Versioned
consent makes the approved disclosure auditable; reducing payloads and excluding
identifiers limits external data exposure.

**Alternatives considered**: A separate queue/worker service, Redis, and vendor SDKs
are deferred until actual throughput or provider needs require them. No email or AI
vendor was selected in the specification, so no provider-specific contract is assumed.

**Sources**:
[PostgreSQL SELECT row locking](https://www.postgresql.org/docs/current/sql-select.html),
[OWASP Authorization Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html).

## Testing and Accessibility

**Decision**: Use Spring Boot's test starter for backend unit and MVC tests, run
integration tests against PostgreSQL using Testcontainers, and use Vitest with React
Testing Library for frontend tests. Add browser-level end-to-end checks for the
priority user journeys. Test accessibility against the keyboard and accessible-label
requirements in the spec; use WCAG 2.2 as a review reference, not as an unapproved
formal conformance claim.

**Rationale**: Unit tests cover business rules cheaply, while PostgreSQL-backed tests
exercise constraints, migrations, and ownership filters on the actual database engine.
Browser tests validate end-to-end flows and the stated performance acceptance criteria.

**Alternatives considered**: Mocking the database for all integration tests would not
validate PostgreSQL-specific behavior. A formal accessibility conformance level is not
specified and should not be claimed without an explicit decision.

**Sources**:
[Spring Boot testing](https://docs.spring.io/spring-boot/reference/testing/index.html),
[WCAG 2.2](https://www.w3.org/TR/WCAG22/).

## Deployment and Unresolved Operational Decisions

**Decision**: Use a provider-neutral deployment topology: a TLS-terminated web origin,
a static React bundle, a stateless Spring Boot service, PostgreSQL, and adapter-backed
email/AI integrations. Do not introduce Kubernetes, a broker, or a cache for the initial
release. Keep runtime secrets outside source control and use separate configuration for
development, test, and production.

**Rationale**: This is the smallest topology that supports the approved behavior and
the stated load target, while allowing API instances to scale horizontally later.

**Alternatives considered**: Cloud provider, managed service products, and container
orchestration are intentionally not selected because the specification gives no
hosting constraint.

**Open decisions retained from clarification**: Availability/SLO, backup retention and
recovery objectives, operational observability targets, rate-limit values, and
concurrent-edit UX are not specified. This plan does not invent business targets.
Select these with product/operations before production acceptance. The architecture
includes structured, non-sensitive logs and basic service/worker health signals as
engineering safeguards.
