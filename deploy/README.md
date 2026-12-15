# Deployment Guidance (Provider-Neutral)

This application deploys as a **same-origin TLS web application** consisting of two runtime components and one PostgreSQL database:

1. **TLS Ingress / Reverse Proxy**: Terminates HTTPS and serves both the static React bundle and `/api/v1/*` on the same origin (preventing cross-origin cookie issues for the `HttpOnly`, `SameSite=Strict` refresh cookie).
2. **Frontend (`frontend/Dockerfile`)**: Static Vite/React bundle served by Nginx (or any static web server/CDN) with `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and a strict Content Security Policy.
3. **Backend (`backend/Dockerfile`)**: Spring Boot 4.1.0 modular monolith running on Java 21 JRE with externalized environment secrets and Flyway schema migrations.
4. **PostgreSQL 17+**: Encrypted at rest, TLS connections (`sslmode=require`), restricted network access, least-privilege runtime DB role, and scheduled backups.

## Environment Separation & Secret Injection

- Never embed credentials in images, `compose.yaml`, or repository files.
- Activate `SPRING_PROFILES_ACTIVE=prod` in production (`application-prod.yml`).
- Supply secrets via your runtime secret manager:
  - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
  - `JWT_SIGNING_SECRET` (minimum 32-byte high-entropy random secret)
  - `OUTBOX_ENCRYPTION_KEY` (minimum 32-byte high-entropy random secret)
  - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `EMAIL_DELIVERY_ENABLED=true`
  - `AI_ENABLED`, `AI_BASE_URL`, `AI_API_KEY`, `AI_MODEL` (optional; keep `AI_ENABLED=false` until provider terms are approved for the target environment)
  - `APP_BASE_URL=https://your-domain.example` and `COOKIE_SECURE=true`

## Database Migrations

- Run Flyway migrations (`backend/src/main/resources/db/migration/V0..V5`) as a controlled pre-traffic release step using a migration-capable role, then run the application service with a least-privilege DML role.

## Health & Operational Signals

- Liveness / Readiness: `GET /actuator/health/liveness` and `GET /actuator/health/readiness`.
- Metrics: `GET /actuator/metrics` (non-sensitive counters/timers for HTTP latency, `atm.reminders.dispatched`, `atm.reminders.lag`, `atm.email.failures`, `atm.ai.errors`).
- Production availability, backup retention, RPO/RTO, and alert-threshold SLAs are deferred to pre-release operations sign-off per `specs/001-ai-task-management/plan.md`.
