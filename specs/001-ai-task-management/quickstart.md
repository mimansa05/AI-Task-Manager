# Quickstart Guide: AI-Powered Task Management

## Prerequisites

- **Java**: OpenJDK 21 LTS (`java -version`)
- **Node.js**: Node 20+ / 24 LTS (`node -v`, `npm -v`)
- **Docker** (for local PostgreSQL via `compose.yaml` and backend Testcontainers integration tests)

## 1. Configure Environment Variables

Copy `.env.example` to `.env` at the repository root and set a local database password and secrets:

```bash
cp .env.example .env
cp frontend/.env.example frontend/.env
```

## 2. Start PostgreSQL

```bash
docker compose up -d
```

To stop PostgreSQL:

```bash
docker compose down
```

## 3. Run the Backend (`SPRING_PROFILES_ACTIVE=dev`)

From `backend/`:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

On Windows PowerShell:

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = "dev"
.\mvnw.cmd spring-boot:run
```

Flyway applies `V0__baseline.sql` through `V5__create_ai_consent_and_recommendations.sql` automatically on startup, and exposes the REST API under `http://localhost:8080/api/v1` and readiness probes at `http://localhost:8080/actuator/health`.

## 4. Run the Frontend

From `frontend/`:

```bash
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to `http://localhost:8080`.

## 5. Run Verification Suites

### Backend (unit tests, Testcontainers PostgreSQL integration tests, Checkstyle)

```bash
cd backend
./mvnw verify
```

### Frontend (lint, formatting, Vitest + RTL tests, production build)

```bash
cd frontend
npm run lint
npm run format:check
npm test
npm run build
```

### OpenAPI Contract Lint

```bash
npx --yes @redocly/cli@1.27.1 lint specs/001-ai-task-management/contracts/openapi.yaml
```
