# 2026-06-07 Verification Evidence

This file records the final local verification results for report writing and GitHub delivery.

## Environment

- Host OS: Windows
- Docker Desktop: running
- Docker Compose entry: `http://localhost:8088`
- k6: `k6.exe v2.0.0`

## Backend Tests

Command:

```powershell
cd backend
.\mvnw.cmd test
```

Result:

- Tests run: 116
- Failures: 0
- Errors: 0
- Skipped: 0

## Docker Health Check

Command:

```powershell
curl.exe -s http://localhost:8088/actuator/health
```

Result:

```json
{"groups":["liveness","readiness"],"status":"UP"}
```

## Smoke Flow

Flow:

1. Register a new user.
2. Query trips.
3. Reserve one ticket for `G1001`.
4. List orders.
5. Pay the generated order.

Result:

```json
{
  "baseUrl": "http://localhost:8088",
  "tripNo": "G1001",
  "availableBeforeReserve": 100,
  "statusBeforePay": "PENDING_PAYMENT",
  "statusAfterPay": "PAID"
}
```

## k6 Pressure Test

Script:

```powershell
k6 run tests/k6/reserve-ticket.js
```

Configuration:

- 100 virtual users
- 30 seconds
- Target API: `POST /api/reservations`
- Expected contention statuses: `200`, `409`, `429`

Result summary:

- Total requests: 20428
- Successful reservation count: 99
- Checks succeeded: 100.00%
- HTTP request failure rate: 0.00%
- Average response time: 146.86 ms
- p90 response time: 163.32 ms
- p95 response time: 174.84 ms
- Max response time: 659.63 ms

Thresholds:

- `http_req_duration p(95)<800`: passed, p95 = 174.84 ms
- `http_req_failed rate<0.20`: passed, rate = 0.00%
- `successful_reservations count>0`: passed, count = 99

## No Oversell Evidence

PostgreSQL query after smoke test plus k6 run:

```sql
select trip.trip_no,
       ticket_inventory.total_quantity,
       ticket_inventory.available_quantity,
       count(reservation.id) as reservations
from ticket_inventory
join trip on trip.id = ticket_inventory.trip_id
left join reservation on reservation.trip_id = trip.id
group by trip.trip_no, ticket_inventory.total_quantity, ticket_inventory.available_quantity;
```

Result:

| trip_no | total_quantity | available_quantity | reservations |
| --- | ---: | ---: | ---: |
| G1001 | 100 | 0 | 100 |

Redis hot stock:

```powershell
docker exec infra-redis-1 redis-cli get stock:trip:1
```

Result:

```text
0
```

Order status count:

| status | count |
| --- | ---: |
| PAID | 1 |
| PENDING_PAYMENT | 99 |

Conclusion: after 100 total reservations against 100 initial tickets, both PostgreSQL inventory and Redis hot stock reached 0, and reservation count did not exceed total inventory.
