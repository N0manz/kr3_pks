-- ============================================================
-- Учёт обращений клиентов по юридическим услугам
-- СУБД: PostgreSQL. Отличия для MySQL указаны в комментариях.
-- Запуск: psql -U postgres -d legal_requests -f schema.sql
-- ============================================================

-- CREATE DATABASE legal_requests;  -- выполнить отдельно, до этого скрипта

DROP TABLE IF EXISTS legal_requests;
DROP TABLE IF EXISTS lawyers;
DROP TABLE IF EXISTS clients;

-- ------------------------------------------------------------
-- Клиенты
-- ------------------------------------------------------------
CREATE TABLE clients (
    id            BIGSERIAL     PRIMARY KEY,              -- MySQL: BIGINT AUTO_INCREMENT
    full_name     VARCHAR(120)  NOT NULL,
    phone         VARCHAR(30)   NOT NULL,
    email         VARCHAR(120)  NOT NULL,
    registered_at DATE          NOT NULL DEFAULT CURRENT_DATE,

    CONSTRAINT uq_clients_email   UNIQUE (email),
    CONSTRAINT ck_clients_name    CHECK (LENGTH(TRIM(full_name)) >= 3),
    CONSTRAINT ck_clients_email   CHECK (POSITION('@' IN email) > 1)
);

-- ------------------------------------------------------------
-- Юристы
-- ------------------------------------------------------------
CREATE TABLE lawyers (
    id             BIGSERIAL    PRIMARY KEY,
    full_name      VARCHAR(120) NOT NULL,
    phone          VARCHAR(30)  NOT NULL,
    specialization VARCHAR(30)  NOT NULL,
    license_number VARCHAR(30)  NOT NULL,

    CONSTRAINT uq_lawyers_license UNIQUE (license_number),
    CONSTRAINT ck_lawyers_spec CHECK (specialization IN (
        'CONSULTATION', 'CONTRACT_REVIEW', 'REAL_ESTATE',
        'FAMILY_LAW', 'CORPORATE', 'LITIGATION'))
);

-- ------------------------------------------------------------
-- Обращения клиентов — основная сущность
-- ------------------------------------------------------------
CREATE TABLE legal_requests (
    id          BIGSERIAL      PRIMARY KEY,
    client_id   BIGINT         NOT NULL,
    lawyer_id   BIGINT         NULL,                      -- NULL, пока исполнитель не назначен
    subject     VARCHAR(200)   NOT NULL,
    description TEXT           NOT NULL,
    category    VARCHAR(30)    NOT NULL,
    priority    VARCHAR(20)    NOT NULL DEFAULT 'NORMAL',
    status      VARCHAR(20)    NOT NULL DEFAULT 'NEW',
    created_at  DATE           NOT NULL DEFAULT CURRENT_DATE,
    deadline    DATE           NULL,
    closed_at   DATE           NULL,
    resolution  TEXT           NULL,
    fee         NUMERIC(12, 2) NOT NULL DEFAULT 0,

    -- Обращение всегда принадлежит клиенту; удалить клиента с обращениями нельзя
    CONSTRAINT fk_requests_client FOREIGN KEY (client_id)
        REFERENCES clients (id) ON DELETE RESTRICT,

    -- При удалении юриста обращения остаются, исполнитель сбрасывается
    CONSTRAINT fk_requests_lawyer FOREIGN KEY (lawyer_id)
        REFERENCES lawyers (id) ON DELETE SET NULL,

    CONSTRAINT ck_requests_category CHECK (category IN (
        'CONSULTATION', 'CONTRACT_REVIEW', 'REAL_ESTATE',
        'FAMILY_LAW', 'CORPORATE', 'LITIGATION')),

    CONSTRAINT ck_requests_priority CHECK (priority IN ('LOW', 'NORMAL', 'HIGH', 'URGENT')),

    CONSTRAINT ck_requests_status CHECK (status IN (
        'NEW', 'ASSIGNED', 'IN_PROGRESS', 'ON_HOLD', 'CLOSED', 'REJECTED')),

    CONSTRAINT ck_requests_subject  CHECK (LENGTH(TRIM(subject)) >= 5),
    CONSTRAINT ck_requests_fee      CHECK (fee >= 0),
    CONSTRAINT ck_requests_deadline CHECK (deadline IS NULL OR deadline >= created_at),
    CONSTRAINT ck_requests_closed   CHECK (closed_at IS NULL OR closed_at >= created_at),

    -- Закрытое обращение обязано иметь дату закрытия и результат
    CONSTRAINT ck_requests_closed_fields CHECK (
        status <> 'CLOSED' OR (closed_at IS NOT NULL AND resolution IS NOT NULL))
);

