# ER-диаграмма и схема данных

Предметная область: заявки на офисные материалы. Один сотрудник может создать много
заявок; одна заявка содержит одну или несколько позиций.

## ER-диаграмма

```mermaid
erDiagram
    EMPLOYEES ||--o{ SUPPLY_REQUESTS : "создаёт"
    SUPPLY_REQUESTS ||--|{ SUPPLY_ITEMS : "содержит"

    EMPLOYEES {
        bigint id PK "BIGSERIAL"
        varchar full_name "VARCHAR(150), ФИО"
        varchar email UK "VARCHAR(200), уникальный"
        varchar department "VARCHAR(100), отдел"
        varchar position "VARCHAR(100), должность"
        boolean active "активен"
        timestamp created_at "дата добавления"
    }

    SUPPLY_REQUESTS {
        bigint id PK "BIGSERIAL"
        bigint employee_id FK "employees.id"
        date request_date "дата заявки"
        varchar status "NEW/APPROVED/REJECTED/COMPLETED/CANCELLED"
        varchar comment "VARCHAR(1000), комментарий"
        timestamp created_at "создана"
        timestamp updated_at "изменена"
    }

    SUPPLY_ITEMS {
        bigint id PK "BIGSERIAL"
        bigint request_id FK "supply_requests.id"
        varchar name "VARCHAR(200), наименование"
        varchar category "VARCHAR(100), категория"
        integer quantity "количество > 0"
        varchar unit "VARCHAR(20), единица измерения"
        numeric unit_price "NUMERIC(12,2), цена >= 0"
        timestamp created_at "добавлена"
    }
```

## Кардинальности

| Связь | Тип | Правило |
|---|---|---|
| `employees → supply_requests` | 1 : N | У сотрудника может быть много заявок; заявка принадлежит одному сотруднику. |
| `supply_requests → supply_items` | 1 : N | В заявке минимум одна позиция (контролируется сервисом); позиция принадлежит одной заявке. |

## Ограничения целостности

### employees

- `id` — первичный ключ.
- `email` — уникален; формат проверяется регулярным выражением.
- `full_name`, `department`, `position` — непустые значения.
- `active` — признак возможности создавать новые заявки.
- Удаление сотрудника с заявками запрещено (`ON DELETE RESTRICT`).

### supply_requests

- `employee_id` — внешний ключ на `employees.id`.
- `request_date` — обязательная дата.
- `status` — одно из значений `NEW`, `APPROVED`, `REJECTED`, `COMPLETED`, `CANCELLED`.
- `comment` — необязательный, до 1000 символов.
- `updated_at` обновляется сервисом при изменении заявки или статуса.

### supply_items

- `request_id` — внешний ключ на `supply_requests.id` с `ON DELETE CASCADE`.
- `quantity > 0`, `unit_price >= 0`.
- `name`, `category` — непустые.
- Уникальный индекс `(request_id, lower(name))` запрещает дубли названий в заявке
  без учёта регистра.
- Стоимость строки вычисляется как `quantity * unit_price` и не хранится отдельно,
  чтобы избежать рассинхронизации.

## Индексы

```sql
CREATE INDEX idx_employees_department ON employees (department);
CREATE INDEX idx_employees_active ON employees (active);
CREATE INDEX idx_employees_full_name ON employees (lower(full_name));

CREATE INDEX idx_supply_requests_employee ON supply_requests (employee_id);
CREATE INDEX idx_supply_requests_status ON supply_requests (status);
CREATE INDEX idx_supply_requests_date ON supply_requests (request_date);

CREATE INDEX idx_supply_items_request ON supply_items (request_id);
CREATE INDEX idx_supply_items_category ON supply_items (category);
CREATE UNIQUE INDEX ux_supply_items_request_name ON supply_items (request_id, lower(name));
```

## Диаграмма статусов

```text
NEW ──────────> APPROVED ──────────> COMPLETED
 │                  │
 ├──> REJECTED      └──> CANCELLED
 └──> CANCELLED

REJECTED, COMPLETED, CANCELLED — конечные статусы.
```

Переходы реализованы в `RequestStatus.allowedTransitions()` и проверяются в
`RequestService.changeStatus()`; БД дополнительно ограничивает допустимый набор статусов
CHECK-ограничением.

## SQL

Полная DDL-схема: [`src/main/resources/db/schema.sql`](../src/main/resources/db/schema.sql).

Демонстрационные данные: [`src/main/resources/db/seed.sql`](../src/main/resources/db/seed.sql).
