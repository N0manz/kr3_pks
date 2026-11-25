-- ============================================================
-- V4. Дополнительные демонстрационные данные для пагинации, фильтров и аналитики.
-- Соблюдены правила КР №1: специализация юриста совпадает с видом услуги,
-- у юриста не более 5 дел в статусах ASSIGNED / IN_PROGRESS.
-- ON CONFLICT позволяет безопасно применить миграцию к существующей базе КР №1.
-- ============================================================

INSERT INTO lawyers (full_name, phone, specialization, license_number, active) VALUES
    ('Зайцев Кирилл Андреевич',   '+7 (495) 100-10-07', 'LITIGATION',   'MSK-7787', TRUE),
    ('Ильина Наталья Олеговна',   '+7 (495) 100-10-08', 'FAMILY_LAW',   'MSK-7788', TRUE),
    ('Лаврова Светлана Петровна', '+7 (495) 100-10-09', 'CONSULTATION', 'MSK-7789', FALSE)
ON CONFLICT (license_number) DO NOTHING;

INSERT INTO clients (full_name, phone, email, registered_at, created_at, updated_at)
SELECT v.full_name, v.phone, v.email, CURRENT_DATE - v.days,
       (CURRENT_DATE - v.days + TIME '09:00') AT TIME ZONE 'Europe/Moscow',
       (CURRENT_DATE - v.days + TIME '09:00') AT TIME ZONE 'Europe/Moscow'
FROM (VALUES
    ('Новиков Алексей Сергеевич',       '+7 (916) 777-88-99', 'novikov@mail.ru',     100),
    ('ООО "Альфа-Строй" / Орлова Е.А.', '+7 (495) 888-99-00', 'orlova@alfastroy.ru', 90),
    ('Павлов Игорь Николаевич',         '+7 (926) 123-45-67', 'pavlov@yandex.ru',    70),
    ('Романова Елена Викторовна',       '+7 (903) 234-56-78', 'romanova@gmail.com',  45),
    ('ИП Смирнов Олег Владимирович',    '+7 (985) 345-67-89', 'smirnov.ip@mail.ru',  40),
    ('Тарасова Юлия Андреевна',         '+7 (915) 456-78-90', 'tarasova@list.ru',    20)
) AS v (full_name, phone, email, days)
ON CONFLICT (email) DO NOTHING;

