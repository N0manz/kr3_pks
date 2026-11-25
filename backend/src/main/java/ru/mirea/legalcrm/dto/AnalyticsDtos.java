package ru.mirea.legalcrm.dto;

import java.math.BigDecimal;
import java.util.List;

/** Сводные показатели аналитической панели. */
public final class AnalyticsDtos {
    private AnalyticsDtos() {
    }

    public record NamedCount(String key, String title, long count) {
    }

    public record AnalyticsResponse(
            long total,
            long active,
            long archived,
            long paid,
            long unpaid,
            long overdue,
            BigDecimal averageFee,
            BigDecimal totalFee,
            List<NamedCount> byLawyer,
            List<NamedCount> byStatus,
            List<NamedCount> byRisk,
            List<NamedCount> byCategory) {
    }
}
