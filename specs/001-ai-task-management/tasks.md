---
description: "Dependency-ordered implementation tasks for AI-Powered Task Management"
---

# Tasks: AI-Powered Task Management

**Input**: Design documents in `specs/001-ai-task-management/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, and `data-model.md`.
The OpenAPI contract and quickstart guide are created by tasks below because they
are referenced by the plan but are not yet present.

**Tests**: Test tasks are included because the approved specification, constitution,
and user request require unit, integration, and end-to-end coverage. Write story tests
before the corresponding implementation tasks; the new behavior is expected to fail
until implemented.

**Organization**: Tasks are grouped by user story and ordered by priority. `[P]`
identifies work in separate files that can proceed in parallel after listed
prerequisites are complete.

## Format

`- [ ] T### [P?] [US#?] Action, path, dependency, and completion criterion`

## Phase 1: Setup

**Purpose**: Initialize the greenfield backend and frontend projects and local development baseline.

- [X] T001 Create the `backend/` and `frontend/` project roots per `specs/001-ai-task-management/plan.md`; done when both roots exist and match the proposed two-project layout.
- [X] T002 [P] Initialize the Java 25/Spring Boot 4.2 Maven application and wrapper in `backend/pom.xml` and `backend/mvnw`; done when the empty application builds with the wrapper.
- [X] T003 [P] Initialize the React/TypeScript/Vite application in `frontend/package.json` and `frontend/src/main.tsx`; done when the empty frontend builds.
- [X] T004 [P] Add root ignore and editor settings in `.gitignore` and `.editorconfig`; done when build outputs, local environment files, and IDE-specific files are excluded and text formatting is consistent.
- [X] T005 Configure backend formatting and static checks in `backend/pom.xml`; done when the Maven verification lifecycle runs the formatter/checks and reports violations with file locations.
- [X] T006 Configure frontend lint, formatting, and build scripts in `frontend/eslint.config.js` and `frontend/package.json`; done when `npm run lint`, `npm run format:check`, and `npm run build` are defined.
- [X] T007 [P] Add a local PostgreSQL service in `compose.yaml`; done when a developer can start and stop the database using documented compose commands without embedding credentials in the file.

---

## Phase 2: Foundational

**Purpose**: Resolve blocking product/security choices and establish shared data, API, security, and test infrastructure.

**CRITICAL**: Complete this phase before implementing any user story.

