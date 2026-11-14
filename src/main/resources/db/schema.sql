-- Схема базы данных системы управления заявками на офисные материалы.
-- Скрипт идемпотентен: повторный запуск не удаляет данные.

CREATE TABLE IF NOT EXISTS employees (
    id          BIGSERIAL PRIMARY KEY,
    full_name   VARCHAR(150) NOT NULL,
    email       VARCHAR(200) NOT NULL,
    department  VARCHAR(100) NOT NULL,
    position    VARCHAR(100) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT employees_email_unique UNIQUE (email),
    CONSTRAINT employees_full_name_not_blank CHECK (btrim(full_name) <> ''),
    CONSTRAINT employees_department_not_blank CHECK (btrim(department) <> ''),
    CONSTRAINT employees_position_not_blank CHECK (btrim(position) <> ''),
    CONSTRAINT employees_email_format CHECK (email ~* '^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$')
);

CREATE INDEX IF NOT EXISTS idx_employees_department ON employees (department);
CREATE INDEX IF NOT EXISTS idx_employees_active ON employees (active);
CREATE INDEX IF NOT EXISTS idx_employees_full_name ON employees (lower(full_name));

CREATE TABLE IF NOT EXISTS supply_requests (
    id           BIGSERIAL PRIMARY KEY,
    employee_id  BIGINT NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    request_date DATE NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'NEW',
    comment      VARCHAR(1000),
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT supply_requests_status_check
        CHECK (status IN ('NEW', 'APPROVED', 'REJECTED', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_supply_requests_employee ON supply_requests (employee_id);
CREATE INDEX IF NOT EXISTS idx_supply_requests_status ON supply_requests (status);
CREATE INDEX IF NOT EXISTS idx_supply_requests_date ON supply_requests (request_date);

CREATE TABLE IF NOT EXISTS supply_items (
    id          BIGSERIAL PRIMARY KEY,
    request_id  BIGINT NOT NULL REFERENCES supply_requests (id) ON DELETE CASCADE,
    name        VARCHAR(200) NOT NULL,
    category    VARCHAR(100) NOT NULL,
    quantity    INTEGER NOT NULL,
    unit        VARCHAR(20) NOT NULL DEFAULT 'шт.',
    unit_price  NUMERIC(12, 2) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT supply_items_quantity_check CHECK (quantity > 0),
    CONSTRAINT supply_items_price_check CHECK (unit_price >= 0),
    CONSTRAINT supply_items_name_not_blank CHECK (btrim(name) <> ''),
    CONSTRAINT supply_items_category_not_blank CHECK (btrim(category) <> '')
);

CREATE INDEX IF NOT EXISTS idx_supply_items_request ON supply_items (request_id);
CREATE INDEX IF NOT EXISTS idx_supply_items_category ON supply_items (category);

-- Названия позиций внутри одной заявки не должны повторяться (без учёта регистра).
CREATE UNIQUE INDEX IF NOT EXISTS ux_supply_items_request_name
    ON supply_items (request_id, lower(name));
