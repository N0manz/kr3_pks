package ru.mirea.legalservice;

import ru.mirea.legalservice.exception.AppException;
import ru.mirea.legalservice.model.Client;
import ru.mirea.legalservice.model.Lawyer;
import ru.mirea.legalservice.model.LegalRequest;
import ru.mirea.legalservice.model.Priority;
import ru.mirea.legalservice.model.RequestStatus;
import ru.mirea.legalservice.model.ServiceCategory;
import ru.mirea.legalservice.repository.ClientRepository;
import ru.mirea.legalservice.repository.LawyerRepository;
import ru.mirea.legalservice.repository.LegalRequestRepository;
import ru.mirea.legalservice.service.ClientService;
import ru.mirea.legalservice.service.LawyerService;
import ru.mirea.legalservice.service.LegalRequestService;
import ru.mirea.legalservice.service.SortField;
import ru.mirea.legalservice.service.StatisticsService;
import ru.mirea.legalservice.util.CsvExporter;
import ru.mirea.legalservice.util.DatabaseManager;
import ru.mirea.legalservice.util.DatabaseViewer;
import ru.mirea.legalservice.util.ExcelExporter;
import ru.mirea.legalservice.util.Exporter;
import ru.mirea.legalservice.util.TablePrinter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Слой Console UI: печатает меню, читает и проверяет ввод, вызывает сервисы.
 * Бизнес-логики и SQL здесь нет — каждый пункт меню сводится к вызову сервиса
 * и передаче результата в TablePrinter.
 */
public class Main {

    private static final Scanner SCANNER = new Scanner(System.in);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final ClientRepository clientRepository = new ClientRepository();
    private static final LawyerRepository lawyerRepository = new LawyerRepository();
    private static final LegalRequestRepository requestRepository = new LegalRequestRepository();

    private static final ClientService clientService =
            new ClientService(clientRepository, requestRepository);
    private static final LawyerService lawyerService =
            new LawyerService(lawyerRepository, requestRepository);
    private static final LegalRequestService requestService =
            new LegalRequestService(requestRepository, clientRepository, lawyerRepository);
    private static final StatisticsService statisticsService =
            new StatisticsService(requestRepository, clientRepository, lawyerRepository);

    public static void main(String[] args) {
        System.out.println("Инициализация системы...");
        try {
            DatabaseManager.checkConnection();
        } catch (Exception e) {
            System.err.println("Ошибка подключения к базе данных: " + e.getMessage());
            System.err.println("Проверьте параметры в db.properties и что СУБД запущена.");
            return;
        }
        mainMenu();
        System.out.println("Работа завершена.");
    }

    // ==================== МЕНЮ ====================

    private static void mainMenu() {
        while (true) {
            printHeader("СИСТЕМА УЧЁТА ЮРИДИЧЕСКИХ ОБРАЩЕНИЙ");
            System.out.println("""
                    1. Клиенты
                    2. Юристы
                    3. Обращения
                    4. Поиск обращений
                    5. Фильтрация обращений
                    6. Статистика
                    7. Экспорт данных
                    8. Вывести таблицы базы данных
                    0. Выход""");

            switch (readInt("Выберите действие")) {
                case 1 -> clientsMenu();
                case 2 -> lawyersMenu();
                case 3 -> requestsMenu();
                case 4 -> searchMenu();
                case 5 -> filterMenu();
                case 6 -> run("Статистика", Main::showStatistics);
                case 7 -> exportMenu();
                case 8 -> run("Таблицы базы данных", DatabaseViewer::printTables);
                case 0 -> {
                    return;
                }
                default -> System.out.println("Нет такого пункта меню.");
            }
        }
    }

    private static void clientsMenu() {
        while (true) {
            printHeader("КЛИЕНТЫ");
            System.out.println("""
                    1. Добавить клиента
                    2. Все клиенты
                    3. Клиент по ID
                    4. Изменить клиента
                    5. Удалить клиента
                    0. Назад""");

            switch (readInt("Выберите действие")) {
                case 1 -> run("Добавление клиента", Main::createClient);
                case 2 -> run("Список клиентов", Main::listClients);
                case 3 -> run("Клиент по ID", Main::showClient);
                case 4 -> run("Изменение клиента", Main::updateClient);
                case 5 -> run("Удаление клиента", Main::deleteClient);
                case 0 -> {
                    return;
                }
                default -> System.out.println("Нет такого пункта меню.");
            }
        }
    }

