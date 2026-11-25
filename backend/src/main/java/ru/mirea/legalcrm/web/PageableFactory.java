package ru.mirea.legalcrm.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.error.BadRequestException;

import java.util.Map;

/**
 * Создаёт Pageable только из белого списка полей сортировки и ограничивает размер страницы.
 * Имя поля из запроса никогда не попадает в запрос к БД напрямую.
 */
@Component
public class PageableFactory {
    public static final int MAX_PAGE_SIZE = 100;

    private static final Map<String, String> REQUEST_FIELDS = Map.ofEntries(
            Map.entry("number", "number"),
            Map.entry("subject", "subject"),
            Map.entry("created", "createdAt"),
            Map.entry("updated", "updatedAt"),
            Map.entry("deadline", "deadline"),
            Map.entry("fee", "fee"),
            Map.entry("status", "status"),
            Map.entry("client", "client.fullName"),
            Map.entry("lawyer", "lawyer.fullName"));

    private static final Map<String, String> CLIENT_FIELDS = Map.of(
            "name", "fullName", "email", "email", "registered", "registeredAt", "updated", "updatedAt");

    private static final Map<String, String> USER_FIELDS = Map.of(
            "email", "email", "name", "displayName", "created", "createdAt", "updated", "updatedAt");

    private static final Map<String, String> AUDIT_FIELDS = Map.of(
            "occurred", "occurredAt", "actor", "actorEmail", "event", "eventType", "entity", "entityType");

    public Pageable requests(int page, int size, String sort) {
        return create(page, size, sort, REQUEST_FIELDS, "created,desc");
    }

    public Pageable clients(int page, int size, String sort) {
        return create(page, size, sort, CLIENT_FIELDS, "name,asc");
    }

    public Pageable users(int page, int size, String sort) {
        return create(page, size, sort, USER_FIELDS, "email,asc");
    }

    public Pageable audit(int page, int size, String sort) {
        return create(page, size, sort, AUDIT_FIELDS, "occurred,desc");
    }

    private static Pageable create(int page, int size, String sort, Map<String, String> allowed, String defaultSort) {
        if (page < 0) {
            throw new BadRequestException("Номер страницы не может быть отрицательным");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Размер страницы должен быть от 1 до " + MAX_PAGE_SIZE);
        }
        String effective = sort == null || sort.isBlank() ? defaultSort : sort;
        String[] parts = effective.split(",", 2);
        String field = allowed.get(parts[0].trim());
        if (field == null) {
            throw new BadRequestException("Недопустимое поле сортировки: доступны " + String.join(", ", allowed.keySet()));
        }
        Sort.Direction direction = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc")
                ? Sort.Direction.DESC : Sort.Direction.ASC;
        // Второй ключ делает порядок стабильным при равных значениях (страницы не «перемешиваются»).
        Sort order = Sort.by(direction, field);
        if (!field.equals("createdAt") && !field.equals("occurredAt")) {
            order = order.and(Sort.by(Sort.Direction.DESC, allowed == AUDIT_FIELDS ? "occurredAt" : "createdAt"));
        }
        return PageRequest.of(page, size, order);
    }
}