- [X] T008 Obtain approval for the task initial status, field-size limits, category-name collision rules, analytics date-range limit, administrative-role scope, and unverified-account access mode; update `specs/001-ai-task-management/spec.md` and `specs/001-ai-task-management/data-model.md`; done when each decision is explicit or explicitly out of scope.
- [X] T009 Obtain approval for password constraints, access/refresh token lifetimes, reset-session invalidation, and login/reset rate limits; record the approved values in `specs/001-ai-task-management/spec.md` and `specs/001-ai-task-management/plan.md`; done when security configuration no longer depends on unstated product values.
- [X] T010 Select a transactional email provider and document its delivery, retry, privacy, and retention requirements in `specs/001-ai-task-management/plan.md`; done when the provider decision and required configuration are recorded, or the owner explicitly approves deferring provider binding.
- [X] T011 Define the versioned REST contract in `specs/001-ai-task-management/contracts/openapi.yaml` for authentication, current-user profile, tasks/board, categories, notifications, AI consent/recommendations, analytics, pagination, and RFC 9457 errors; done when every FR-001 through FR-012 operation has request/response schemas and auth/error responses.
- [X] T012 Create the planned backend package boundaries under `backend/src/main/java/com/aitaskmanager/` and frontend feature/shared roots under `frontend/src/`; done when the domain, application, inbound REST, outbound adapters, bootstrap, and feature areas exist without cross-layer implementation dependencies.
- [X] T013 Configure PostgreSQL connectivity and Flyway in `backend/src/main/resources/application.yml` and `backend/pom.xml`; done when a local PostgreSQL instance accepts an empty versioned migration run and Flyway reports the schema version.
- [X] T014 Configure JWT validation and authenticated-principal mapping in `backend/src/main/java/com/aitaskmanager/bootstrap/security/SecurityConfiguration.java`; done when protected `/api/v1` routes reject missing/invalid tokens and expose only validated subject, issuer, audience, and time claims.
- [X] T015 Add request validation and centralized RFC 9457 error mapping in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/error/RestExceptionHandler.java`; done when validation, authentication, authorization, conflict, not-found, and dependency errors have stable non-sensitive problem responses.
- [X] T016 Add the typed frontend API client and Problem Details mapping in `frontend/src/shared/api/client.ts`; done when requests use `/api/v1`, handle authentication refresh centrally, and expose typed success/error results without storing bearer tokens in local storage.
- [X] T017 Configure backend PostgreSQL Testcontainers and common fixtures in `backend/pom.xml` and `backend/src/test/java/com/aitaskmanager/support/`; done when an integration test can start a clean PostgreSQL database and apply Flyway migrations.
- [X] T018 Add profile-based configuration and a safe variable template in `backend/src/main/resources/application-{dev,test,prod}.yml`, `frontend/.env.example`, and `.env.example`; done when each environment has documented variable names and no real credentials are checked in.
- [X] T019 Add CI checks in `.github/workflows/ci.yml`; done when the workflow runs backend verification, frontend lint/format/build, OpenAPI validation, and migration validation on a change.

**Checkpoint**: Shared contracts, database/test infrastructure, security baseline, and error handling are ready.

---

## Phase 3: User Story 1 - Create an account and securely access tasks (Priority: P1)

**Goal**: Users can register, verify their email, sign in/out, and recover access without exposing account details.

**Independent Test**: Register a new account, verify its email, sign in and out, reset its password, and confirm invalid/expired/reused links are rejected and unknown accounts are not disclosed.

### Tests for User Story 1

- [X] T020 [P] [US1] Write failing auth-use-case tests in `backend/src/test/java/com/aitaskmanager/application/auth/AuthenticationUseCaseTest.java` for normalized registration, verified-account access, one-use verification/reset tokens, and non-enumerating reset responses; done when each scenario fails for the missing behavior.
- [X] T021 [P] [US1] Write failing authentication API integration tests in `backend/src/test/java/com/aitaskmanager/integration/auth/AuthenticationApiTest.java` for register, verify, login, refresh, logout, reset, invalid tokens, and unverified access; done when the tests execute against PostgreSQL and fail for unimplemented endpoints.
- [X] T022 [P] [US1] Write failing auth-page tests in `frontend/src/features/auth/auth.test.tsx` for registration, verification, login, logout, password reset, validation errors, and unavailable-email states; done when the tests cover keyboard-accessible labels and error announcements.
- [X] T023 [P] [US1] Write failing browser journey tests in `frontend/e2e/auth.spec.ts` for verified signup, login/logout, password reset, duplicate-email privacy, and expired/reused reset links; done when each journey has explicit expected user-visible outcomes.

### Implementation for User Story 1

- [X] T024 [P] [US1] Create persistence mappings in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/entity/` for the identity/session entities using [data-model.md](data-model.md): `User.id`, `User.email`, `User.email_normalized`, `User.password_hash`, `User.email_verified_at`, `User.time_zone`, `User.created_at`, `User.updated_at`; `AuthToken.id`, `AuthToken.user_id`, `AuthToken.purpose`, `AuthToken.token_hash`, `AuthToken.expires_at`, `AuthToken.consumed_at`, `AuthToken.created_at`; `RefreshSession.id`, `RefreshSession.user_id`, `RefreshSession.token_hash`, `RefreshSession.expires_at`, `RefreshSession.rotated_at`, `RefreshSession.revoked_at`, `RefreshSession.created_at`; `EmailOutbox.id`, `EmailOutbox.owner_id`, `EmailOutbox.task_id`, `EmailOutbox.message_type`, `EmailOutbox.dedupe_key`, `EmailOutbox.protected_payload`, `EmailOutbox.state`, `EmailOutbox.attempt_count`, `EmailOutbox.next_attempt_at`, `EmailOutbox.sent_at`, `EmailOutbox.last_error_code`, `EmailOutbox.created_at`; keep nullable `EmailOutbox.task_id` as a scalar until Task is introduced in US2; done when mappings preserve each canonical nullability, uniqueness, enum, and same-owner rule.
- [X] T025 [P] [US1] Add `backend/src/main/resources/db/migration/V1__create_identity_and_email_outbox.sql` for `User`, `AuthToken`, `RefreshSession`, and `EmailOutbox`; done when unique normalized email, token-purpose/expiry/use constraints, hashed-token storage, user ownership, outbox deduplication, and encrypted token-bearing payload requirements are represented.
- [X] T026 [US1] Implement user, auth-token, refresh-session, and email-outbox repositories in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/`; done when lookups use normalized email or token hash and never return raw stored tokens.
- [X] T027 [US1] Implement registration, verification, and password-reset use cases in `backend/src/main/java/com/aitaskmanager/application/auth/`; done when passwords use Argon2id, token hashes are single-use/expiring, approved unverified-account access rules are enforced, and reset requests return the same response for known/unknown emails (FR-001–FR-002).
- [X] T028 [US1] Implement JWT issuance and refresh-session rotation/revocation in `backend/src/main/java/com/aitaskmanager/application/auth/TokenService.java`; done when approved unverified-account access rules are enforced, refresh tokens rotate, logout/recovery revokes active sessions, and approved lifetimes come from configuration (FR-001–FR-002).
- [X] T029 [US1] Implement the selected transactional-email adapter and outbox dispatcher in `backend/src/main/java/com/aitaskmanager/adapters/out/email/`; done when verification/reset messages use templates, retry policy is bounded, dedupe keys prevent duplicate sends, and secrets/tokens are never logged.
- [X] T030 [US1] Implement authentication REST endpoints in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/auth/AuthController.java`; done when all auth operations match `contracts/openapi.yaml` and return generic reset/duplicate-account responses (FR-001–FR-002).
- [X] T031 [US1] Implement registration, verification, login, logout, and reset screens in `frontend/src/features/auth/`; done when forms call the typed API client, show validation/error states, and preserve the approved cookie/access-token handling.
- [X] T032 [US1] Run and resolve the User Story 1 auth tests in `backend/src/test/java/com/aitaskmanager/` and `frontend/e2e/auth.spec.ts`; done when unit, integration, frontend, and browser journeys pass without account enumeration or unverified access.

