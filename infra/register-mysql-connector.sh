#!/bin/sh
set -e

echo "[connector-init] Waiting for Kafka Connect API..."
until curl -s http://connect:8083/connectors > /dev/null; do
  sleep 2
done

echo "[connector-init] Registering Debezium MySQL connector..."

curl -s -X PUT http://connect:8083/connectors/mysql-hr-connector/config \
  -H "Content-Type: application/json" \
  -d '{
    "connector.class": "io.debezium.connector.mysql.MySqlConnector",
    "database.hostname": "mysql",
    "database.port": "3306",
    "database.user": "debezium",
    "database.password": "dbz",
    "database.server.id": "5401",
    "topic.prefix": "hrcdc",
    "database.include.list": "hr_db",
    "table.include.list": "hr_db.employee_profile",
    "include.schema.changes": "false",
    "decimal.handling.mode": "double",
    "snapshot.mode": "initial",
    "schema.history.internal.kafka.bootstrap.servers": "kafka:9092",
    "schema.history.internal.kafka.topic": "schema-changes.hr_db"
  }'

echo "\n[connector-init] Connector is configured."
