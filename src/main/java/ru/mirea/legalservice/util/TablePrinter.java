package ru.mirea.legalservice.util;

import ru.mirea.legalservice.model.Client;
import ru.mirea.legalservice.model.Lawyer;
import ru.mirea.legalservice.model.LegalRequest;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Вывод коллекций в консоль в виде таблиц. Форматирование отделено от бизнес-логики. */
public final class TablePrinter {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private TablePrinter() {
    }

    public static void printClients(List<Client> clients) {
        if (clients.isEmpty()) {
            System.out.println("Записей не найдено.");
            return;
        }
        System.out.printf("%-5s %-28s %-18s %-28s %-12s%n",
                "ID", "ФИО", "Телефон", "Email", "Регистрация");
        System.out.println("-".repeat(95));
        for (Client client : clients) {
            System.out.printf("%-5d %-28s %-18s %-28s %-12s%n",
                    client.getId(),
                    cut(client.getFullName(), 28),
                    cut(client.getPhone(), 18),
                    cut(client.getEmail(), 28),
                    text(client.getRegisteredAt()));
        }
        System.out.println("Всего записей: " + clients.size());
    }

    public static void printLawyers(List<Lawyer> lawyers) {
        if (lawyers.isEmpty()) {
            System.out.println("Записей не найдено.");
            return;
        }
        System.out.printf("%-5s %-28s %-18s %-28s %-12s%n",
                "ID", "ФИО", "Телефон", "Специализация", "Удостоверение");
        System.out.println("-".repeat(95));
        for (Lawyer lawyer : lawyers) {
            System.out.printf("%-5d %-28s %-18s %-28s %-12s%n",
                    lawyer.getId(),
                    cut(lawyer.getFullName(), 28),
                    cut(lawyer.getPhone(), 18),
                    cut(lawyer.getSpecialization().getTitle(), 28),
                    text(lawyer.getLicenseNumber()));
        }
        System.out.println("Всего записей: " + lawyers.size());
    }

    public static void printRequests(List<LegalRequest> requests) {
        if (requests.isEmpty()) {
            System.out.println("Записей не найдено.");
            return;
        }
        System.out.printf("%-5s %-24s %-20s %-20s %-18s %-12s %-11s %-10s%n",
                "ID", "Тема", "Клиент", "Юрист", "Статус", "Приоритет", "Срок", "Стоимость");
        System.out.println("-".repeat(125));
        for (LegalRequest request : requests) {
            String deadline = text(request.getDeadline());
            if (request.isOverdue()) {
                deadline = deadline + "!";
            }
            System.out.printf("%-5d %-24s %-20s %-20s %-18s %-12s %-11s %-10s%n",
                    request.getId(),
                    cut(request.getSubject(), 24),
                    cut(request.getClientName(), 20),
                    cut(request.getLawyerName(), 20),
                    request.getStatus().getTitle(),
                    request.getPriority().getTitle(),
                    deadline,
                    text(request.getFee()));
        }
        System.out.println("Всего записей: " + requests.size());
        System.out.println("Знак ! у срока означает просрочку.");
    }

    /** Карточка одного обращения — полные значения без обрезки. */
    public static void printRequestCard(LegalRequest request) {
        System.out.println("-".repeat(60));
        System.out.println("Обращение #" + request.getId());
        System.out.println("Тема:           " + text(request.getSubject()));
        System.out.println("Описание:       " + text(request.getDescription()));
        System.out.println("Клиент:         " + text(request.getClientName())
                + " (ID " + request.getClientId() + ")");
        System.out.println("Юрист:          " + text(request.getLawyerName()));
        System.out.println("Вид услуги:     " + request.getCategory().getTitle());
        System.out.println("Приоритет:      " + request.getPriority().getTitle());
        System.out.println("Статус:         " + request.getStatus().getTitle());
        System.out.println("Зарегистрировано: " + text(request.getCreatedAt()));
        System.out.println("Срок:           " + text(request.getDeadline()));
        System.out.println("Закрыто:        " + text(request.getClosedAt()));
        System.out.println("Результат:      " + text(request.getResolution()));
        System.out.println("Стоимость:      " + text(request.getFee()));
        System.out.println("-".repeat(60));
    }

    public static void printWorkload(Map<Lawyer, Integer> workload) {
        if (workload.isEmpty()) {
            System.out.println("Юристы не заведены.");
            return;
        }
        System.out.printf("%-5s %-28s %-28s %-10s%n", "ID", "ФИО", "Специализация", "Дел в работе");
        System.out.println("-".repeat(75));
        for (Map.Entry<Lawyer, Integer> entry : workload.entrySet()) {
            Lawyer lawyer = entry.getKey();
            System.out.printf("%-5d %-28s %-28s %-10d%n",
                    lawyer.getId(),
                    cut(lawyer.getFullName(), 28),
                    cut(lawyer.getSpecialization().getTitle(), 28),
                    entry.getValue());
        }
    }

    public static void printStatistics(Map<String, String> statistics) {
        for (Map.Entry<String, String> entry : statistics.entrySet()) {
            System.out.printf("%-38s %s%n", entry.getKey() + ":", entry.getValue());
        }
    }

    /** Длинные значения обрезаются, иначе таблица разъезжается. */
    private static String cut(String value, int maxLength) {
        if (value == null) {
            return "-";
        }
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }

    /** Даты выводятся в привычном формате дд.мм.гггг, а не в ISO. */
    private static String text(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof LocalDate date) {
            return date.format(DATE_FORMAT);
        }
        return value.toString();
    }
}