---

## Phase 4: User Story 2 - Create and manage personal tasks (Priority: P1)

**Goal**: A signed-in owner can create, view, edit, and delete tasks with deadlines and priorities.

**Independent Test**: User A creates and edits a task with deadline/priority, sees overdue state where applicable, deletes it, and cannot access User B's task.

### Tests for User Story 2

- [X] T033 [P] [US2] Write failing task use-case tests in `backend/src/test/java/com/aitaskmanager/application/task/TaskUseCaseTest.java` for create/read/update/delete, required title, past deadlines, priority, and owner scoping; done when missing domain behavior fails explicitly.
- [X] T034 [P] [US2] Write failing PostgreSQL repository tests in `backend/src/test/java/com/aitaskmanager/integration/task/TaskRepositoryTest.java` for owner-filtered queries, same-owner references, and optimistic version conflicts; done when tests use the real schema and reject cross-owner results.
- [X] T035 [P] [US2] Write failing task-form/list tests in `frontend/src/features/tasks/tasks.test.tsx` for required title, due date, priority, loading, empty, validation, and request-failure states; done when the UI requirements are asserted without testing implementation internals.
- [X] T036 [P] [US2] Write failing task browser journeys in `frontend/e2e/tasks.spec.ts` for create, edit, delete, overdue display, and cross-user isolation; done when each operation has a user-visible expected result.

### Implementation for User Story 2

