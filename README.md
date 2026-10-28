# Учёт обращений по юридическим услугам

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

JAR с JavaFX собирается для ОС и архитектуры, на которой выполнена сборка. Для другой платформы соберите проект там заново. Основной способ запуска — `mvn javafx:run`.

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

- [Что реализовано и где находится код](docs/IMPLEMENTATION_CHEATSHEET.md)
- [Ответы по всем темам защиты](docs/DEFENSE_CHEATSHEET.md)
- [Результаты проверки](docs/VERIFICATION.md)