    private static void lawyersMenu() {
        while (true) {
            printHeader("ЮРИСТЫ");
            System.out.println("""
                    1. Добавить юриста
                    2. Все юристы
                    3. Юристы по специализации
                    4. Текущая нагрузка юристов
                    0. Назад""");

            switch (readInt("Выберите действие")) {
                case 1 -> run("Добавление юриста", Main::createLawyer);
                case 2 -> run("Список юристов", Main::listLawyers);
                case 3 -> run("Юристы по специализации", Main::listLawyersBySpecialization);
                case 4 -> run("Нагрузка юристов", Main::showWorkload);
                case 0 -> {
                    return;
                }
                default -> System.out.println("Нет такого пункта меню.");
            }
        }
    }

    private static void requestsMenu() {
        while (true) {
            printHeader("ОБРАЩЕНИЯ КЛИЕНТОВ");
            System.out.println("""
                    1. Зарегистрировать обращение
                    2. Все обращения
                    3. Обращение по ID
                    4. Изменить обращение
                    5. Назначить юриста
                    6. Сменить статус
                    7. Закрыть обращение
                    8. Удалить обращение
                    9. Сортировка
                    0. Назад""");

            switch (readInt("Выберите действие")) {
                case 1 -> run("Регистрация обращения", Main::createRequest);
                case 2 -> run("Список обращений", Main::listRequests);
                case 3 -> run("Обращение по ID", Main::showRequest);
                case 4 -> run("Изменение обращения", Main::updateRequest);
                case 5 -> run("Назначение юриста", Main::assignLawyer);
                case 6 -> run("Смена статуса", Main::changeStatus);
                case 7 -> run("Закрытие обращения", Main::closeRequest);
                case 8 -> run("Удаление обращения", Main::deleteRequest);
                case 9 -> sortMenu();
                case 0 -> {
                    return;
                }
                default -> System.out.println("Нет такого пункта меню.");
            }
        }
    }

    private static void searchMenu() {
        printHeader("ПОИСК ОБРАЩЕНИЙ");
        System.out.println("""
                1. По ФИО или телефону клиента
                2. По теме и тексту обращения
                3. По ФИО юриста
                0. Назад""");

        switch (readInt("Выберите действие")) {
            case 1 -> run("Поиск по клиенту", () -> {
                String query = readNonEmpty("Фрагмент ФИО или телефона");
                TablePrinter.printRequests(requestService.searchByClient(query));
            });
            case 2 -> run("Поиск по тексту", () -> {
                String query = readNonEmpty("Ключевое слово");
                TablePrinter.printRequests(requestService.searchByText(query));
            });
            case 3 -> run("Поиск по юристу", () -> {
                String query = readNonEmpty("Фрагмент ФИО юриста");
                TablePrinter.printRequests(requestService.searchByLawyerName(query));
            });
            default -> {
            }
        }
    }

    private static void filterMenu() {
        printHeader("ФИЛЬТРАЦИЯ ОБРАЩЕНИЙ");
        System.out.println("""
                1. По статусу
                2. По виду услуги
                3. По юристу
                4. По диапазону дат регистрации
                5. Только просроченные
                0. Назад""");

        switch (readInt("Выберите действие")) {
            case 1 -> run("Фильтр по статусу", () -> {
                RequestStatus status = readEnum("Статус", RequestStatus.class);
                TablePrinter.printRequests(requestService.filterByStatus(status));
            });
            case 2 -> run("Фильтр по виду услуги", () -> {
                ServiceCategory category = readEnum("Вид услуги", ServiceCategory.class);
                TablePrinter.printRequests(requestService.filterByCategory(category));
            });
            case 3 -> run("Фильтр по юристу", () -> {
                long lawyerId = readLong("ID юриста");
                TablePrinter.printRequests(requestService.filterByLawyer(lawyerId));
            });
            case 4 -> run("Фильтр по датам", () -> {
                LocalDate from = readDate("Дата с (дд.мм.гггг)");
                LocalDate to = readDate("Дата по (дд.мм.гггг)");
                TablePrinter.printRequests(requestService.filterByPeriod(from, to));
            });
            case 5 -> run("Просроченные обращения",
                    () -> TablePrinter.printRequests(requestService.findOverdue()));
            default -> {
            }
        }
    }

