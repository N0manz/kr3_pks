package ru.mirea.legalcrm.service;

import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Вычисляемый показатель «риск срыва срока». Чистая функция без обращения к БД,
 * поэтому правило легко проверить unit-тестом.
 *
 * <ol>
 *   <li>Закрыто / отклонено → NOT_APPLICABLE (риск не считается);</li>
 *   <li>срок уже прошёл → OVERDUE;</li>
 *   <li>до срока ≤ 2 дней, либо срочное обращение без юриста → HIGH;</li>
 *   <li>до срока ≤ 7 дней, срочное, приостановленное или высокий приоритет без юриста → MEDIUM;</li>
 *   <li>иначе → LOW.</li>
 * </ol>
 */
@Component
public class RiskCalculator {
    public static final int HIGH_RISK_DAYS = 2;
    public static final int MEDIUM_RISK_DAYS = 7;

    public RiskLevel calculate(RequestStatus status, Priority priority, LocalDate deadline,
                               boolean lawyerAssigned, LocalDate today) {
        if (status.isFinal()) {
            return RiskLevel.NOT_APPLICABLE;
        }
        if (deadline != null && deadline.isBefore(today)) {
            return RiskLevel.OVERDUE;
        }
        long daysLeft = deadline == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(today, deadline);
        boolean urgent = priority == Priority.URGENT;
        if (daysLeft <= HIGH_RISK_DAYS || (urgent && !lawyerAssigned)) {
            return RiskLevel.HIGH;
        }
        if (daysLeft <= MEDIUM_RISK_DAYS || urgent || status == RequestStatus.ON_HOLD
                || (priority == Priority.HIGH && !lawyerAssigned)) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }
}
