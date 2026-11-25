package ru.mirea.legalcrm.service;

import org.junit.jupiter.api.Test;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.error.BusinessRuleException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Бизнес-правила КР №1: жизненный цикл, специализация и лимит нагрузки юриста. */
class RequestRulesTest {

    @Test
    void allowsLifecycleFromNewToClosed() {
        assertThatCode(() -> {
            RequestRules.requireTransition(RequestStatus.NEW, RequestStatus.ASSIGNED);
            RequestRules.requireTransition(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS);
            RequestRules.requireTransition(RequestStatus.IN_PROGRESS, RequestStatus.CLOSED);
        }).doesNotThrowAnyException();
    }

    @Test
    void forbidsSkippingStepsAndLeavingFinalStatus() {
        assertThatThrownBy(() -> RequestRules.requireTransition(RequestStatus.NEW, RequestStatus.CLOSED))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("запрещён");
        assertThatThrownBy(() -> RequestRules.requireTransition(RequestStatus.CLOSED, RequestStatus.IN_PROGRESS))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("статус конечный");
    }

    @Test
    void lawyerMustMatchCategoryAndBeActive() {
        Lawyer litigator = new Lawyer(UUID.randomUUID(), "Иванов Иван", "+7 900 000-00-00",
                ServiceCategory.LITIGATION, "MSK-1");
        assertThatCode(() -> RequestRules.requireLawyerFits(litigator, ServiceCategory.LITIGATION))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> RequestRules.requireLawyerFits(litigator, ServiceCategory.FAMILY_LAW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("специализируется");
        litigator.setActive(false);
        assertThatThrownBy(() -> RequestRules.requireLawyerFits(litigator, ServiceCategory.LITIGATION))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("отключён");
    }

    @Test
    void lawyerLoadIsLimitedToFiveCases() {
        Lawyer lawyer = new Lawyer(UUID.randomUUID(), "Петрова Анна", "+7 900 000-00-01",
                ServiceCategory.CORPORATE, "MSK-2");
        assertThatCode(() -> RequestRules.requireCapacity(lawyer, 4)).doesNotThrowAnyException();
        assertThatThrownBy(() -> RequestRules.requireCapacity(lawyer, 5))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("лимит");
    }

    @Test
    void closingRequiresResolutionAndActiveWorkCannotBeArchived() {
        assertThatThrownBy(() -> RequestRules.requireResolution("коротко"))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> RequestRules.requireArchivable(RequestStatus.IN_PROGRESS))
                .isInstanceOf(BusinessRuleException.class);
        assertThatCode(() -> RequestRules.requireArchivable(RequestStatus.CLOSED)).doesNotThrowAnyException();
    }
}