    private static void sortMenu() {
        run("Сортировка обращений", () -> {
            SortField field = readEnum("Способ сортировки", SortField.class);
            TablePrinter.printRequests(requestService.sortedBy(field));
        });
    }

    private static void exportMenu() {
        printHeader("ЭКСПОРТ ДАННЫХ");
        System.out.println("""
                1. Экспорт обращений в Excel (.xlsx)
                2. Экспорт обращений в CSV
                0. Назад""");

        int choice = readInt("Выберите действие");
        if (choice == 1) {
            // Переменная объявлена типом интерфейса — реализация подставляется полиморфно
            Exporter exporter = new ExcelExporter();
            run("Экспорт в Excel", () -> export(exporter, "requests"));
        }
        if (choice == 2) {
            Exporter exporter = new CsvExporter();
            run("Экспорт в CSV", () -> export(exporter, "requests"));
        }
    }

    // ==================== СЦЕНАРИИ: КЛИЕНТЫ ====================

    private static void createClient() {
        String fullName = readNonEmpty("ФИО клиента");
        String phone = readNonEmpty("Телефон");
        String email = readNonEmpty("Email");

        Client client = clientService.create(fullName, phone, email);
        System.out.println("Клиент сохранён, присвоен ID " + client.getId());
    }

    private static void listClients() {
        TablePrinter.printClients(clientService.findAll());
    }

    private static void showClient() {
        long id = readLong("ID клиента");
        Client client = clientService.findById(id);
        TablePrinter.printClients(List.of(client));
    }

    private static void updateClient() {
        long id = readLong("ID клиента");
        Client current = clientService.findById(id);
        System.out.println("Текущее значение: " + current.getFullName()
                + ", " + current.getPhone() + ", " + current.getEmail());
        System.out.println("Пустая строка оставляет прежнее значение.");

        String fullName = readOptional("Новое ФИО");
        String phone = readOptional("Новый телефон");
        String email = readOptional("Новый email");

        clientService.update(id, fullName, phone, email);
        System.out.println("Данные клиента обновлены.");
    }

    private static void deleteClient() {
        long id = readLong("ID клиента");
        if (!confirm("Удалить клиента #" + id + "?")) {
            System.out.println("Удаление отменено.");
            return;
        }
        clientService.delete(id);
        System.out.println("Клиент удалён.");
    }

    // ==================== СЦЕНАРИИ: ЮРИСТЫ ====================

    private static void createLawyer() {
        String fullName = readNonEmpty("ФИО юриста");
        String phone = readNonEmpty("Телефон");
        ServiceCategory specialization = readEnum("Специализация", ServiceCategory.class);
        String license = readNonEmpty("Номер удостоверения");

        Lawyer lawyer = lawyerService.create(fullName, phone, specialization, license);
        System.out.println("Юрист сохранён, присвоен ID " + lawyer.getId());
    }

    private static void listLawyers() {
        TablePrinter.printLawyers(lawyerService.findAll());
    }

    private static void listLawyersBySpecialization() {
        ServiceCategory specialization = readEnum("Специализация", ServiceCategory.class);
        TablePrinter.printLawyers(lawyerService.findBySpecialization(specialization));
    }

    private static void showWorkload() {
        TablePrinter.printWorkload(lawyerService.workload());
        System.out.println("Лимит на одного юриста: "
                + LegalRequestService.MAX_ACTIVE_PER_LAWYER + " дел в работе.");
    }

    // ==================== СЦЕНАРИИ: ОБРАЩЕНИЯ ====================

    private static void createRequest() {
        long clientId = readLong("ID клиента");
        String subject = readNonEmpty("Тема обращения");
        String description = readNonEmpty("Описание ситуации");
        ServiceCategory category = readEnum("Вид услуги", ServiceCategory.class);
        Priority priority = readEnum("Приоритет", Priority.class);

        LocalDate defaultDeadline = LocalDate.now().plusDays(category.getStandardTermDays());
        LocalDate deadline = readDateOrDefault("Срок исполнения (дд.мм.гггг)", defaultDeadline);
        BigDecimal fee = readMoney("Стоимость услуги, руб.");

        LegalRequest request = requestService.create(clientId, subject, description,
                category, priority, deadline, fee);
        System.out.println("Обращение зарегистрировано, присвоен ID " + request.getId());
    }

