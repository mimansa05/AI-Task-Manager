<!--
Sync Impact Report
Version change: unversioned scaffold -> 1.0.0 (initial adoption)
Modified principles:
- Core Principle 1 -> I. Clean Architecture and SOLID
- Core Principle 2 -> II. Approved Technology and REST Contracts
- Core Principle 3 -> III. Secure-by-Default Authentication
- Core Principle 4 -> IV. Automated Testing and Exception Handling
- Core Principle 5 -> V. Modular, Maintainable Development
Added sections: Additional Constraints; Development Workflow
Removed sections: None
Follow-up TODOs: Confirm the original ratification date.
-->
# AI Task Manager Constitution

## Core Principles

### I. Clean Architecture and SOLID
The backend MUST use clean architecture boundaries that keep domain rules independent of
frameworks, persistence, and delivery concerns. Dependencies MUST point inward toward the
domain. Components MUST follow SOLID principles; abstractions MUST have a clear purpose,
and business rules MUST NOT be coupled directly to Spring, HTTP, or database implementations.
This keeps core behavior testable and allows infrastructure to evolve independently.

### II. Approved Technology and REST Contracts
The backend MUST use Java with Spring Boot, the frontend MUST use React.js, and persistent
application data MUST use PostgreSQL. Client-server communication MUST use REST APIs with
documented request, response, and error formats. API handlers MUST validate inputs and MUST
not expose persistence models as public contracts. Changes to an API contract MUST keep
the frontend and backend compatible or include a documented migration plan.

### III. Secure-by-Default Authentication
Protected API operations MUST require JWT authentication and MUST validate token signature,
expiry, and configured issuer and audience before trusting claims. Authorization MUST be
enforced on the server for every protected operation. Credentials, signing keys, and other
secrets MUST NOT be hardcoded, committed, or exposed in logs; they MUST be supplied through
approved environment-specific secret management. Security-sensitive changes MUST be reviewed
for authentication, authorization, input validation, and data exposure risks.

### IV. Automated Testing and Exception Handling
New and changed business behavior MUST have focused unit tests. Integration tests MUST cover
interactions with the database, API boundaries, and other infrastructure where applicable.
Tests MUST run as part of the project's verification workflow, and failures MUST be resolved
or explicitly reported before a change is accepted. Exceptions MUST be handled through
consistent, centralized mechanisms at application boundaries; API errors MUST use documented
formats and MUST NOT disclose secrets, stack traces, or sensitive internal details to clients.

### V. Modular, Maintainable Development
Code MUST be organized into cohesive, reusable modules with meaningful, consistent names.
Developers MUST prefer the simplest implementation that meets requirements and MUST avoid
unnecessary dependencies. Public behavior and non-obvious operational requirements MUST be
documented and kept current. Changes MUST preserve established behavior unless an intentional
change is documented. These rules reduce maintenance cost and support safe growth.

## Additional Constraints

The application MUST protect user and application data in transit and at rest using
environment-appropriate controls. Database access MUST use parameterized operations or
equivalent safe mechanisms; raw user input MUST NOT be interpolated into database queries.
Database schema changes MUST be managed through reviewed, repeatable migrations. Services
MUST avoid avoidable shared mutable state and MUST support configuration appropriate to
separate development, test, and production environments. Performance or scalability
optimizations MUST be guided by measured needs and MUST preserve correctness and security.

## Development Workflow

Each change MUST be reviewed against the Core Principles and Additional Constraints.
Changes MUST include or update relevant tests and documentation. Before acceptance, the
project's available build, unit-test, and integration-test checks MUST pass; any unavailable
or intentionally skipped check MUST be disclosed with its reason. Reviews MUST verify API
compatibility, error behavior, secret handling, and database migration safety when relevant.

## Governance

This constitution takes precedence over conflicting project practices. Amendments MUST be
reviewed, documented in this file, and accompanied by any required migration guidance.
Constitution versions MUST follow Semantic Versioning: MAJOR for incompatible governance
changes, MINOR for new principles or materially expanded requirements, and PATCH for
clarifications and non-semantic wording changes. Every amendment MUST update the last-amended
date and version. The ratification date records the original adoption date and MUST remain
unchanged in later amendments. Reviews and implementation checks MUST assess compliance with
this constitution; exceptions MUST be explicitly justified, approved, and documented.

**Version**: 1.0.0 | **Ratified**: TODO(RATIFICATION_DATE): confirm original adoption date | **Last Amended**: 2026-12-14
