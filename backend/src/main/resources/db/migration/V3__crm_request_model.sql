-- ============================================================
-- V3. Перевод модели КР №1 на требования REST API.
--   * UUID-ключи вместо BIGSERIAL (старый номер обращения сохраняется в number);
--   * архив, версия, технические даты и авторы изменений;
--   * логический признак paid и вычисляемый risk_level;
--   * признак активности справочников (без физического удаления);
--   * теги, заметки, индексы для поиска.
-- Все данные КР №1 переносятся, ни одна строка не удаляется.
-- ============================================================

-- ---------- 1. Новые UUID-ключи рядом со старыми ----------
ALTER TABLE clients        ADD COLUMN uuid_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE lawyers        ADD COLUMN uuid_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE legal_requests ADD COLUMN uuid_id UUID NOT NULL DEFAULT gen_random_uuid();

ALTER TABLE legal_requests ADD COLUMN client_uuid UUID;
ALTER TABLE legal_requests ADD COLUMN lawyer_uuid UUID;

UPDATE legal_requests r SET client_uuid = c.uuid_id FROM clients c WHERE c.id = r.client_id;
UPDATE legal_requests r SET lawyer_uuid = l.uuid_id FROM lawyers l WHERE l.id = r.lawyer_id;

-- ---------- 2. Номер обращения из прежнего числового ID ----------
ALTER TABLE legal_requests ADD COLUMN number VARCHAR(32);
UPDATE legal_requests SET number = 'LR-' || LPAD(id::text, 6, '0');

-- Последовательность для номеров новых обращений продолжает старую нумерацию
CREATE SEQUENCE legal_request_number_seq;
SELECT setval('legal_request_number_seq', COALESCE((SELECT MAX(id) FROM legal_requests), 0) + 1, false);

-- ---------- 3. Замена первичных и внешних ключей ----------
ALTER TABLE legal_requests DROP CONSTRAINT fk_requests_client;
ALTER TABLE legal_requests DROP CONSTRAINT fk_requests_lawyer;

ALTER TABLE legal_requests DROP COLUMN client_id;   -- вместе с idx_requests_client
ALTER TABLE legal_requests DROP COLUMN lawyer_id;
ALTER TABLE legal_requests DROP COLUMN id;          -- вместе с PK и BIGSERIAL-последовательностью
ALTER TABLE clients        DROP COLUMN id;
ALTER TABLE lawyers        DROP COLUMN id;

ALTER TABLE clients        RENAME COLUMN uuid_id     TO id;
ALTER TABLE lawyers        RENAME COLUMN uuid_id     TO id;
ALTER TABLE legal_requests RENAME COLUMN uuid_id     TO id;
ALTER TABLE legal_requests RENAME COLUMN client_uuid TO client_id;
ALTER TABLE legal_requests RENAME COLUMN lawyer_uuid TO lawyer_id;

ALTER TABLE clients        ADD CONSTRAINT pk_clients        PRIMARY KEY (id);
ALTER TABLE lawyers        ADD CONSTRAINT pk_lawyers        PRIMARY KEY (id);
ALTER TABLE legal_requests ADD CONSTRAINT pk_legal_requests PRIMARY KEY (id);

ALTER TABLE legal_requests ALTER COLUMN client_id SET NOT NULL;
ALTER TABLE legal_requests ALTER COLUMN number    SET NOT NULL;
ALTER TABLE legal_requests ADD CONSTRAINT uq_requests_number UNIQUE (number);

-- Справочники больше не удаляются физически, поэтому ссылка защищена RESTRICT
ALTER TABLE legal_requests ADD CONSTRAINT fk_requests_client
    FOREIGN KEY (client_id) REFERENCES clients (id) ON DELETE RESTRICT;
ALTER TABLE legal_requests ADD CONSTRAINT fk_requests_lawyer
    FOREIGN KEY (lawyer_id) REFERENCES lawyers (id) ON DELETE RESTRICT;

-- ---------- 4. Клиенты и юристы: активность, версия, даты ----------
ALTER TABLE clients
    ADD COLUMN active     BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN version    BIGINT      NOT NULL DEFAULT 0;

UPDATE clients
SET created_at = (registered_at + TIME '09:00') AT TIME ZONE 'Europe/Moscow',
    updated_at = (registered_at + TIME '09:00') AT TIME ZONE 'Europe/Moscow';

ALTER TABLE clients ADD CONSTRAINT ck_clients_phone CHECK (LENGTH(TRIM(phone)) >= 10);

ALTER TABLE lawyers
    ADD COLUMN active     BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN version    BIGINT      NOT NULL DEFAULT 0;

ALTER TABLE lawyers ADD CONSTRAINT ck_lawyers_name CHECK (LENGTH(TRIM(full_name)) >= 3);

-- ---------- 5. Обращения: дата создания с временем ----------
-- Ограничения сравнивают даты, поэтому пересоздаются для TIMESTAMPTZ.
ALTER TABLE legal_requests DROP CONSTRAINT ck_requests_deadline;
ALTER TABLE legal_requests DROP CONSTRAINT ck_requests_closed;
ALTER TABLE legal_requests ALTER COLUMN created_at DROP DEFAULT;
ALTER TABLE legal_requests ALTER COLUMN created_at TYPE TIMESTAMPTZ
    USING (created_at + TIME '10:00') AT TIME ZONE 'Europe/Moscow';
ALTER TABLE legal_requests ALTER COLUMN created_at SET DEFAULT now();

