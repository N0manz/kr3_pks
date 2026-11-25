# Учёт обращений по юридическим услугам (Legal CRM)

| Часть | Технологии | Каталог |
|---|---|---|
| КР №1 — консоль и база | Java, JDBC, PostgreSQL | `src/` (`ru.mirea.legalservice.Main`), `schema.sql` |
| КР №2 — настольный клиент | JavaFX 21, FXML, JDBC | `src/`, корневой `pom.xml` |
| **КР №3 — сервер и веб-клиент** | Spring Boot 3.5, Spring Security + JWT, JPA, Flyway, PostgreSQL 17, Swagger, Docker Compose, **React 19 + TypeScript + Vite** | `backend/`, `frontend/` |

## КР №3: REST API и React-клиент

Backend продолжает модель КР №1: основная сущность — обращение, справочник — юристы, связанная сущность —
клиенты. Миграция `V1` — схема и данные `schema.sql` без изменений, `V2`–`V4` переводят их на модель REST API.
React-клиент собран в `backend/src/main/resources/static`, поэтому система открывается одним адресом.

### Запуск через Docker

Docker Desktop должен быть запущен. Из корня проекта:

```sh
cp .env.example .env            # один раз; задайте пароли и секрет (команды подсказаны в файле)
./backend/start-compose.sh      # Windows: powershell -ExecutionPolicy Bypass -File .\backend\start-compose.ps1
```

То же самое напрямую:

```sh
docker compose --env-file .env -f backend/docker-compose.yml up -d --wait
docker compose --env-file .env -f backend/docker-compose.yml ps
```

Первый запуск скачивает зависимости Maven (несколько минут). Адреса:

| Назначение | Адрес |
|---|---|
| Веб-интерфейс (React) | http://localhost:8080/ |
| Swagger UI (администратор) | http://localhost:8080/swagger-ui.html |
| REST API / OpenAPI | http://localhost:8080/api · http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |
| PostgreSQL | `jdbc:postgresql://localhost:55434/legal_crm`, пользователь и пароль — из `.env` |

Вход: `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` из `.env`. При первом входе система требует сменить
временный пароль. Остальных пользователей (Наблюдатель, Менеджер) создаёт администратор в разделе «Пользователи».

Остановка с сохранением данных: `./backend/stop-compose.sh` или
`docker compose --env-file .env -f backend/docker-compose.yml down` (без `-v`).

### Разработка

```sh
cd backend && mvn test                 # 30 тестов (H2), Docker не нужен
cd frontend && npm install && npm run dev    # http://localhost:5173, /api проксируется на :8080
cd frontend && npm run build           # пересобрать React в backend/src/main/resources/static
```

Backend без Docker, с любой PostgreSQL:
`SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/legal_crm SPRING_DATASOURCE_USERNAME=… SPRING_DATASOURCE_PASSWORD=… JWT_SECRET_BASE64=… mvn spring-boot:run`.
Если указать базу КР №1 (таблицы есть, истории Flyway нет), Flyway выполнит baseline на версии 1 и применит
только `V2`–`V4`. После этого ключи станут UUID и JavaFX-клиент КР №2 с этой базой работать перестанет, поэтому
используйте копию базы.

Подробно: [шпаргалка КР №3](docs/KR3_CHEATSHEET.md) и [вопросы к защите КР №3](docs/KR3_QUESTIONS.md).

---

# КР №2: JavaFX-клиент

Java 21, JavaFX 21, FXML, Maven, JDBC и PostgreSQL. Приложение КР №2 продолжает модель, сервисы и базу КР №1. Интерфейс содержит обращения, клиентов, юристов и статистику.

## Запуск с существующей базой КР №1

1. Установить JDK 21 и Maven 3.9+, выбрать JDK 21 для Maven в IDE или через `JAVA_HOME`.
2. Проверить `src/main/resources/db.properties`: `db.url`, `db.user`, `db.password` должны указывать на вашу базу КР №1.
3. Выполнить из корня:

```sh
mvn test
mvn javafx:run
```

Настройки также задаются переменными `LEGAL_DB_URL`, `LEGAL_DB_USER`, `LEGAL_DB_PASSWORD`. Приоритет: параметры JVM `db.*` → переменные окружения → `db.properties`. Файл `.env` Java самостоятельно не читает. Пароли в Java-классах отсутствуют.

Если БД недоступна, окно откроется с понятной ошибкой. Исправьте подключение и нажмите «Обновить».

## Отдельная учебная база через Docker

Docker Desktop должен быть запущен. Следующая команда создаёт отдельную базу на порту **55433**, не меняя существующую базу КР №1:

```sh
docker compose --env-file .env.example up -d --wait
docker compose --env-file .env.example ps
```

На пустом Docker volume автоматически выполняется `schema.sql`: 6 клиентов, 6 юристов, 13 обращений. Скрипт содержит `DROP TABLE`; вручную запускайте его только для базы, данные которой можно пересоздать. При повторном запуске контейнера инициализация не повторяется.