- [X] T037 [P] [US2] Create the Task persistence/domain mapping in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/entity/TaskEntity.java` and `backend/src/main/java/com/aitaskmanager/domain/task/Task.java` using [data-model.md](data-model.md): `Task.id`, `Task.owner_id`, `Task.category_id`, `Task.title`, `Task.details`, `Task.due_at`, `Task.due_time_zone`, `Task.priority`, `Task.status`, `Task.completed_at`, `Task.created_at`, `Task.updated_at`, `Task.version`; keep nullable `Task.category_id` without its category FK until Category is introduced in US3; done when field nullability, enum values, required title, versioning, and approved limits match the canonical model.
- [X] T038 [P] [US2] Add `backend/src/main/resources/db/migration/V2__create_tasks.sql` for task ownership, priority/status checks, nullable deadline/category, and `(id, owner_id)` uniqueness; done when Flyway applies the migration and PostgreSQL rejects invalid status/priority and owner references.
- [X] T039 [US2] Implement task repositories with owner-scoped reads/writes in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/TaskRepository.java`; done when every method requires both authenticated owner id and task id and stale versions cannot overwrite newer data (FR-004, FR-012).
- [X] T040 [US2] Implement task create/update/delete and overdue use cases in `backend/src/main/java/com/aitaskmanager/application/task/`; done when title/field validation, owner checks, completion/deletion side effects, and due-time handling follow the approved specification (FR-003–FR-004, FR-008).
- [X] T041 [US2] Implement task REST list/detail/create/update/delete endpoints in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/task/TaskController.java`; done when filters, pagination, validation errors, owner-safe not-found responses, and optimistic conflict responses match `contracts/openapi.yaml` (FR-003–FR-004, FR-012).
- [X] T042 [US2] Implement task list, detail, and create/edit forms in `frontend/src/features/tasks/`; done when the UI uses the API client and presents required-field, empty, loading, overdue, and failure states (FR-003–FR-004, FR-008).
- [X] T043 [US2] Run and resolve User Story 2 tests in `backend/src/test/java/com/aitaskmanager/` and `frontend/e2e/tasks.spec.ts`; done when CRUD and two-user isolation scenarios pass and deleted tasks are absent from active views (FR-004, SC-004).

---

## Phase 5: User Story 3 - Organize tasks by category and status (Priority: P1)

**Goal**: Owners can manage categories and move tasks between the three fixed Kanban statuses.

**Independent Test**: Create a category and task, assign the category, move the task through statuses, delete the category, and verify the task remains uncategorized and all views agree.

### Tests for User Story 3

- [X] T044 [P] [US3] Write failing category/status use-case tests in `backend/src/test/java/com/aitaskmanager/application/board/BoardUseCaseTest.java` for category CRUD, three allowed statuses, transitions, and deletion semantics; done when unimplemented cases fail.
- [X] T045 [P] [US3] Write failing persistence tests in `backend/src/test/java/com/aitaskmanager/integration/board/BoardRepositoryTest.java` for same-owner category links, status events, and category deletion; done when PostgreSQL constraints reject cross-owner links.
- [X] T046 [P] [US3] Write failing category/board UI tests in `frontend/src/features/board/board.test.tsx` for fixed columns, category assignment, status changes, and keyboard-accessible controls; done when all three statuses and the category empty state are covered.
- [X] T047 [P] [US3] Write failing browser journeys in `frontend/e2e/board.spec.ts` for category create/rename/delete and moving a task across Kanban columns; done when deleted-category tasks remain visible as uncategorized.

### Implementation for User Story 3

- [X] T048 [P] [US3] Create Category and TaskStatusEvent mappings in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/entity/` using [data-model.md](data-model.md): `Category.id`, `Category.owner_id`, `Category.name`, `Category.normalized_name`, `Category.created_at`, `Category.updated_at`; `TaskStatusEvent.id`, `TaskStatusEvent.owner_id`, `TaskStatusEvent.task_id`, `TaskStatusEvent.from_status`, `TaskStatusEvent.to_status`, `TaskStatusEvent.changed_at`; done when canonical ownership, uniqueness, nullable, and status constraints are represented.
- [X] T049 [P] [US3] Add `backend/src/main/resources/db/migration/V3__create_categories_and_status_events.sql` with category uniqueness, status-event history, Task/category composite ownership constraints, and category-delete-to-uncategorized behavior; done when all relationships match `data-model.md`.
- [X] T050 [US3] Implement category management and status-transition use cases in `backend/src/main/java/com/aitaskmanager/application/board/`; done when only To Do/In Progress/Done are accepted, task completion events are recorded, and deleting a category preserves its tasks (FR-005–FR-006).
- [X] T051 [US3] Implement category CRUD and board/status REST endpoints in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/board/`; done when every route is owner-scoped and request/response shapes match `contracts/openapi.yaml` (FR-006–FR-007, FR-012).
- [X] T052 [P] [US3] Implement category controls and the three-column board in `frontend/src/features/board/`; done when status/category values are displayed consistently and status changes are operable by keyboard (FR-005–FR-007, NFR-003).
- [X] T053 [US3] Connect category and board components to the typed API client in `frontend/src/features/board/`; done when category edits, status changes, empty/loading/error states, and stale-update messages are handled.
- [X] T054 [US3] Run and resolve User Story 3 tests in `backend/src/test/java/com/aitaskmanager/` and `frontend/e2e/board.spec.ts`; done when category ownership, status transitions, board display, and deletion behavior pass (SC-004).

---

## Phase 6: User Story 4 - Receive deadline notifications (Priority: P2)

**Goal**: Incomplete tasks generate in-app and email reminders 24 hours before and at the deadline.

**Independent Test**: Schedule reminders for an incomplete task, verify both channels, then edit/complete/delete the task and confirm stale reminders are suppressed.

### Tests for User Story 4

- [X] T055 [P] [US4] Write failing reminder-scheduling unit tests in `backend/src/test/java/com/aitaskmanager/application/reminder/ReminderScheduleTest.java` for the two reminder times, local time-zone conversion, deadlines less than 24 hours away, and past deadlines; done when each boundary is covered.
- [X] T056 [P] [US4] Write failing worker/outbox integration tests in `backend/src/test/java/com/aitaskmanager/integration/reminder/ReminderWorkerTest.java` for duplicate claims, retries, edits, completion, deletion, and 5-minute dispatch measurement; done when PostgreSQL-backed tests expose missing idempotency.
- [X] T057 [P] [US4] Write failing notification-panel tests in `frontend/src/features/notifications/notifications.test.tsx` for unread/read, empty, delayed, and unavailable states; done when reminder contents and errors are accessible.
- [X] T058 [P] [US4] Write failing reminder browser journeys in `frontend/e2e/reminders.spec.ts` using a controlled clock and fake email adapter; done when scheduled, cancelled, and changed-deadline cases have observable expected outcomes.

### Implementation for User Story 4

- [X] T059 [P] [US4] Create ReminderSchedule and UserNotification mappings in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/entity/` using [data-model.md](data-model.md): `ReminderSchedule.id`, `ReminderSchedule.owner_id`, `ReminderSchedule.task_id`, `ReminderSchedule.deadline_generation`, `ReminderSchedule.kind`, `ReminderSchedule.scheduled_at`, `ReminderSchedule.state`, `ReminderSchedule.lease_until`, `ReminderSchedule.attempt_count`, `ReminderSchedule.last_error_code`, `ReminderSchedule.created_at`; `UserNotification.id`, `UserNotification.owner_id`, `UserNotification.task_id`, `UserNotification.reminder_id`, `UserNotification.created_at`, `UserNotification.read_at`; done when unique generation/kind, same-owner, and delivery-state constraints match the model.
- [X] T060 [P] [US4] Add `backend/src/main/resources/db/migration/V4__create_reminder_schedules_and_notifications.sql` for reminders/notifications and the same-owner `EmailOutbox.task_id` relationship; done when old deadline generations can be cancelled and duplicate reminder records are rejected.
- [X] T061 [US4] Implement reminder scheduling, cancellation, and due-time calculation in `backend/src/main/java/com/aitaskmanager/application/reminder/`; done when creation, deadline edits, completion, deletion, time zones, and the less-than-24-hour rule match FR-009.
- [X] T062 [US4] Implement the leased reminder/outbox worker in `backend/src/main/java/com/aitaskmanager/adapters/out/email/ReminderOutboxWorker.java`; done when PostgreSQL claims are idempotent, transient failures use bounded retries, and each eligible reminder creates one in-app and one email delivery.
- [X] T063 [US4] Implement notification list/read REST endpoints in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/notification/NotificationController.java`; done when responses contain only the authenticated user's notifications and conform to `contracts/openapi.yaml`.
- [X] T064 [US4] Implement the notification panel and typed API integration in `frontend/src/features/notifications/`; done when unread/read, empty, retry, and unavailable states are accessible and reflect the server's data.
- [X] T065 [US4] Run and resolve User Story 4 tests in `backend/src/test/java/com/aitaskmanager/` and `frontend/e2e/reminders.spec.ts`; done when at least 95% of eligible reminders dispatch within 5 minutes in the defined test profile (NFR-002, SC-003).

---

## Phase 7: User Story 5 - Get AI-based task recommendations (Priority: P2)

**Goal**: Consenting users receive explained recommendations based only on their own incomplete tasks.

**Independent Test**: With consent, request recommendations for one account and confirm the ranked task ids belong to that account; without or after consent, confirm no task content is sent externally.

### Tests for User Story 5

- [X] T066 [P] [US5] Write failing recommendation-use-case tests in `backend/src/test/java/com/aitaskmanager/application/recommendation/RecommendationUseCaseTest.java` for consent gating, candidate filtering, response validation, dismissal, and revocation; done when no provider call occurs without active consent.
- [X] T067 [P] [US5] Write failing AI-adapter integration tests in `backend/src/test/java/com/aitaskmanager/integration/recommendation/AiGatewayTest.java` with a fake provider for timeout, invalid task ids, malformed results, and provider failure; done when the fake proves task changes are never applied automatically.
- [X] T068 [P] [US5] Write failing recommendation UI tests in `frontend/src/features/recommendations/recommendations.test.tsx` for disclosure, consent, revoke, ranked results, dismissal, and unavailable states; done when all states are keyboard-accessible.
- [X] T069 [P] [US5] Write failing browser journeys in `frontend/e2e/recommendations.spec.ts` for no-consent, consented, revoked-consent, and provider-unavailable paths; done when task content is never submitted before consent.

### Implementation for User Story 5

- [X] T070 [P] [US5] Create AiConsent, RecommendationRun, and RecommendationItem mappings in `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/entity/` using [data-model.md](data-model.md): `AiConsent.owner_id`, `AiConsent.disclosure_version`, `AiConsent.consented_at`, `AiConsent.revoked_at`; `RecommendationRun.id`, `RecommendationRun.owner_id`, `RecommendationRun.consent_disclosure_version`, `RecommendationRun.generated_at`, `RecommendationRun.result_state`; `RecommendationItem.run_id`, `RecommendationItem.owner_id`, `RecommendationItem.task_id`, `RecommendationItem.rank`, `RecommendationItem.reason`, `RecommendationItem.dismissed_at`, `RecommendationItem.selected_at`; done when same-owner and consent-version relationships are enforced.
- [X] T071 [P] [US5] Add `backend/src/main/resources/db/migration/V5__create_ai_consent_and_recommendations.sql`; done when consent state, disclosure version, ranked items, and same-owner task references match `data-model.md`.
- [X] T072 [P] [US5] Obtain approval for an AI provider and record its data-retention/processing terms in `specs/001-ai-task-management/plan.md`; done when the provider can receive only the fields listed in the user's accepted disclosure and no account identifier.
- [X] T073 [US5] Implement the consent-gated AI adapter and recommendation use case in `backend/src/main/java/com/aitaskmanager/adapters/out/ai/` and `backend/src/main/java/com/aitaskmanager/application/recommendation/`; done when only eligible owner tasks are sent after consent and provider results are limited to submitted task ids (FR-010, NFR-004).
- [X] T074 [US5] Implement AI-consent and recommendation REST endpoints in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/recommendation/`; done when consent disclosure, grant/revoke, generate/list, dismiss, and select operations match `contracts/openapi.yaml` without implicit task mutation.
- [X] T075 [US5] Implement the consent disclosure and recommendation views in `frontend/src/features/recommendations/`; done when the exact data disclosure precedes consent, revoked users see recommendations unavailable, and explanations are displayed without exposing provider payloads.
- [X] T076 [US5] Run and resolve User Story 5 tests in `backend/src/test/java/com/aitaskmanager/` and `frontend/e2e/recommendations.spec.ts`; done when consented recommendations are owner-scoped and no AI call occurs before consent or after revocation (FR-010, SC-004–SC-005).

