# Система учёта обращений клиентов по юридическим услугам

Консольная информационная система на Java 21 + JDBC + PostgreSQL.
Контрольная работа 1 по дисциплине «Программирование корпоративных систем».

## Требования

- JDK 21
- Maven 3.8+
- PostgreSQL 14+ (или MySQL 8 — см. комментарии в `pom.xml` и `schema.sql`)

## Запуск

1. Создать базу и накатить схему с тестовыми данными:

```bash
createdb -U postgres legal_requests
psql -U postgres -d legal_requests -f schema.sql
```

2. Проверить параметры подключения в `src/main/resources/db.properties`:

```properties
db.url=jdbc:postgresql://localhost:5432/legal_requests
db.user=postgres
db.password=postgres
```

3. Собрать и запустить:

```bash
mvn clean package
java -jar target/legal-requests.jar
```

Либо без сборки jar: `mvn -q exec:java`

**Windows.** Перед запуском в cmd выполнить `chcp 65001`, иначе кириллица в консоли
выводится вопросительными знаками. В IntelliJ IDEA то же лечится ключом
`-Dfile.encoding=UTF-8` в конфигурации запуска.

## Структура проекта

```
src/main/java/ru/mirea/legalservice/
├── Main.java                  Console UI: меню, ввод, обработка ошибок
├── model/                     предметная модель
│   ├── Person.java            абстрактный предок (полиморфизм)
│   ├── Client.java            клиент
│   ├── Lawyer.java            юрист
│   ├── LegalRequest.java      обращение — основная сущность
│   ├── RequestStatus.java     enum + автомат допустимых переходов
│   ├── ServiceCategory.java   enum видов услуг + нормативные сроки
│   └── Priority.java          enum приоритетов
├── repository/                слой доступа к данным, весь SQL здесь
│   ├── CrudRepository.java    интерфейс
│   ├── ClientRepository.java
│   ├── LawyerRepository.java
│   └── LegalRequestRepository.java
├── service/                   бизнес-логика и проверки
│   ├── ClientService.java
│   ├── LawyerService.java
│   ├── LegalRequestService.java
│   ├── StatisticsService.java
│   └── SortField.java
├── exception/                 собственные исключения
│   ├── AppException.java      общий предок
│   ├── ValidationException.java
│   ├── BusinessException.java
│   ├── EntityNotFoundException.java
│   └── DatabaseException.java
└── util/
    ├── DatabaseManager.java   подключение JDBC
    ├── Validator.java         проверки формата
    ├── TablePrinter.java      вывод коллекций таблицами
    ├── DatabaseViewer.java    структура БД через DatabaseMetaData
    ├── Exporter.java          интерфейс выгрузки
    ├── ExcelExporter.java     .xlsx через Apache POI
    └── CsvExporter.java       .csv
```

Поток вызовов: `Console UI -> Service -> Repository -> PostgreSQL`.
SQL-запросов в `Main` нет, проверок предметной области в репозиториях нет.

## Схема базы данных

```mermaid
erDiagram
    CLIENTS ||--o{ LEGAL_REQUESTS : "подаёт"
    LAWYERS ||--o{ LEGAL_REQUESTS : "исполняет"

    CLIENTS {
        bigserial id PK
        varchar   full_name
        varchar   phone
        varchar   email UK
        date      registered_at
    }
    LAWYERS {
        bigserial id PK
        varchar   full_name
        varchar   phone
        varchar   specialization
        varchar   license_number UK
    }
    LEGAL_REQUESTS {
        bigserial id PK
        bigint    client_id FK
        bigint    lawyer_id FK "NULL до назначения"
        varchar   subject
        text      description
        varchar   category
        varchar   priority
        varchar   status
        date      created_at
        date      deadline
        date      closed_at
        text      resolution
        numeric   fee
    }
```

`legal_requests.client_id -> clients.id` — `ON DELETE RESTRICT`.
`legal_requests.lawyer_id -> lawyers.id` — `ON DELETE SET NULL`.

## Бизнес-правила