Для подключения приложения к этой базе установите в `db.properties`:

```properties
db.url=jdbc:postgresql://localhost:55433/legal_requests
db.user=legal_app
db.password=legal_local_password
```

Либо Linux/macOS без изменения файла:

```sh
LEGAL_DB_URL=jdbc:postgresql://localhost:55433/legal_requests \
LEGAL_DB_USER=legal_app LEGAL_DB_PASSWORD=legal_local_password mvn javafx:run
```

PowerShell:

```powershell
$env:LEGAL_DB_URL = 'jdbc:postgresql://localhost:55433/legal_requests'
$env:LEGAL_DB_USER = 'legal_app'
$env:LEGAL_DB_PASSWORD = 'legal_local_password'
mvn javafx:run
```

Остановка с сохранением данных:

```sh
docker compose --env-file .env.example down
```

Не добавляйте `-v`, если данные нужно сохранить. `.env.example` содержит локальные учебные реквизиты; для своих используйте `.env` и передавайте его через `--env-file .env`.

## Сборка и проверки

```sh
mvn clean package
java -jar target/legal-requests.jar
```

По умолчанию JAR с JavaFX собирается для ОС и архитектуры, на которой выполнена сборка. Целевые зависимости также можно выбрать явно через `javafx.platform`, как в примере ниже. Основной способ запуска — `mvn javafx:run`.

### Сборка в Docker для macOS Apple Silicon

Запустите из корня проекта:

```sh
docker run --rm \
  -v "$PWD":/workspace \
  -v legal_maven_cache:/root/.m2 \
  -w /workspace \
  maven:3.9.11-eclipse-temurin-21 \
  mvn -U -B -ntp -Djavafx.platform=mac-aarch64 clean package
```

Сборка выполняется в Linux-контейнере, а JAR включает JavaFX для macOS ARM64. Явный параметр необходим: без него на Apple Silicon Maven пытается скачать `linux-aarch64:21.0.8`, отсутствующие в Maven Central. Результат — `target/legal-requests.jar`, запускать его нужно на Mac с Java 21.

Запуск с отдельной учебной PostgreSQL из `.env.example`:

```sh
LEGAL_DB_URL=jdbc:postgresql://localhost:55433/legal_requests \
LEGAL_DB_USER=legal_app LEGAL_DB_PASSWORD=legal_local_password \
java -jar target/legal-requests.jar
```

В контейнере выполняются обычные тесты. Не включайте `legal.fx.tests` при этой сборке: графические проверки для macOS выполняются на самом Mac.

`mvn test` проверяет бизнес-правила, поиск, фильтры, валидацию и экспорт. Проверки с реальной PostgreSQL включаются отдельно: `mvn -Dlegal.db.tests=true test`. Они создают временную схему `legal_test_*` и удаляют её после проверки; пользователь БД должен иметь право `CREATE SCHEMA`. Параметры подключения задаются как при запуске приложения.

При доступном графическом рабочем столе: `mvn -Dlegal.fx.tests=true test` дополнительно проверяет FXML и загрузку таблицы из БД. Обе проверки можно включить вместе.

Старый консольный режим КР №1 сохранён: `mvn -Dmain.class=ru.mirea.legalservice.Main exec:java`.

## Готовый пример из context.md

В приложенном архиве `.env` расположен внутри `backend`, поэтому используются команды:

```sh
cd example/student-hub-suite-rebuilt
docker compose --env-file backend/.env -f backend/docker-compose.yml up -d --wait db backend
docker compose --env-file backend/.env -f backend/docker-compose.yml ps
curl http://localhost:8080/actuator/health
```

Откройте `http://localhost:8080/`, затем запустите пример:

```sh
cd javafx-client
mvn javafx:run
```

Исправлен проброс PostgreSQL в примере: `55432:5432`; backend использует `db:5432`. Собственное приложение подключается к PostgreSQL напрямую через JDBC. Spring и REST для его работы не требуются. Android для КР №2 запускать не нужно.

Остановка примера из его корня:

```sh
docker compose --env-file backend/.env -f backend/docker-compose.yml down
```

## Шпаргалки

- **КР №3:** [что сделано и где код](docs/KR3_CHEATSHEET.md) · [теоретические вопросы с ответами](docs/KR3_QUESTIONS.md) · [лайвкодинг: 46 задач с решениями](docs/KR3_LIVECODING.md) · [сброс пароля администратора](docs/KR3_RESET_PASSWORD.md)
- [Что реализовано и где находится код](docs/IMPLEMENTATION_CHEATSHEET.md)
- [Ответы по всем темам защиты](docs/DEFENSE_CHEATSHEET.md)
- [Collections и Stream API для livecoding](docs/COLLECTIONS_STREAM_CHEATSHEET.md)
- [Результаты проверки](docs/VERIFICATION.md)
