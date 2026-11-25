package ru.mirea.legalcrm.service;

import org.junit.jupiter.api.Test;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Бизнес-правило вычисляемого показателя «риск срыва срока». */
class RiskCalculatorTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 24);
    private final RiskCalculator calculator = new RiskCalculator();

    @Test
    void finishedRequestHasNoRisk() {
        assertThat(calculator.calculate(RequestStatus.CLOSED, Priority.URGENT, TODAY.minusDays(30), true, TODAY))
                .isEqualTo(RiskLevel.NOT_APPLICABLE);
        assertThat(calculator.calculate(RequestStatus.REJECTED, Priority.LOW, null, false, TODAY))
                .isEqualTo(RiskLevel.NOT_APPLICABLE);
    }

    @Test
    void passedDeadlineIsOverdue() {
        assertThat(calculator.calculate(RequestStatus.IN_PROGRESS, Priority.LOW, TODAY.minusDays(1), true, TODAY))
                .isEqualTo(RiskLevel.OVERDUE);
    }

    @Test
    void deadlineTodayOrInTwoDaysIsHigh() {
        assertThat(calculator.calculate(RequestStatus.IN_PROGRESS, Priority.NORMAL, TODAY, true, TODAY))
                .isEqualTo(RiskLevel.HIGH);
        assertThat(calculator.calculate(RequestStatus.ASSIGNED, Priority.NORMAL, TODAY.plusDays(2), true, TODAY))
                .isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void urgentRequestWithoutLawyerIsHigh() {
        assertThat(calculator.calculate(RequestStatus.NEW, Priority.URGENT, TODAY.plusDays(20), false, TODAY))
                .isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void weekLeftOrOnHoldIsMedium() {
        assertThat(calculator.calculate(RequestStatus.IN_PROGRESS, Priority.NORMAL, TODAY.plusDays(7), true, TODAY))
                .isEqualTo(RiskLevel.MEDIUM);
        assertThat(calculator.calculate(RequestStatus.ON_HOLD, Priority.LOW, TODAY.plusDays(30), true, TODAY))
                .isEqualTo(RiskLevel.MEDIUM);
    }

    @Test
    void comfortableDeadlineIsLow() {
        assertThat(calculator.calculate(RequestStatus.IN_PROGRESS, Priority.NORMAL, TODAY.plusDays(8), true, TODAY))
                .isEqualTo(RiskLevel.LOW);
        assertThat(calculator.calculate(RequestStatus.NEW, Priority.LOW, null, false, TODAY))
                .isEqualTo(RiskLevel.LOW);
    }
}