---

## Phase 8: User Story 6 - Review productivity analytics (Priority: P3)

**Goal**: Users see task creation, completion, completion rate, and overdue counts for their own selected date range.

**Independent Test**: Create, complete, reopen, and overdue tasks across dates, request analytics for multiple ranges, and confirm values are isolated to the signed-in owner.

### Tests for User Story 6

- [X] T077 [P] [US6] Write failing analytics calculation tests in `backend/src/test/java/com/aitaskmanager/application/analytics/AnalyticsServiceTest.java` for event dates, due-date denominator, end-of-range status, zero denominator, and overdue definition; done when calculations match FR-011 exactly.
- [X] T078 [P] [US6] Write failing PostgreSQL analytics tests in `backend/src/test/java/com/aitaskmanager/integration/analytics/AnalyticsRepositoryTest.java` for date boundaries, status history, deleted tasks, time zones, and owner isolation; done when queries return no cross-user rows.
- [X] T079 [P] [US6] Write failing analytics UI tests in `frontend/src/features/analytics/analytics.test.tsx` for the default 30-day range, selectable range, unavailable completion rate, zero values, and error states; done when each displayed measure has an accessible label.

### Implementation for User Story 6

- [X] T080 [US6] Implement owner-scoped analytics queries in `backend/src/main/java/com/aitaskmanager/application/analytics/AnalyticsService.java` and `backend/src/main/java/com/aitaskmanager/adapters/out/persistence/AnalyticsRepository.java`; done when tasks-created/completed, due-date completion rate, and overdue metrics follow FR-011 without a separate stored aggregate.
- [X] T081 [US6] Implement the analytics REST endpoint in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/analytics/AnalyticsController.java`; done when default/selected ranges, date validation, time-zone interpretation, and zero-denominator responses match `contracts/openapi.yaml`.
- [X] T082 [US6] Implement the analytics dashboard and date-range controls in `frontend/src/features/analytics/`; done when measures update from the API and empty, unavailable, loading, and error states are distinct.
- [X] T083 [US6] Integrate the analytics API and run the User Story 6 browser flow in `frontend/e2e/analytics.spec.ts`; done when the displayed metrics match seeded account-owned data for default and selected ranges (SC-006).

---

## Phase 9: Polish and Cross-Cutting Concerns

**Purpose**: Complete cross-story security, reliability, accessibility, performance, deployment, and documentation work.

- [X] T084 [P] Add production container build files in `backend/Dockerfile` and `frontend/Dockerfile`; done when both artifacts build reproducibly without embedding secrets or development dependencies in runtime layers.
- [X] T085 Create provider-neutral deployment guidance in `deploy/README.md`; done when TLS ingress, static frontend, Spring Boot service, PostgreSQL, migrations, secret injection, and environment separation are documented without assuming a cloud vendor.
- [X] T086 Obtain product/operations decisions for availability, backup retention, recovery point/time, alert thresholds, and concurrent-edit UX; update `specs/001-ai-task-management/spec.md` and `specs/001-ai-task-management/plan.md`; done when production acceptance has explicit approved targets or an explicit deferral.
- [X] T087 Add non-sensitive health/operational signals in `backend/src/main/java/com/aitaskmanager/bootstrap/observability/`; done when API latency, reminder lag, email failures, and AI dependency errors can be observed without logging task content, tokens, or provider payloads.
- [X] T088 [P] Add the 100-concurrent-user workload in `performance-tests/task-board.js`; done when the test measures task-list/board readiness and reports the 95th-percentile result against NFR-001 and SC-002.
- [ ] T089 Run the performance workload and tune only measured bottlenecks in `performance-tests/README.md` and relevant query/index files; done when 95% of views are ready within 2 seconds at 100 concurrent users or the unmet target is reported for decision (NFR-001).
- [X] T090 Review and close keyboard and accessible-name gaps in `frontend/src/features/` and record results in `docs/accessibility-review.md`; done when every core workflow meets NFR-003 and unresolved exceptions are documented.
- [ ] T091 Run cross-story authorization/privacy tests in `backend/src/test/java/com/aitaskmanager/integration/security/` and `frontend/e2e/security.spec.ts`; done when no user can view/change another user's tasks or related resources and no AI request bypasses consent (FR-012, NFR-004, SC-004).
- [X] T092 Create the implementation quickstart in `specs/001-ai-task-management/quickstart.md`; done when prerequisites, local database startup, backend/frontend commands, test commands, and expected results are documented from the actual project scripts.
- [ ] T093 Execute the quickstart and complete verification in `specs/001-ai-task-management/quickstart.md` and `.github/workflows/ci.yml`; done when setup, migrations, backend/frontend checks, contract validation, and all story journeys pass or remaining failures are documented.

---

## Convergence Remediation Tasks (Identified 2026-12-15)

- [ ] T094 [US2] Add deadline (`dueAt`/`clearDueAt`) and category (`categoryId`/`clearCategory`) edit controls plus category/overdue/search filters in `frontend/src/features/tasks/TasksPage.tsx` and update `frontend/src/features/tasks/tasks.test.tsx`; done when users can edit and filter every task field required by FR-003, US2 Scenario 2, and `openapi.yaml`.
- [ ] T095 [US5] Populate `taskTitle`, `taskPriority`, `taskStatus`, and `taskDueAt` when returning `RecommendationItemResponse` from `POST /api/v1/ai/recommendations/items/{itemId}/dismiss` and `/select` in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/recommendation/RecommendationController.java`; done when choosing or dismissing an item preserves task metadata per `openapi.yaml` and `RecommendationsPage.tsx`.
- [ ] T096 [US2] [US3] Default omitted `dueTimeZone` on task create/update to the authenticated owner's `User.time_zone` in `backend/src/main/java/com/aitaskmanager/adapters/in/rest/task/TaskController.java`, add `@Min(0)` on `version` in `TaskController` and `BoardController`, and verify task ownership before invoking delete observers in `backend/src/main/java/com/aitaskmanager/application/task/TaskService.java`.
- [ ] T097 [US6] Exclude tasks created after `rangeEndInclusive` from `tasksDueCompletedByEnd` fallback in `backend/src/main/java/com/aitaskmanager/application/analytics/AnalyticsService.java` and add regression coverage in `backend/src/test/java/com/aitaskmanager/application/analytics/AnalyticsServiceTest.java`.
- [ ] T098 [US1] [US3] Expose user profile time-zone updates (`PATCH /api/v1/users/me`) in `frontend/src/features/auth/authApi.ts` and `frontend/src/app/App.tsx`, and add category/priority board filters (`GET /api/v1/board`) in `frontend/src/features/board/BoardPage.tsx`.

