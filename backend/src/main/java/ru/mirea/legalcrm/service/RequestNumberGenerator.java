package ru.mirea.legalcrm.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.repository.LegalRequestRepository;

/**
 * Номер нового обращения LR-000123 из последовательности PostgreSQL.
 * Последовательность атомарна: два параллельных запроса не получат один номер.
 */
@Component
public class RequestNumberGenerator {
    private final JdbcTemplate jdbc;
    private final LegalRequestRepository requests;

    public RequestNumberGenerator(JdbcTemplate jdbc, LegalRequestRepository requests) {
        this.jdbc = jdbc;
        this.requests = requests;
    }

    public String next() {
        for (int attempt = 0; attempt < 50; attempt++) {
            Long value = jdbc.queryForObject("select nextval('legal_request_number_seq')", Long.class);
            String number = String.format("LR-%06d", value);
            // Номер мог быть занят вручную или CSV-импортом — тогда берём следующий.
            if (!requests.existsByNumberIgnoreCase(number)) {
                return number;
            }
        }
        throw new IllegalStateException("Не удалось подобрать свободный номер обращения");
    }
}