WITH today AS (
    SELECT (now() AT TIME ZONE 'Europe/Moscow')::date AS d
),
src (number, client_email, lawyer_license, subject, description, category, priority, status,
     created_ago, deadline_in, closed_ago, resolution, fee, paid, archived, tags) AS (
    VALUES
    ('LR-000014', 'novikov@mail.ru', 'MSK-7787', 'Иск о защите прав потребителей',
     'Застройщик нарушил сроки передачи квартиры, клиент требует неустойку.',
     'LITIGATION', 'HIGH', 'IN_PROGRESS', 35, 20, NULL::int, NULL::text, 90000.00, FALSE, FALSE,
     ARRAY['суд', 'неустойка']),
    ('LR-000015', 'orlova@alfastroy.ru', 'MSK-7783', 'Подготовка корпоративного договора',
     'Участники общества хотят закрепить порядок выхода и распределения прибыли.',
     'CORPORATE', 'NORMAL', 'IN_PROGRESS', 18, 6, NULL, NULL, 50000.00, TRUE, FALSE,
     ARRAY['vip', 'корпоратив']),
    ('LR-000016', 'orlova@alfastroy.ru', 'MSK-7785', 'Экспертиза договора поставки',
     'Крупный поставщик предлагает договор с жёсткими штрафными санкциями.',
     'CONTRACT_REVIEW', 'URGENT', 'ASSIGNED', 2, 1, NULL, NULL, 20000.00, FALSE, FALSE,
     ARRAY['vip', 'поставка']),
    ('LR-000017', 'pavlov@yandex.ru', 'MSK-7788', 'Определение порядка общения с ребёнком',
     'Отец просит установить график встреч с ребёнком после развода.',
     'FAMILY_LAW', 'HIGH', 'IN_PROGRESS', 28, 2, NULL, NULL, 45000.00, FALSE, FALSE,
     ARRAY['суд', 'семья']),
    ('LR-000018', 'romanova@gmail.com', 'MSK-7784', 'Проверка квартиры перед покупкой',
     'Клиентка выбрала квартиру на вторичном рынке, нужна проверка истории перехода прав.',
     'REAL_ESTATE', 'NORMAL', 'ASSIGNED', 3, 9, NULL, NULL, 25000.00, FALSE, FALSE,
     ARRAY['ипотека', 'недвижимость']),
    ('LR-000019', 'smirnov.ip@mail.ru', 'MSK-7786', 'Консультация по налоговому режиму ИП',
     'Предприниматель выбирает между УСН и патентом для нового вида деятельности.',
     'CONSULTATION', 'LOW', 'CLOSED', 12, -11, 11,
     'Проведена консультация, рекомендован патент, подготовлена памятка.', 3000.00, TRUE, FALSE,
     ARRAY['налоги']),
    ('LR-000020', 'tarasova@list.ru', 'MSK-7782', 'Взыскание алиментов',
     'Клиентка просит подготовить заявление о выдаче судебного приказа на алименты.',
     'FAMILY_LAW', 'NORMAL', 'ASSIGNED', 5, 9, NULL, NULL, 15000.00, FALSE, FALSE,
     ARRAY['семья']),
    ('LR-000021', 'ivanov@mail.ru', 'MSK-7785', 'Проверка договора аренды автомобиля',
     'Клиент сдаёт автомобиль в аренду таксопарку и просит проверить договор.',
     'CONTRACT_REVIEW', 'NORMAL', 'CLOSED', 30, -27, 28,
     'Договор согласован с изменениями по ответственности арендатора.', 8000.00, TRUE, FALSE,
     ARRAY['аренда', 'повторное']),
    ('LR-000022', 'petrova@gmail.com', NULL, 'Консультация по разделу вкладов',
     'Клиентка уточняет, как делятся банковские вклады супругов при разводе.',
     'CONSULTATION', 'NORMAL', 'NEW', 1, 1, NULL, NULL, 3000.00, FALSE, FALSE,
     ARRAY['семья', 'повторное']),
    ('LR-000023', 'sokolov@vector.ru', 'MSK-7787', 'Арбитражный спор с арендатором',
     'Арендатор не вносит плату полгода, требуется взыскание и расторжение договора.',
     'LITIGATION', 'URGENT', 'IN_PROGRESS', 45, -3, NULL, NULL, 120000.00, FALSE, FALSE,
     ARRAY['суд', 'vip', 'аренда']),
    ('LR-000024', 'kuznecova@yandex.ru', 'MSK-7784', 'Регистрация права собственности на дачу',
     'Требуется оформить земельный участок и садовый дом в упрощённом порядке.',
     'REAL_ESTATE', 'LOW', 'IN_PROGRESS', 25, 12, NULL, NULL, 18000.00, TRUE, FALSE,
     ARRAY['недвижимость']),
    ('LR-000025', 'morozov@mail.ru', 'MSK-7781', 'Обжалование решения суда первой инстанции',
     'Клиент не согласен с решением по трудовому спору, нужна апелляционная жалоба.',
     'LITIGATION', 'HIGH', 'ASSIGNED', 4, 6, NULL, NULL, 40000.00, FALSE, FALSE,
     ARRAY['суд']),
    ('LR-000026', 'semenova@list.ru', NULL, 'Возврат средств за туристическую путёвку',
     'Туроператор отменил тур и не возвращает деньги более двух месяцев.',
     'CONSULTATION', 'HIGH', 'NEW', 0, 3, NULL, NULL, 3500.00, FALSE, FALSE,
     ARRAY['потребитель']),
    ('LR-000027', 'novikov@mail.ru', 'MSK-7788', 'Подготовка брачного договора',
     'Пара планирует заключить брачный договор перед покупкой жилья.',
     'FAMILY_LAW', 'NORMAL', 'CLOSED', 40, -26, 30,
     'Брачный договор подготовлен и удостоверен нотариально.', 35000.00, TRUE, FALSE,
     ARRAY['семья', 'ипотека']),
    ('LR-000028', 'pavlov@yandex.ru', NULL, 'Проверка контрагента по госконтракту',
     'Нужна проверка субподрядчика перед подписанием договора по госзаказу.',
     'CORPORATE', 'NORMAL', 'REJECTED', 20, -6, NULL, NULL, 0.00, FALSE, FALSE,
     ARRAY[]::text[]),
    ('LR-000029', 'romanova@gmail.com', 'MSK-7786', 'Консультация по договору долевого участия',
     'Клиентка уточняет права дольщика при задержке сдачи дома.',
     'CONSULTATION', 'NORMAL', 'IN_PROGRESS', 2, 0, NULL, NULL, 3500.00, FALSE, FALSE,
     ARRAY['недвижимость']),
    ('LR-000030', 'smirnov.ip@mail.ru', 'MSK-7783', 'Регистрация товарного знака',
     'ИП хочет зарегистрировать товарный знак для сети кофеен.',
     'CORPORATE', 'NORMAL', 'ON_HOLD', 22, 20, NULL, NULL, 60000.00, TRUE, FALSE,
     ARRAY['товарный-знак']),
    ('LR-000031', 'tarasova@list.ru', NULL, 'Раздел наследственного имущества',
     'Наследники не могут договориться о разделе квартиры и гаража.',
     'FAMILY_LAW', 'HIGH', 'NEW', 2, 12, NULL, NULL, 50000.00, FALSE, FALSE,
     ARRAY['наследство']),
    ('LR-000032', 'orlova@alfastroy.ru', 'MSK-7787', 'Взыскание долга по договору займа',
     'Контрагент не возвращает заём, есть расписка и переписка.',
     'LITIGATION', 'NORMAL', 'CLOSED', 80, -50, 55,
     'Решение суда в пользу клиента, долг взыскан с процентами.', 70000.00, TRUE, FALSE,
     ARRAY['суд', 'vip']),
    ('LR-000033', 'ivanov@mail.ru', 'MSK-7782', 'Усыновление ребёнка супруги',
     'Клиент хочет усыновить ребёнка жены, нужен пакет документов и сопровождение.',
     'FAMILY_LAW', 'NORMAL', 'IN_PROGRESS', 14, 10, NULL, NULL, 40000.00, TRUE, FALSE,
     ARRAY['семья']),
    ('LR-000034', 'kuznecova@yandex.ru', 'MSK-7785', 'Анализ договора подряда на ремонт',
     'Подрядчик прислал договор без графика работ и гарантийных обязательств.',
     'CONTRACT_REVIEW', 'LOW', 'IN_PROGRESS', 6, 4, NULL, NULL, 9000.00, FALSE, FALSE,
     ARRAY['ремонт', 'повторное']),
    ('LR-000035', 'morozov@mail.ru', NULL, 'Проверка устава перед покупкой доли',
     'Клиент покупает долю в ООО и просит проверить ограничения в уставе.',
     'CORPORATE', 'URGENT', 'NEW', 1, 5, NULL, NULL, 30000.00, FALSE, FALSE,
     ARRAY['корпоратив']),
    ('LR-000036', 'semenova@list.ru', 'MSK-7781', 'Обжалование штрафа с камеры фиксации',
     'Клиентка оспаривает постановление о штрафе, вынесенное по данным камеры.',
     'LITIGATION', 'LOW', 'CLOSED', 50, -20, 25,
     'Постановление отменено судом, штраф не взыскивается.', 12000.00, TRUE, TRUE,
     ARRAY['суд']),
    ('LR-000037', 'petrova@gmail.com', NULL, 'Консультация по договору дарения',
     'Клиентка хочет подарить долю квартиры сыну и уточняет налоговые последствия.',
     'CONSULTATION', 'NORMAL', 'REJECTED', 60, -59, NULL, NULL, 0.00, FALSE, TRUE,
     ARRAY[]::text[])
),
inserted AS (
    INSERT INTO legal_requests (number, client_id, lawyer_id, subject, description, category,
                                priority, status, created_at, updated_at, deadline, closed_at,
                                resolution, fee, paid, archived, archived_at)
    SELECT s.number, c.id, l.id, s.subject, s.description, s.category, s.priority, s.status,
           LEAST(now(), (t.d - s.created_ago + TIME '11:00') AT TIME ZONE 'Europe/Moscow'),
           LEAST(now(), (t.d - COALESCE(s.closed_ago, s.created_ago) + TIME '17:00') AT TIME ZONE 'Europe/Moscow'),
           t.d + s.deadline_in,
           CASE WHEN s.closed_ago IS NULL THEN NULL ELSE t.d - s.closed_ago END,
           s.resolution, s.fee, s.paid, s.archived,
           CASE WHEN s.archived THEN now() END
    FROM src s
    CROSS JOIN today t
    JOIN clients c ON c.email = s.client_email
    LEFT JOIN lawyers l ON l.license_number = s.lawyer_license
    ON CONFLICT (number) DO NOTHING
    RETURNING id, number
)
INSERT INTO legal_request_tag (request_id, tag)
SELECT i.id, unnest(s.tags)
FROM inserted i
JOIN src s ON s.number = i.number;

-- Последовательность номеров продолжается после демонстрационных записей
SELECT setval('legal_request_number_seq',
              GREATEST((SELECT COALESCE(MAX(SUBSTRING(number FROM 4)::int), 0)
                        FROM legal_requests WHERE number ~ '^LR-[0-9]+$') + 1,
                       (SELECT last_value FROM legal_request_number_seq)),
              false);