---

## Dependencies and Execution Order

### Explicit Task Dependencies

- T001 has no prerequisites. T002, T003, T004, and T007 depend on T001; T005 depends on T002; T006 depends on T003.
- T008-T010 depend on Phase 1. T011 depends on T008-T010. T012 depends on T002-T003; T013 depends on T002 and T007; T014 depends on T002, T009, T011, and T012; T015 depends on T002, T011-T012, and T014; T016 depends on T003, T011, and T012; T017 depends on T002, T003, and T013; T018 depends on T002 and T003; T019 depends on T005-T006, T011, T013, T017, and T018.
- US1: T020-T023 depend on T019; T024-T025 follow the test specifications and may run in parallel; T026 depends on T024-T025; T027 depends on T026; T028 depends on T026-T027; T029 depends on T010, T024-T025, and T027-T028; T030 depends on T027-T029; T031 depends on T030; T032 depends on T031.
- US2: T033-T036 depend on T032; T037-T038 follow the test specifications and may run in parallel; T039 depends on T037-T038; T040 depends on T039; T041 depends on T040; T042 depends on T041; T043 depends on T041-T042.
- US3: T044-T047 depend on T043; T048-T049 follow the test specifications and may run in parallel; T050 depends on T048-T049; T051 depends on T050; T052 depends on T051; T053 depends on T052; T054 depends on T051-T053.
- US4: T055-T058 depend on T054; T059-T060 follow the test specifications and may run in parallel; T061 depends on T059-T060; T062 depends on T061 and T010; T063 depends on T062 and T011; T064 depends on T063; T065 depends on T064.
- US5: T066-T069 depend on T054; T070-T071 follow the test specifications and may run in parallel; T072 depends on T054 and the approved AI disclosure in `spec.md`, and can proceed alongside T066-T071; T073 depends on T070-T072; T074 depends on T073 and T011; T075 depends on T074; T076 depends on T074-T075.
- US6: T077-T079 depend on T054; T080 depends on T037, T048, T077, and T078; T081 depends on T080 and T011; T082 depends on T081; T083 depends on T081-T082.
- Polish: T084 and T088 depend on Phase 1; T085 and T087 depend on T086 and the selected stories; T086 resolves pending operational decisions; T089 depends on T043, T053, and T088; T090-T091 depend on the implemented core UI/security stories (T032, T043, T054, T065, T076, T083); T092 depends on T084-T085 and completed commands; T093 depends on T032, T043, T054, T065, T076, T083, and T079-T092.

