package ru.mirea.legalcrm.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.repository.LegalRequestRepository;
import ru.mirea.legalcrm.repository.RefreshSessionRepository;
import ru.mirea.legalcrm.repository.RequestRiskRow;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Риск зависит от «сегодня»: вчерашнее обращение с запасом времени сегодня может стать просроченным.
 * Поэтому значение пересчитывается при каждом изменении записи, а также при старте и каждую ночь
 * (см. {@link ScheduledJobs}).
 * Хранимое значение позволяет фильтровать и группировать по риску обычным индексом.
 */
@Service
public class RiskRecalculationService {
    private final LegalRequestRepository requests;
    private final RefreshSessionRepository sessions;
    private final RiskCalculator calculator;
    private final Clock clock;

    public RiskRecalculationService(LegalRequestRepository requests, RefreshSessionRepository sessions,
                                    RiskCalculator calculator, Clock clock) {
        this.requests = requests;
        this.sessions = sessions;
        this.calculator = calculator;
        this.clock = clock;
    }

    @Transactional
    public int recalculateAll() {
        LocalDate today = LocalDate.now(clock);
        Map<RiskLevel, List<UUID>> changes = new EnumMap<>(RiskLevel.class);
        for (RequestRiskRow row : requests.findRiskRows()) {
            RiskLevel actual = calculator.calculate(row.status(), row.priority(), row.deadline(),
                    row.lawyerId() != null, today);
            if (actual != row.riskLevel()) {
                changes.computeIfAbsent(actual, key -> new ArrayList<>()).add(row.id());
            }
        }
        int updated = 0;
        for (Map.Entry<RiskLevel, List<UUID>> entry : changes.entrySet()) {
            List<UUID> ids = entry.getValue();
            for (int from = 0; from < ids.size(); from += 500) {
                updated += requests.updateRisk(entry.getKey(), ids.subList(from, Math.min(ids.size(), from + 500)));
            }
        }
        return updated;
    }

    @Transactional
    public int removeExpiredSessions() {
        return sessions.deleteExpiredBefore(Instant.now().minus(1, ChronoUnit.DAYS));
    }
}
