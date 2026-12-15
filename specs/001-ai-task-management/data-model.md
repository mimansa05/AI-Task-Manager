# Data Model: AI-Powered Task Management

**Feature**: [spec.md](./spec.md)  
**Plan**: [plan.md](./plan.md)

PostgreSQL is the source of truth. IDs are UUIDs; persisted instants use
`TIMESTAMPTZ` (UTC). Every user-owned table includes `owner_id`. The authenticated
principal, never a request body, supplies that value.

## Entities

### User

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `email` | VARCHAR(320) | Display form of the email address. |
| `email_normalized` | VARCHAR(320) | Required, unique, case-normalized account identity. |
| `password_hash` | VARCHAR | Argon2id encoded hash; never store the raw password. |
| `email_verified_at` | TIMESTAMPTZ, nullable | Null until verification succeeds. |
| `time_zone` | VARCHAR(64) | IANA zone used when a user enters date/time values. |
| `created_at`, `updated_at` | TIMESTAMPTZ | Audit metadata, not exposed as security evidence. |

### AuthToken

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `user_id` | UUID | Required FK to `User`. |
| `purpose` | ENUM/CHECK | `EMAIL_VERIFICATION` or `PASSWORD_RESET`. |
| `token_hash` | BYTEA | Unique hash of a cryptographically random token; raw token is emailed only. |
| `expires_at` | TIMESTAMPTZ | Required expiry. |
| `consumed_at` | TIMESTAMPTZ, nullable | Set once; prevents reuse. |
| `created_at` | TIMESTAMPTZ | Issuance time. |

### RefreshSession

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `user_id` | UUID | Required FK to `User`. |
| `token_hash` | BYTEA | Unique hash of the opaque refresh token. |
| `expires_at` | TIMESTAMPTZ | Session expiry. |
| `rotated_at`, `revoked_at` | TIMESTAMPTZ, nullable | Rotation and logout/recovery revocation. |
| `created_at` | TIMESTAMPTZ | Session creation time. |

### Category

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `owner_id` | UUID | Required FK to `User`; part of composite unique key. |
| `name` | VARCHAR(60) | Required, trimmed label (1–60 characters). |
| `normalized_name` | VARCHAR(60) | Case-folded, trimmed uniqueness key within one owner (`409 Conflict` on collision). |
| `created_at`, `updated_at` | TIMESTAMPTZ | Category metadata. |

### Task

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key; unique with `owner_id` for same-owner foreign keys. |
| `owner_id` | UUID | Required FK to `User`; never client-authoritative. |
| `category_id` | UUID, nullable | Same-owner FK to `Category`; set null on category deletion. |
| `title` | VARCHAR(200) | Required and non-blank after trimming (1–200 characters). |
| `details` | TEXT, nullable | Optional user-authored task content (max 5,000 characters). |
| `due_at` | TIMESTAMPTZ, nullable | Deadline instant; reminder calculation uses this value. |
| `due_time_zone` | VARCHAR(64), nullable | IANA zone captured when a deadline is entered. |
| `priority` | ENUM/CHECK | `LOW`, `MEDIUM`, or `HIGH` (defaults to `MEDIUM` when omitted). |
| `status` | ENUM/CHECK | `TO_DO`, `IN_PROGRESS`, or `DONE` (defaults to `TO_DO`); no custom values. |
| `completed_at` | TIMESTAMPTZ, nullable | Set while status is `DONE`; cleared if reopened. |
| `created_at`, `updated_at` | TIMESTAMPTZ | Creation and latest update. |
| `version` | INTEGER | Optimistic concurrency version; increment on each edit. |

### TaskStatusEvent

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `owner_id`, `task_id` | UUID | Same-owner FK to `Task`. |
| `from_status` | ENUM/CHECK, nullable | Null for initial status. |
| `to_status` | ENUM/CHECK | New status. |
| `changed_at` | TIMESTAMPTZ | Event time for completion analytics. |

This minimal event record supports period-based completion counts and status-at-period
end calculations. It is not exposed as an audit timeline; events are removed when the
task is permanently deleted.

### ReminderSchedule

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `owner_id`, `task_id` | UUID | Same-owner FK to `Task`. |
| `deadline_generation` | INTEGER | Distinguishes schedules after deadline edits. |
| `kind` | ENUM/CHECK | `BEFORE_24_HOURS` or `AT_DEADLINE`. |
| `scheduled_at` | TIMESTAMPTZ | Exact dispatch instant. |
| `state` | ENUM/CHECK | `PENDING`, `CLAIMED`, `SENT`, `CANCELLED`, or `FAILED`. |
| `lease_until` | TIMESTAMPTZ, nullable | Allows another worker to reclaim abandoned work. |
| `attempt_count` | INTEGER | Retry tracking. |
| `last_error_code` | VARCHAR, nullable | Sanitized operational classification only. |
| `created_at` | TIMESTAMPTZ | Schedule creation time. |

Unique key: `(task_id, deadline_generation, kind)`.

