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

CREATE TABLE IF NOT EXISTS app_users (
    id                  BIGSERIAL PRIMARY KEY,
    username            VARCHAR(80) NOT NULL,
    password_hash       VARCHAR(100) NOT NULL,
    role                VARCHAR(20) NOT NULL,
    must_change_password BOOLEAN NOT NULL DEFAULT TRUE,
    failed_login_count  INTEGER NOT NULL DEFAULT 0,
    failed_login_since  TIMESTAMPTZ,
    locked_until        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT app_users_username_not_blank CHECK (btrim(username) <> ''),
    CONSTRAINT app_users_role_check CHECK (role IN ('VIEWER', 'EDITOR', 'ADMIN')),
    CONSTRAINT app_users_failed_count_check CHECK (failed_login_count >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_app_users_username_ci ON app_users (lower(username));

CREATE TABLE IF NOT EXISTS auth_sessions (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES app_users (id) ON DELETE CASCADE,
    token_hash  CHAR(64) NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_auth_sessions_user ON auth_sessions (user_id);
CREATE INDEX IF NOT EXISTS idx_auth_sessions_expiry ON auth_sessions (expires_at);

-- ---------------------------------------------------------------------------
-- КР №4: расширения для мобильного клиента.
-- Скрипт идемпотентен: повторный запуск не удаляет данные.
-- ---------------------------------------------------------------------------

-- Логическое архивирование заявок (окончательное удаление — только ADMIN).
ALTER TABLE supply_requests ADD COLUMN IF NOT EXISTS archived BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX IF NOT EXISTS idx_supply_requests_archived ON supply_requests (archived);

-- Включение/отключение учётной записи администратором.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT TRUE;

-- Теги заявки.
CREATE TABLE IF NOT EXISTS request_tags (
    id          BIGSERIAL PRIMARY KEY,
    request_id  BIGINT NOT NULL REFERENCES supply_requests (id) ON DELETE CASCADE,
    tag         VARCHAR(50) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT request_tags_tag_not_blank CHECK (btrim(tag) <> '')
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_request_tags_request_tag
    ON request_tags (request_id, lower(tag));

-- Заметки/комментарии к заявке с поддержкой закрепления.
CREATE TABLE IF NOT EXISTS request_notes (
    id          BIGSERIAL PRIMARY KEY,
    request_id  BIGINT NOT NULL REFERENCES supply_requests (id) ON DELETE CASCADE,
    author      VARCHAR(80) NOT NULL,
    body        VARCHAR(2000) NOT NULL,
    pinned      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT request_notes_body_not_blank CHECK (btrim(body) <> '')
);

CREATE INDEX IF NOT EXISTS idx_request_notes_request ON request_notes (request_id);

-- Журнал аудита действий пользователей.
CREATE TABLE IF NOT EXISTS audit_events (
    id           BIGSERIAL PRIMARY KEY,
    actor        VARCHAR(80) NOT NULL,
    action       VARCHAR(40) NOT NULL,
    entity_type  VARCHAR(40) NOT NULL,
    entity_id    BIGINT,
    details      VARCHAR(500),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_events_created ON audit_events (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_events_actor ON audit_events (lower(actor));
