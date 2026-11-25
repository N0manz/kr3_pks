package ru.mirea.legalcrm.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.dto.AnalyticsDtos.AnalyticsResponse;
import ru.mirea.legalcrm.dto.AnalyticsDtos.NamedCount;
import ru.mirea.legalcrm.repository.LegalRequestRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Сводка для аналитической панели. Агрегаты (COUNT, AVG, SUM, GROUP BY) считает PostgreSQL —
 * в память приложения записи не загружаются. Группировки — по активным (неархивным) обращениям.
 */
@Service
public class AnalyticsService {
    private final LegalRequestRepository requests;

    public AnalyticsService(LegalRequestRepository requests) {
        this.requests = requests;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse summary() {
        Double average = requests.averageFeeActive();
        BigDecimal averageFee = average == null ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP);

        List<NamedCount> byLawyer = requests.countActiveByLawyer().stream()
                .map(row -> new NamedCount(row[0] == null ? "NONE" : row[0].toString(),
                        row[1] == null ? "Не назначен" : row[1].toString(), ((Number) row[2]).longValue()))
                .toList();

        return new AnalyticsResponse(
                requests.count(),
                requests.countByArchivedFalse(),
                requests.countByArchivedTrue(),
                requests.countByArchivedFalseAndPaid(true),
                requests.countByArchivedFalseAndPaid(false),
                requests.countByArchivedFalseAndRiskLevel(RiskLevel.OVERDUE),
                averageFee,
                requests.totalFeeActive().setScale(2, RoundingMode.HALF_UP),
                byLawyer,
                enumCounts(requests.countActiveByStatus(), RequestStatus.class, RequestStatus::title),
                enumCounts(requests.countActiveByRisk(), RiskLevel.class, RiskLevel::title),
                enumCounts(requests.countActiveByCategory(), ServiceCategory.class, ServiceCategory::title));
    }

    /** Все значения enum в порядке объявления, включая нулевые: диаграмма не «прыгает». */
    private static <E extends Enum<E>> List<NamedCount> enumCounts(List<Object[]> rows, Class<E> type,
                                                                 java.util.function.Function<E, String> title) {
        Map<E, Long> counts = new EnumMap<>(type);
        for (Object[] row : rows) {
            counts.put(type.cast(row[0]), ((Number) row[1]).longValue());
        }
        List<NamedCount> result = new ArrayList<>();
        for (E value : type.getEnumConstants()) {
            result.add(new NamedCount(value.name(), title.apply(value), counts.getOrDefault(value, 0L)));
        }
        return result;
    }
}