CREATE INDEX idx_requests_client ON legal_requests (client_id);
CREATE INDEX idx_requests_status ON legal_requests (status);

-- ============================================================
-- Тестовые данные
-- ============================================================

INSERT INTO clients (id, full_name, phone, email, registered_at) VALUES
  (1, 'Иванов Сергей Петрович',    '+7 (916) 111-22-33', 'ivanov@mail.ru',    CURRENT_DATE - 120),
  (2, 'Петрова Анна Михайловна',   '+7 (925) 222-33-44', 'petrova@gmail.com', CURRENT_DATE - 95),
  (3, 'ООО "Вектор" / Соколов А.В.', '+7 (495) 333-44-55', 'sokolov@vector.ru', CURRENT_DATE - 80),
  (4, 'Кузнецова Мария Игоревна',  '+7 (903) 444-55-66', 'kuznecova@yandex.ru', CURRENT_DATE - 60),
  (5, 'Морозов Дмитрий Олегович',  '+7 (999) 555-66-77', 'morozov@mail.ru',   CURRENT_DATE - 30),
  (6, 'Семёнова Ольга Павловна',   '+7 (910) 666-77-88', 'semenova@list.ru',  CURRENT_DATE - 10);

INSERT INTO lawyers (id, full_name, phone, specialization, license_number) VALUES
  (1, 'Афанасьев Павел Юрьевич',  '+7 (495) 100-10-01', 'LITIGATION',      'MSK-7781'),
  (2, 'Белова Ирина Сергеевна',   '+7 (495) 100-10-02', 'FAMILY_LAW',      'MSK-7782'),
  (3, 'Громов Антон Вадимович',   '+7 (495) 100-10-03', 'CORPORATE',       'MSK-7783'),
  (4, 'Дроздова Елена Львовна',   '+7 (495) 100-10-04', 'REAL_ESTATE',     'MSK-7784'),
  (5, 'Ерохин Виктор Николаевич', '+7 (495) 100-10-05', 'CONTRACT_REVIEW', 'MSK-7785'),
  (6, 'Жукова Татьяна Андреевна', '+7 (495) 100-10-06', 'CONSULTATION',    'MSK-7786');

