package ru.mirea.legalservice.service;

import ru.mirea.legalservice.model.*;
import java.util.Locale;

/** Совмещает текстовый поиск и независимые фильтры списка обращений. */
public record RequestFilter(String query, RequestStatus status, ServiceCategory category, boolean overdue) {
    public boolean matches(LegalRequest request) {
        if (status != null && request.getStatus() != status) return false;
        if (category != null && request.getCategory() != category) return false;
        if (overdue && !request.isOverdue()) return false;
        String term = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return contains(request.getSubject(), term) || contains(request.getDescription(), term)
                || contains(request.getClientName(), term) || contains(request.getLawyerName(), term);
    }

    private boolean contains(String value, String term) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(term);
    }
}
