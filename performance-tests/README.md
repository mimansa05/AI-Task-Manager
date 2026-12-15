# Performance Tests (NFR-001 / SC-002)

## Target

Under normal operating conditions with up to **100 concurrent active users**, at least **95%** of task-list (`GET /api/v1/tasks`) and Kanban-board (`GET /api/v1/board`) requests must complete within **2,000 ms**.

## Running Locally

1. Start PostgreSQL (`docker compose up -d`) and the backend (`./mvnw spring-boot:run`).
2. Seed or authenticate a verified user and obtain a short-lived JWT access token (`BEARER_TOKEN`).
3. Run the 100-VU k6 workload:

```bash
k6 run -e BASE_URL=http://localhost:8080 -e BEARER_TOKEN="$BEARER_TOKEN" performance-tests/task-board.js
```

## Status in This Environment

- `performance-tests/task-board.js` is defined with explicit `p(95) < 2000` thresholds for both `tasks` and `board` endpoints.
- Live 100-concurrent-user execution was **not executed** in this environment because Docker / PostgreSQL and `k6` are not running locally; execute against a staged PostgreSQL instance before release sign-off.
- Existing PostgreSQL composite indexes (`idx_task_owner_status_due`, `idx_task_owner_created`, `idx_task_owner_category`, `idx_reminder_due_claim`) support the owner-scoped queries without introducing premature caching or message brokers.