    private static void listRequests() {
        TablePrinter.printRequests(requestService.findAll());
    }

    private static void showRequest() {
        long id = readLong("ID обращения");
        TablePrinter.printRequestCard(requestService.findById(id));
    }

    private static void updateRequest() {
        long id = readLong("ID обращения");
        LegalRequest current = requestService.findById(id);
        TablePrinter.printRequestCard(current);
        System.out.println("Пустая строка оставляет прежнее значение.");

        String subject = readOptional("Новая тема");
        String description = readOptional("Новое описание");

        Priority priority = null;
        if (confirm("Изменить приоритет?")) {
            priority = readEnum("Новый приоритет", Priority.class);
        }

        requestService.update(id, subject, description, priority);
        System.out.println("Обращение обновлено.");
    }

    private static void assignLawyer() {
        long requestId = readLong("ID обращения");
        LegalRequest request = requestService.findById(requestId);
        System.out.println("Вид услуги обращения: " + request.getCategory().getTitle());

        List<Lawyer> suitable = lawyerService.findBySpecialization(request.getCategory());
        System.out.println("Юристы подходящей специализации:");
        TablePrinter.printLawyers(suitable);

        long lawyerId = readLong("ID юриста");
        requestService.assignLawyer(requestId, lawyerId);
        System.out.println("Юрист назначен, обращение переведено в статус \""
                + RequestStatus.ASSIGNED.getTitle() + "\".");
    }

    private static void changeStatus() {
        long id = readLong("ID обращения");
        LegalRequest request = requestService.findById(id);
        System.out.println("Текущий статус: " + request.getStatus().getTitle());
        System.out.println("Допустимые переходы: " + request.getStatus().allowedTransitions());

        RequestStatus target = readEnum("Новый статус", RequestStatus.class);
        requestService.changeStatus(id, target);
        System.out.println("Статус изменён на \"" + target.getTitle() + "\".");
    }

    private static void closeRequest() {
        long id = readLong("ID обращения");
        String resolution = readNonEmpty("Результат оказания услуги");
        requestService.close(id, resolution);
        System.out.println("Обращение закрыто " + LocalDate.now().format(DATE_FORMAT) + ".");
    }

    private static void deleteRequest() {
        long id = readLong("ID обращения");
        if (!confirm("Удалить обращение #" + id + "?")) {
            System.out.println("Удаление отменено.");
            return;
        }
        requestService.delete(id);
        System.out.println("Обращение удалено.");
    }

    // ==================== СТАТИСТИКА И ЭКСПОРТ ====================

    private static void showStatistics() {
        TablePrinter.printStatistics(statisticsService.collect());
    }

    private static void export(Exporter exporter, String defaultName) {
        String fileName = readWithDefault("Имя файла", defaultName + exporter.getExtension());
        if (!fileName.endsWith(exporter.getExtension())) {
            fileName = fileName + exporter.getExtension();
        }

        List<LegalRequest> requests = requestService.findAll();
        exporter.export(requests, fileName);

        System.out.println("Выгружено записей: " + requests.size());
        System.out.println("Формат: " + exporter.getFormatName());
        System.out.println("Файл: " + java.nio.file.Path.of(fileName).toAbsolutePath());
    }

    // ==================== ВВОД И ОБРАБОТКА ОШИБОК ====================

