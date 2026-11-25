-- ============================================================
-- V2. Учётные записи, роли, серверные refresh-сессии и журнал аудита.
-- ============================================================

CREATE TABLE app_user (
    id                       UUID         PRIMARY KEY,
    email                    VARCHAR(254) NOT NULL,
    display_name             VARCHAR(160) NOT NULL,
    password_hash            VARCHAR(100) NOT NULL,          -- только BCrypt-хеш, пароль не хранится
    enabled                  BOOLEAN      NOT NULL DEFAULT TRUE,
    password_change_required BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_login_attempts    INTEGER      NOT NULL DEFAULT 0,
    locked_until             TIMESTAMPTZ,
    created_at               TIMESTAMPTZ  NOT NULL,
    updated_at               TIMESTAMPTZ  NOT NULL,
    version                  BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT uq_app_user_email UNIQUE (email),
    CONSTRAINT ck_app_user_email CHECK (POSITION('@' IN email) > 1 AND email = LOWER(email)),
    CONSTRAINT ck_app_user_attempts CHECK (failed_login_attempts >= 0)
);

-- Роли: VIEWER — просмотр, MANAGER — редактирование, ADMIN — администрирование
CREATE TABLE app_user_role (
    user_id UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role    VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT ck_app_user_role CHECK (role IN ('VIEWER', 'MANAGER', 'ADMIN'))
);

-- В таблице хранится только SHA-256 refresh-токена
CREATE TABLE refresh_session (
    id           UUID         PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash   VARCHAR(64)  NOT NULL,
    expires_at   TIMESTAMPTZ  NOT NULL,
    revoked_at   TIMESTAMPTZ,
    replaced_by  UUID,
    user_agent   VARCHAR(500),
    ip_address   VARCHAR(64),
    created_at   TIMESTAMPTZ  NOT NULL,
    last_used_at TIMESTAMPTZ,

    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_user    ON refresh_session (user_id);
CREATE INDEX idx_refresh_expires ON refresh_session (expires_at);

-- Журнал аудита: записи только добавляются
CREATE TABLE audit_event (
    id             UUID          PRIMARY KEY,
    actor_id       UUID,
    actor_email    VARCHAR(254),
    event_type     VARCHAR(80)   NOT NULL,
    entity_type    VARCHAR(80),
    entity_id      UUID,
    summary        VARCHAR(1000) NOT NULL,
    correlation_id VARCHAR(100),
    ip_address     VARCHAR(64),
    user_agent     VARCHAR(500),
    occurred_at    TIMESTAMPTZ   NOT NULL,
    details_json   TEXT
);

CREATE INDEX idx_audit_occurred ON audit_event (occurred_at DESC);
CREATE INDEX idx_audit_actor    ON audit_event (actor_email);
CREATE INDEX idx_audit_type     ON audit_event (event_type);
CREATE INDEX idx_audit_entity   ON audit_event (entity_type, entity_id);
