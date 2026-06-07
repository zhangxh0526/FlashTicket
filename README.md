# FlashTicket

FlashTicket is a small high-concurrency ticket reservation system. It has a Spring Boot backend, a Vue/Vite frontend, PostgreSQL persistence, Redis-backed inventory reservation for the deployment profile, JWT authentication, order payment, and an admin trip creation API.

## Local Backend

Run the backend test suite from the backend directory:

```powershell
cd backend
.\mvnw.cmd test
```

For local non-test runtime, provide a JWT secret explicitly. It must be at least 32 characters. The development profile contains a local-only secret:

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = "dev"
.\mvnw.cmd spring-boot:run
```

## Local Frontend

Run frontend commands from the frontend directory:

```powershell
cd frontend
npm install
npm run dev
npm run build
```

The Vite dev server proxies `/api` to `http://localhost:8080`.

## Docker Deployment

Prerequisite: Docker Desktop with Docker Compose.

Set a JWT secret before starting the stack:

```powershell
$env:POSTGRES_PASSWORD = "replace-with-a-database-password"
$env:FLASHTICKET_JWT_SECRET = "replace-with-at-least-32-characters"
cd infra
docker compose up --build
```

The frontend and proxied API are available at `http://localhost:8088`. The nginx container serves the Vite build, falls back to `index.html` for SPA routes, proxies `/api/` to the backend, and proxies `/actuator/health`.

The compose stack starts:

- `postgres` with database and user `flashticket`; `POSTGRES_PASSWORD` is required
- `redis`
- `backend` with `SPRING_PROFILES_ACTIVE=redis`
- `frontend` nginx on host port `8088`

## Pressure Test

Install k6, start the Docker stack, register or log in a user, then run the reservation test from the repository root. On Windows, k6 can be installed with `winget install --id GrafanaLabs.k6 --exact`. `TOKEN` must be a JWT for a normal user.

```powershell
$env:BASE_URL = "http://localhost:8088"
$env:TOKEN = "<jwt-from-register-or-login>"
k6 run tests/k6/reserve-ticket.js
```

The script posts to `/api/reservations` using `tripId` 1 and unique idempotency keys with 100 VUs for 30 seconds. Status codes `200`, `409`, and `429` are treated as expected under contention, but the run fails if no 2xx reservation succeeds. Override the trip with `$env:TRIP_ID = "2"` if needed.

The latest local verification notes are in `docs/report/verification-2026-06-07.md`, including Docker health, smoke flow, k6 output, and no-oversell database/Redis evidence.

## Demo Flow

Use `http://localhost:8088` for the UI or the same host for API calls.

1. Register or log in: `POST /api/auth/register` or `POST /api/auth/login` with `{"username":"demo","password":"secret12"}`.
2. List trips: `GET /api/trips`.
3. Reserve a ticket: `POST /api/reservations` with a bearer token and `{"tripId":1,"idempotencyKey":"demo-1"}`.
4. Pay for the returned order: `POST /api/orders/{orderNo}/pay`.
5. Admin create trip: promote an existing demo user, log in again, then call `POST /api/admin/trips`.

From the `infra` directory, a Docker demo role promotion can be done with:

```powershell
docker compose exec postgres psql -U flashticket -d flashticket -c "update app_user set role='ADMIN' where username='demo';"
```

Example admin trip payload:

```json
{
  "tripNo": "G2002",
  "fromStationCode": "SHA",
  "toStationCode": "HZD",
  "departAt": "2026-06-16T09:00:00Z",
  "arriveAt": "2026-06-16T10:30:00Z",
  "totalQuantity": 100
}
```