### Phase Dependencies

- **Phase 1 Setup**: T001 begins the work. Backend and frontend bootstraps (T002-T003), root configuration (T004), and local database (T007) can proceed in parallel after T001.
- **Phase 2 Foundational**: T008-T010 resolve approved values and provider constraints; T011 finalizes the contract; T012-T019 establish shared code, database, security, error, client, test, configuration, and CI foundations. All user stories depend on this phase.
- **User stories**: Work in priority order P1 (US1-US3), P2 (US4-US5), then P3 (US6). Dependencies below reflect shared data/auth requirements; parallelism begins only after prerequisites finish.
- **Phase 9 Polish**: Depends on the desired user stories and their test tasks.

### User Story Dependency Graph

```text
Setup -> Foundational -> US1 (P1) -> US2 (P1) -> US3 (P1)
                                             ├-> US4 (P2)
                                             ├-> US5 (P2)
                                             └-> US6 (P3)
US4, US5, and US6 can proceed in parallel after US3 when staffing permits.
Polish/deployment acceptance depends on all selected stories.
```

- **US1** depends on the Foundational phase and approved auth/email decisions (T008-T019).
- **US2** depends on US1 for verified-user authentication and owner identity.
- **US3** depends on US1 and US2 because categories/statuses/board operate on owned tasks.
- **US4** depends on US1-US3 for email, task deadlines, completion state, and owner isolation.
- **US5** depends on US1-US3 for consent, owned task candidates, and status/priority data; AI provider approval is T072.
- **US6** depends on US1-US3 for owned tasks and status-event history.