### UserNotification

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `owner_id`, `task_id` | UUID | Same-owner FK; task deletion removes active notifications. |
| `reminder_id` | UUID | Unique FK to `ReminderSchedule`, providing in-app idempotency. |
| `created_at` | TIMESTAMPTZ | In-app notification time. |
| `read_at` | TIMESTAMPTZ, nullable | Null until the owner marks it read. |

### EmailOutbox

| Field | Type | Constraints / purpose |
|---|---|---|
| `id` | UUID | Primary key. |
| `owner_id` | UUID | Required FK to `User`. |
| `task_id` | UUID, nullable | Same-owner FK for task reminders; null for verification/reset mail. |
| `message_type` | ENUM/CHECK | Verification, reset, or deadline reminder template. |
| `dedupe_key` | VARCHAR | Unique key prevents duplicate delivery for one logical message. |
| `protected_payload` | BYTEA | Minimum serialized template data encrypted at rest; token-bearing payload is purged after delivery. |
| `state` | ENUM/CHECK | `PENDING`, `CLAIMED`, `SENT`, or `FAILED`. |
| `attempt_count`, `next_attempt_at` | INTEGER/TIMESTAMPTZ | Bounded retry and backoff. |
| `sent_at` | TIMESTAMPTZ, nullable | Successful provider acceptance time. |
| `last_error_code` | VARCHAR, nullable | Sanitized code; never provider payload or task text. |
| `created_at` | TIMESTAMPTZ | Outbox insertion time. |

### AiConsent

| Field | Type | Constraints / purpose |
|---|---|---|
| `owner_id` | UUID | Primary key and FK to `User`. |
| `disclosure_version` | VARCHAR | Exact disclosure accepted. |
| `consented_at` | TIMESTAMPTZ, nullable | Set on explicit consent. |
| `revoked_at` | TIMESTAMPTZ, nullable | Revocation prevents future provider calls. |

### RecommendationRun and RecommendationItem

`RecommendationRun` records `id`, `owner_id`, `consent_disclosure_version`,
`generated_at`, and a non-sensitive result state. `RecommendationItem` records
`run_id`, `owner_id`, `task_id`, `rank`, concise `reason`, and optional
`dismissed_at`/`selected_at`. Composite owner foreign keys ensure a recommendation
cannot reference another user's task. Store neither raw prompts nor full provider
responses. Hide or remove prior recommendations when consent is revoked.

### Analytics Summary

Do not persist a separate analytics summary initially. Calculate it from the owner's
tasks and status events for the requested range. This avoids stale aggregates at the
specified scale. Completion rate is the percentage of tasks due in the range that are
in `DONE` by the end of the range; return no percentage when the denominator is zero.

## Relationships

- `User` 1—many `Task`, `Category`, `AuthToken`, and `RefreshSession`.
- `User` 1—1 current `AiConsent`; 1—many reminders, notifications, email outbox
  records, and recommendation runs.
- `Category` 0/1—many `Task`; deleting a category sets matching task `category_id` to
  null without deleting the tasks.
- `Task` 1—many `TaskStatusEvent` and `ReminderSchedule`; a reminder can create one
  `UserNotification` and one deduplicated email outbox entry.
- `RecommendationRun` 1—many `RecommendationItem`; every item references a task owned
  by the same user.
- Deleting a task removes its active reminders, notifications, recommendations, and
  status events from user-facing analytics, in keeping with the spec.

## Indexes and Constraints

- Unique index on `User.email_normalized`.
- Unique `(owner_id, normalized_name)` on `Category`.
- Unique `(id, owner_id)` on tenant-owned parent tables and composite FKs for
  `Task`/`Category`, `ReminderSchedule`/`Task`, and recommendation/task relationships.
- Task indexes starting with `owner_id` for status and due-time filters, plus
  `(owner_id, created_at)` for date-range analytics. Confirm with query plans.
- Partial indexes on pending reminder and email-outbox rows by `scheduled_at` or
  `next_attempt_at`.
- Check constraints for priority, status, reminder kind/state, positive attempt
  counts, and `expires_at > created_at`.
- Do not accept `owner_id` from public request bodies. Every read, update, and delete
  uses both the authenticated owner and resource id.

## Lifecycle and Validation

- Tasks may transition between any of the three fixed statuses. Entering `DONE`
  writes a status event; reopening clears the current completion state while retaining
  the minimal status event needed for analytics.
- Task creation requires a non-blank title. Priority and status must be supported
  values. A deadline must include an unambiguous time-zone interpretation.
- On deadline change, increment `deadline_generation`, cancel pending reminders for
  the old generation, and create the two new schedule rows. If created less than 24
  hours before the deadline, create only the due-time reminder.
- Completion and deletion cancel unsent reminders. The worker rechecks task status,
  deadline generation, and ownership immediately before delivery.
- Tokens are random, purpose-bound, hashed at rest, expire, and can be consumed only
  once. A reset request never changes the password until a valid token is redeemed.
- Only an active consent record permits an AI provider call. The exact disclosure
  version is persisted with the consent and recommendation run.

**Approved validation limits**: Task `title` 1–200 chars, task `details` max 5,000 chars, category `name` 1–60 chars (unique case-insensitively per owner), password 12–128 chars, analytics date range max 366 days.