    /**
     * Единая точка перехвата: приложение не падает ни на ошибке ввода,
     * ни на нарушении бизнес-правила, ни на ошибке SQL.
     */
    private static void run(String title, Runnable action) {
        System.out.println("\n--- " + title + " ---");
        try {
            action.run();
        } catch (AppException e) {
            // ValidationException, BusinessException, EntityNotFoundException, DatabaseException
            System.out.println("Ошибка: " + e.getMessage());
        } catch (RuntimeException e) {
            System.out.println("Непредвиденная ошибка: " + e.getMessage());
        }
        pause();
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String line = SCANNER.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Ошибка: значение должно быть целым числом.");
            }
        }
    }

    private static long readLong(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String line = SCANNER.nextLine().trim();
            try {
                long value = Long.parseLong(line);
                if (value <= 0) {
                    System.out.println("Ошибка: ID должен быть положительным.");
                    continue;
                }
                return value;
            } catch (NumberFormatException e) {
                System.out.println("Ошибка: ID должен быть целым числом.");
            }
        }
    }

    private static String readNonEmpty(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String line = SCANNER.nextLine().trim();
            if (!line.isEmpty()) {
                return line;
            }
            System.out.println("Ошибка: значение не может быть пустым.");
        }
    }

    private static String readOptional(String prompt) {
        System.out.print(prompt + ": ");
        String line = SCANNER.nextLine().trim();
        if (line.isEmpty()) {
            return null;
        }
        return line;
    }

    private static String readWithDefault(String prompt, String defaultValue) {
        System.out.print(prompt + " [" + defaultValue + "]: ");
        String line = SCANNER.nextLine().trim();
        if (line.isEmpty()) {
            return defaultValue;
        }
        return line;
    }

    private static BigDecimal readMoney(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String line = SCANNER.nextLine().trim().replace(',', '.');
            try {
                BigDecimal value = new BigDecimal(line);
                if (value.signum() < 0) {
                    System.out.println("Ошибка: сумма не может быть отрицательной.");
                    continue;
                }
                return value.setScale(2, RoundingMode.HALF_UP);
            } catch (NumberFormatException e) {
                System.out.println("Ошибка: введите сумму, например 15000.00");
            }
        }
    }

    private static LocalDate readDate(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            Optional<LocalDate> parsed = parseDate(SCANNER.nextLine().trim());
            if (parsed.isPresent()) {
                return parsed.get();
            }
            System.out.println("Ошибка: дата в формате дд.мм.гггг, например 01.12.2026");
        }
    }

    private static LocalDate readDateOrDefault(String prompt, LocalDate defaultValue) {
        while (true) {
            System.out.print(prompt + " [" + defaultValue.format(DATE_FORMAT) + "]: ");
            String line = SCANNER.nextLine().trim();
            if (line.isEmpty()) {
                return defaultValue;
            }
            Optional<LocalDate> parsed = parseDate(line);
            if (parsed.isPresent()) {
                return parsed.get();
            }
            System.out.println("Ошибка: дата в формате дд.мм.гггг");
        }
    }

    private static Optional<LocalDate> parseDate(String line) {
        try {
            return Optional.of(LocalDate.parse(line, DATE_FORMAT));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /**
     * Обобщённый выбор константы перечисления: печатает варианты и принимает
     * как номер, так и имя константы. Работает с любым enum предметной модели.
     */
    private static <E extends Enum<E>> E readEnum(String prompt, Class<E> type) {
        E[] values = type.getEnumConstants();
        System.out.println(prompt + ":");
        for (int i = 0; i < values.length; i++) {
            System.out.printf("  %d) %s%n", i + 1, values[i]);
        }
        while (true) {
            System.out.print("Ваш выбор: ");
            String line = SCANNER.nextLine().trim();
            try {
                int index = Integer.parseInt(line);
                if (index >= 1 && index <= values.length) {
                    return values[index - 1];
                }
                System.out.printf("Ошибка: введите число от 1 до %d.%n", values.length);
                continue;
            } catch (NumberFormatException ignored) {
                // введено не число — пробуем разобрать как имя константы
            }
            try {
                return Enum.valueOf(type, line.toUpperCase());
            } catch (IllegalArgumentException e) {
                System.out.println("Ошибка: нет такого значения.");
            }
        }
    }

    private static boolean confirm(String question) {
        System.out.print(question + " (да/нет): ");
        String line = SCANNER.nextLine().trim().toLowerCase();
        return line.equals("да") || line.equals("д") || line.equals("y") || line.equals("yes");
    }

    private static void printHeader(String title) {
        String line = "=".repeat(50);
        System.out.println("\n" + line);
        System.out.println("   " + title);
        System.out.println(line);
    }

    private static void pause() {
        System.out.print("\nНажмите Enter для продолжения...");
        SCANNER.nextLine();
    }
}