### Parallel Opportunities

- Setup: T002, T003, T004, and T007 after T001; T005 follows backend bootstrap and T006 follows frontend bootstrap.
- Each user story's independent unit, integration, and frontend test files are marked `[P]`.
- Within stories, persistence mappings and SQL migration files are marked `[P]` where neither depends on the other; service/API work follows both.
- After US3, US4, US5, and US6 are independent feature branches except for shared final integration.

### Parallel Example: User Story 2

After Phase 2 and US1 are complete, start the story's separate test specifications together:

```text
T033 Task-use-case tests: backend/src/test/java/com/aitaskmanager/application/task/TaskUseCaseTest.java
T034 PostgreSQL repository tests: backend/src/test/java/com/aitaskmanager/integration/task/TaskRepositoryTest.java
T035 Frontend task tests: frontend/src/features/tasks/tasks.test.tsx
T036 Task browser journeys: frontend/e2e/tasks.spec.ts
```

After those tests are written, T037 and T038 can be implemented in parallel; repository/service work and UI work proceed after their respective prerequisites.

### Parallel Examples: Other User Stories

- **US1**: Start T020-T023 together. After their test specifications, T024 and T025 can proceed in parallel.
- **US3**: Start T044-T047 together. After their test specifications, T048 and T049 can proceed in parallel.
- **US4**: Start T055-T058 together. After their test specifications, T059 and T060 can proceed in parallel.
- **US5**: Start T066-T069 together. T070, T071, and provider approval T072 can proceed in parallel after their stated prerequisites.
- **US6**: Start T077-T079 together; backend calculation/query work and frontend test specification are independent until API integration.

## MVP and Incremental Delivery

### Recommended First Useful MVP

Deliver **US1 + US2 + US3**: account access, personal task CRUD, and categories/status/Kanban. US1 alone proves identity flows but does not deliver a usable task manager. Defer reminders, AI recommendations, and analytics (US4-US6) to follow-on increments.

### Incremental Order

1. Complete setup and foundational decisions/infrastructure.
2. Deliver US1 and verify account verification, login, reset, and ownership boundaries.
3. Deliver US2, then US3; this is the first useful end-user MVP.
4. Deliver US4 reminders and US5 AI recommendations independently after US3.
5. Deliver US6 analytics after status history is available.
6. Complete operational, security, accessibility, performance, deployment, and quickstart tasks.

## Notes

- Every task uses the required checkbox, sequential ID, optional `[P]`, story label for story work, and a concrete file path.
- Requirement references are included on story implementation and test tasks.
- Implementing tasks cite canonical constrained fields using `data-model.md` and exact `Entity.field` names.
- Test tasks are intentionally ordered before their story implementation; they are not implementation-completion claims.
- Task decisions update approved design artifacts before code is written; this task list does not start implementation.
