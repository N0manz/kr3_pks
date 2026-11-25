package ru.mirea.legalcrm.filter;

import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Типобезопасная модель фильтра обращений.
 * Собирается из явных query-параметров и «умной» строки поиска, затем превращается в Specification.
 *
 * @param terms      слова свободного поиска: каждое должно найтись хотя бы в одном текстовом поле
 * @param lawyerId   фильтр по справочнику юристов
 * @param unassigned только обращения без исполнителя
 * @param lawyerName подстрока ФИО юриста (из умного поиска «юрист:Белова»)
 * @param archive    активные, архивные или все записи
 * @param fees       ограничения числового показателя: стоимость &gt; 10000 и т.п.
 */
public record RequestFilter(
        List<String> terms,
        UUID lawyerId,
        boolean unassigned,
        String lawyerName,
        UUID clientId,
        RequestStatus status,
        ServiceCategory category,
        Priority priority,
        Boolean paid,
        RiskLevel risk,
        String tag,
        ArchiveScope archive,
        List<FeeConstraint> fees) {

    public enum ArchiveScope { ACTIVE, ARCHIVED, ALL }

    public enum Operator { LT, LTE, EQ, GTE, GT }

    public record FeeConstraint(Operator operator, BigDecimal value) {
    }

    public static RequestFilter empty() {
        return new RequestFilter(List.of(), null, false, null, null, null, null, null, null, null, null,
                ArchiveScope.ACTIVE, List.of());
    }
}