| № | Правило | Где реализовано |
|---|---------|-----------------|
| 1 | Обращение нельзя завести на несуществующего клиента | `LegalRequestService.create` |
| 2 | Тема, описание, вид услуги и приоритет обязательны; стоимость не отрицательна | `Validator` + `LegalRequestService.create` |
| 3 | Срок исполнения не может быть раньше даты регистрации | `LegalRequestService.create`, `CHECK ck_requests_deadline` |
| 4 | Специализация юриста должна совпадать с видом услуги | `LegalRequestService.assignLawyer` |
| 5 | У юриста не более 5 дел в статусах «Назначено» и «В работе» | `LegalRequestService.assignLawyer` + `countActiveByLawyer` |
| 6 | Разрешены только переходы статусов, заданные автоматом; из «Закрыто» и «Отклонено» переходов нет | `RequestStatus.canTransitionTo` |
| 7 | Закрыть обращение можно только из статуса «В работе» и только с описанием результата | `LegalRequestService.close`, `CHECK ck_requests_closed_fields` |
| 8 | Клиента с незакрытыми обращениями удалить нельзя | `ClientService.delete` + `FK ON DELETE RESTRICT` |
| 9 | Email клиента уникален и проверяется по формату | `ClientService.create`, `UNIQUE uq_clients_email` |
| 10 | Удалить можно только обращение в статусе «Новое» | `LegalRequestService.delete` |

Правила продублированы ограничениями БД там, где это возможно: приложение даёт понятное
сообщение, база гарантирует целостность даже при правке данных мимо приложения.

## Соответствие требованиям задания

| Требование | Реализация |
|------------|-----------|
| Интерактивное меню, возврат в меню после операции | `Main.mainMenu` и подменю, бесконечные циклы `while (true)` |
| Две связанные сущности | `clients` / `lawyers` — `legal_requests` |
| CRUD основной сущности | пункты 1–8 меню «Обращения» |
| Поиск (минимум 2) | по клиенту, по тексту обращения, по ФИО юриста |
| Фильтрация (минимум 2) | по статусу, по виду услуги, по юристу, по периоду, просроченные |
| Сортировка (минимум 2) | по дате, приоритету, сроку, стоимости — `LegalRequestService.sortedBy` |
| Статистика (минимум 5 показателей) | 12 показателей + разрез по видам услуг, `StatisticsService` |
| Экспорт | `.xlsx` через POI, дополнительно `.csv` |
| enum | `RequestStatus`, `ServiceCategory`, `Priority`, `SortField` |
| Интерфейсы | `CrudRepository<T, ID>`, `Exporter` |
| Полиморфизм | `Person` -> `Client` / `Lawyer`; `Exporter` -> `ExcelExporter` / `CsvExporter` |
| Коллекции | `List`, `ArrayList`, `Map`, `LinkedHashMap`, `EnumMap`, `Comparator` |
| Собственные исключения | пакет `exception`, общий предок `AppException` |
| Обработка некорректного ввода | методы `readInt`, `readLong`, `readMoney`, `readDate`, `readEnum` в `Main` |
| JDBC | `Connection`, `PreparedStatement`, `ResultSet`, try-with-resources, только параметризованные запросы |
| Ограничения БД | `PRIMARY KEY`, `FOREIGN KEY`, `NOT NULL`, `UNIQUE`, `CHECK` в `schema.sql` |
| Тестовые данные | 6 клиентов, 6 юристов, 13 обращений, 6 статусов, есть просроченные |

## Что показать на защите

- `Main.run(String, Runnable)` — единая точка перехвата: программа не падает ни на
  ошибке ввода, ни на нарушении бизнес-правила, ни на ошибке SQL.
- `RequestStatus.allowedTransitions()` — автомат статусов живёт в модели, а не в меню.
- `LegalRequestRepository.selectWithParams` — все значения подставляются через
  `PreparedStatement`, конкатенации пользовательского ввода в SQL нет.
- `Exporter exporter = new ExcelExporter();` в `Main.exportMenu` — переменная объявлена
  типом интерфейса, реализация подставляется полиморфно.
- Отличие `Statement` от `PreparedStatement`: предкомпиляция плана и экранирование
  параметров, из-за чего SQL-инъекция через `PreparedStatement` невозможна.