ALTER TABLE legal_requests
    ADD COLUMN updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN version     BIGINT      NOT NULL DEFAULT 0,
    ADD COLUMN paid        BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN risk_level  VARCHAR(20) NOT NULL DEFAULT 'LOW',
    ADD COLUMN archived    BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN archived_at TIMESTAMPTZ,
    ADD COLUMN archived_by UUID REFERENCES app_user (id),
    ADD COLUMN created_by  UUID REFERENCES app_user (id),
    ADD COLUMN updated_by  UUID REFERENCES app_user (id);

-- Закрытые дела КР №1 считаются оплаченными; дата изменения — дата закрытия
UPDATE legal_requests
SET paid       = (status = 'CLOSED'),
    updated_at = COALESCE((closed_at + TIME '18:00') AT TIME ZONE 'Europe/Moscow', created_at);

ALTER TABLE legal_requests ADD CONSTRAINT ck_requests_deadline
    CHECK (deadline IS NULL OR deadline >= (created_at AT TIME ZONE 'Europe/Moscow')::date);
ALTER TABLE legal_requests ADD CONSTRAINT ck_requests_closed
    CHECK (closed_at IS NULL OR closed_at >= (created_at AT TIME ZONE 'Europe/Moscow')::date);
ALTER TABLE legal_requests ADD CONSTRAINT ck_requests_risk
    CHECK (risk_level IN ('NOT_APPLICABLE', 'LOW', 'MEDIUM', 'HIGH', 'OVERDUE'));
ALTER TABLE legal_requests ADD CONSTRAINT ck_requests_archive
    CHECK ((archived AND archived_at IS NOT NULL) OR (NOT archived AND archived_at IS NULL));
ALTER TABLE legal_requests ADD CONSTRAINT ck_requests_number
    CHECK (LENGTH(TRIM(number)) >= 1);
-- Назначенное и взятое в работу обращение всегда имеет исполнителя
ALTER TABLE legal_requests ADD CONSTRAINT ck_requests_lawyer_required
    CHECK (lawyer_id IS NOT NULL OR status NOT IN ('ASSIGNED', 'IN_PROGRESS'));

-- ---------- 6. Теги и заметки ----------
CREATE TABLE legal_request_tag (
    request_id UUID        NOT NULL REFERENCES legal_requests (id) ON DELETE CASCADE,
    tag        VARCHAR(50) NOT NULL,
    PRIMARY KEY (request_id, tag),
    CONSTRAINT ck_request_tag CHECK (LENGTH(TRIM(tag)) >= 1)
);

CREATE TABLE legal_request_note (
    id         UUID          PRIMARY KEY,
    request_id UUID          NOT NULL REFERENCES legal_requests (id) ON DELETE CASCADE,
    author_id  UUID          NOT NULL REFERENCES app_user (id),
    body       VARCHAR(4000) NOT NULL,
    pinned     BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ   NOT NULL,
    updated_at TIMESTAMPTZ   NOT NULL,
    version    BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_note_body CHECK (LENGTH(TRIM(body)) >= 1)
);

-- ---------- 7. Индексы для поиска и фильтров ----------
-- Триграммные индексы ускоряют поиск подстроки: lower(поле) LIKE '%текст%'
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_requests_subject_trgm ON legal_requests USING gin (lower(subject) gin_trgm_ops);
CREATE INDEX idx_requests_number_trgm  ON legal_requests USING gin (lower(number) gin_trgm_ops);
CREATE INDEX idx_requests_descr_trgm   ON legal_requests USING gin (lower(description) gin_trgm_ops);
CREATE INDEX idx_clients_name_trgm     ON clients        USING gin (lower(full_name) gin_trgm_ops);
CREATE INDEX idx_lawyers_name_trgm     ON lawyers        USING gin (lower(full_name) gin_trgm_ops);

CREATE INDEX idx_requests_client          ON legal_requests (client_id);
CREATE INDEX idx_requests_lawyer          ON legal_requests (lawyer_id);
CREATE INDEX idx_requests_archived_status ON legal_requests (archived, status);
CREATE INDEX idx_requests_risk            ON legal_requests (risk_level);
CREATE INDEX idx_requests_paid            ON legal_requests (paid);
CREATE INDEX idx_requests_deadline        ON legal_requests (deadline);
CREATE INDEX idx_requests_fee             ON legal_requests (fee);
CREATE INDEX idx_requests_created         ON legal_requests (created_at DESC);

CREATE INDEX idx_request_tag_value ON legal_request_tag (tag);
CREATE INDEX idx_note_request      ON legal_request_note (request_id, pinned DESC, created_at DESC);
CREATE INDEX idx_lawyers_spec      ON lawyers (specialization, active);
CREATE INDEX idx_clients_active    ON clients (active);

-- ---------- 8. Теги для данных КР №1 ----------
INSERT INTO legal_request_tag (request_id, tag)
SELECT r.id, t.tag
FROM legal_requests r
JOIN (VALUES
    ('LR-000002', 'семья'), ('LR-000002', 'суд'),
    ('LR-000003', 'корпоратив'),
    ('LR-000004', 'суд'), ('LR-000004', 'vip'),
    ('LR-000005', 'ипотека'), ('LR-000005', 'недвижимость'),
    ('LR-000006', 'налоги'), ('LR-000006', 'суд'),
    ('LR-000009', 'наследство'),
    ('LR-000011', 'vip'), ('LR-000011', 'корпоратив'),
    ('LR-000012', 'недвижимость')
) AS t (number, tag) ON t.number = r.number
ON CONFLICT DO NOTHING;
