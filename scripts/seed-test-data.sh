#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

docker compose up -d postgres

employee_count="$(docker compose exec -T postgres sh -c \
  'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tA -c "SELECT count(*) FROM employees"')"

if [[ "$employee_count" == "0" ]]; then
    docker compose exec -T postgres sh -c \
      'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' \
      < src/main/resources/db/seed.sql
    echo "Демонстрационные сотрудники и заявки добавлены из db/seed.sql."
else
    echo "Данные уже есть ($employee_count сотрудников); db/seed.sql повторно не запускался."
fi

test_username="demo-admin-$(date '+%Y%m%d%H%M%S')-$(openssl rand -hex 3)"
test_password="Aa1!$(openssl rand -hex 16)"
credentials_file="$ROOT_DIR/test-credentials.txt"

umask 077
printf 'TEST_USERNAME=%s\nTEST_PASSWORD=%s\n' \
    "$test_username" "$test_password" > "$credentials_file"

export TEST_USERNAME="$test_username"
export TEST_PASSWORD="$test_password"
docker compose exec -T -e TEST_USERNAME -e TEST_PASSWORD postgres sh -c \
  'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' \
  < scripts/seed-test-user.sql

counts="$(docker compose exec -T postgres sh -c \
  'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tA -F " " -c "SELECT (SELECT count(*) FROM employees), (SELECT count(*) FROM supply_requests), (SELECT count(*) FROM supply_items)"')"

printf 'Учётные данные: %s\n' "$credentials_file"
printf 'В БД (сотрудники, заявки, позиции): %s\n' "$counts"
echo "Временный пароль требует смены после первого входа."