INSERT INTO legal_requests
  (id, client_id, lawyer_id, subject, description, category, priority, status,
   created_at, deadline, closed_at, resolution, fee) VALUES

  -- закрытые: есть дата закрытия и результат
  (1, 1, 5, 'Проверка договора подряда',
      'Заказчик просит проверить договор подряда на ремонт офиса до подписания.',
      'CONTRACT_REVIEW', 'NORMAL', 'CLOSED',
      CURRENT_DATE - 90, CURRENT_DATE - 87, CURRENT_DATE - 88,
      'Составлен протокол разногласий, договор подписан в новой редакции.', 12000.00),

  (2, 2, 2, 'Расторжение брака через суд',
      'Клиентка просит сопровождение бракоразводного процесса при наличии спора об имуществе.',
      'FAMILY_LAW', 'HIGH', 'CLOSED',
      CURRENT_DATE - 85, CURRENT_DATE - 71, CURRENT_DATE - 70,
      'Решение суда вступило в силу, имущество разделено по соглашению.', 75000.00),

  (3, 3, 3, 'Регистрация изменений в устав',
      'Общество меняет юридический адрес, требуется регистрация изменений в ЕГРЮЛ.',
      'CORPORATE', 'NORMAL', 'CLOSED',
      CURRENT_DATE - 70, CURRENT_DATE - 56, CURRENT_DATE - 58,
      'Изменения зарегистрированы, выписка из ЕГРЮЛ получена.', 30000.00),

  -- в работе
  (4, 3, 1, 'Взыскание задолженности с подрядчика',
      'Подрядчик не выполнил работы и не вернул аванс, требуется судебное взыскание.',
      'LITIGATION', 'URGENT', 'IN_PROGRESS',
      CURRENT_DATE - 40, CURRENT_DATE - 10, NULL, NULL, 150000.00),

  (5, 4, 4, 'Сопровождение сделки купли-продажи квартиры',
      'Покупка вторичного жилья с использованием ипотеки, нужна проверка юридической чистоты.',
      'REAL_ESTATE', 'HIGH', 'IN_PROGRESS',
      CURRENT_DATE - 20, CURRENT_DATE + 5, NULL, NULL, 45000.00),

  (6, 1, 1, 'Оспаривание штрафа налоговой',
      'Налоговая начислила штраф за несвоевременную сдачу отчётности, клиент не согласен.',
      'LITIGATION', 'NORMAL', 'IN_PROGRESS',
      CURRENT_DATE - 15, CURRENT_DATE + 15, NULL, NULL, 60000.00),

  -- назначены исполнители, работа ещё не начата
  (7, 5, 6, 'Консультация по трудовому спору',
      'Работодатель задерживает расчёт при увольнении, нужна консультация по порядку действий.',
      'CONSULTATION', 'NORMAL', 'ASSIGNED',
      CURRENT_DATE - 6, CURRENT_DATE - 2, NULL, NULL, 3500.00),

  (8, 6, 5, 'Анализ договора аренды помещения',
      'Арендодатель предлагает свою форму договора, требуется анализ рисков для арендатора.',
      'CONTRACT_REVIEW', 'HIGH', 'ASSIGNED',
      CURRENT_DATE - 4, CURRENT_DATE + 2, NULL, NULL, 15000.00),

  -- новые, исполнитель не назначен
  (9, 2, NULL, 'Оформление наследства на дом',
      'Клиентка вступает в наследство, требуется сопровождение оформления документов.',
      'FAMILY_LAW', 'NORMAL', 'NEW',
      CURRENT_DATE - 3, CURRENT_DATE + 11, NULL, NULL, 40000.00),

  (10, 6, NULL, 'Консультация по возврату товара',
      'Магазин отказывается принимать товар ненадлежащего качества обратно.',
      'CONSULTATION', 'LOW', 'NEW',
      CURRENT_DATE - 1, CURRENT_DATE, NULL, NULL, 2500.00),

  (11, 5, NULL, 'Проверка контрагента перед сделкой',
      'Компания планирует заключить крупный контракт и просит проверить контрагента.',
      'CORPORATE', 'URGENT', 'NEW',
      CURRENT_DATE, CURRENT_DATE + 14, NULL, NULL, 25000.00),

  -- приостановлено и отклонено
  (12, 4, 4, 'Выдел доли в общей собственности',
      'Совладельцы не согласовали порядок пользования, клиент просит выдел доли в натуре.',
      'REAL_ESTATE', 'NORMAL', 'ON_HOLD',
      CURRENT_DATE - 50, CURRENT_DATE - 36, NULL, NULL, 55000.00),

  (13, 1, NULL, 'Сопровождение уголовного дела',
      'Обращение не относится к профилю фирмы, уголовные дела не ведутся.',
      'LITIGATION', 'LOW', 'REJECTED',
      CURRENT_DATE - 25, CURRENT_DATE - 18, NULL, NULL, 0.00);

-- Явные ID выше не сдвигают последовательность BIGSERIAL, поэтому её нужно догнать.
-- В MySQL этого блока не требуется.
SELECT setval(pg_get_serial_sequence('clients', 'id'), (SELECT MAX(id) FROM clients));
SELECT setval(pg_get_serial_sequence('lawyers', 'id'), (SELECT MAX(id) FROM lawyers));
SELECT setval(pg_get_serial_sequence('legal_requests', 'id'), (SELECT MAX(id) FROM legal_requests));
