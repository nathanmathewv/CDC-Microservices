# CDC Microservices (Java, Debezium, Kafka)

This is a concrete, real-life demo:

- **HR Profile Service** (Java): receives REST calls and writes employee data to MySQL (`hr_db.employee_profile`).
- **Debezium CDC**: captures row-level MySQL binlog changes directly from database.
- **Kafka**: carries CDC events to consumers.
- **Payroll Sync Service** (Java): consumes CDC events, prints highlighted logs, and performs business action by syncing to `payroll_db.payroll_ledger`.
- **Dozzle Log Viewer**: web UI to read logs from all containers.

No code-level event publishing is used for CDC. Everything is captured from DB changes.

## Architecture flow

`curl -> hr-profile-service -> MySQL (employee_profile) -> Debezium -> Kafka topic -> payroll-sync-service -> payroll_ledger`

## Prerequisites

- Docker Desktop running on macOS.

## 1) Start full environment (Kafka + Debezium installation via containers)

```bash
docker compose up -d --build
```

Check status:

```bash
docker compose ps
```

## 2) Verify Debezium connector

```bash
curl http://localhost:8083/connectors
curl http://localhost:8083/connectors/mysql-hr-connector/status
```

CDC topic used:

- `hrcdc.hr_db.employee_profile`

## 3) Test one manual request

```bash
curl -X POST http://localhost:8081/api/v1/employees \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Aarav Menon",
    "email": "aarav@example.com",
    "department": "Engineering",
    "salary": 95000
  }'
```

## 4) Run real-time 20 second simulation

```bash
bash ./scripts/realtime-traffic-20s.sh
```

This generates create/update/delete changes over ~20 seconds.

## 5) Read logs (highlighted CDC vs action logs)

### Option A: Terminal logs

```bash
docker compose logs -f payroll-sync-service
```

You’ll see two distinct log types:

- `\u001B[95m[CDC-CHANGE]\u001B[0m` (highlighted): raw change event from Debezium/Kafka.
- `\u001B[92m[PAYROLL-ACTION]\u001B[0m` (highlighted): actual business action taken by payroll service.

### Option B: Web log environment

Open:

- http://localhost:8088

Then choose containers like `payroll-sync-service`, `hr-profile-service`, `cdc-connect`.

## Business action implemented in second service

On CDC create/update:

- Upsert into `payroll_db.payroll_ledger`
- Compute payroll status:
  - salary >= 100000 -> `REVIEW_REQUIRED`
  - salary < 100000 -> `AUTO_APPROVED`

On CDC delete:

- Mark ledger entry as historical (`deleted_at` set)

## Useful commands

Stop stack:

```bash
docker compose down
```

Fresh restart (removes DB volumes):

```bash
docker compose down -v
docker compose up -d --build
```

## Project structure

```text
.
├── docker-compose.yml
├── infra
│   ├── mysql-init/01-init.sql
│   └── register-mysql-connector.sh
├── scripts
│   └── realtime-traffic-20s.sh
└── services
    ├── hr-profile-service
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/main
    └── payroll-sync-service
        ├── Dockerfile
        ├── pom.xml
        └── src/main
```