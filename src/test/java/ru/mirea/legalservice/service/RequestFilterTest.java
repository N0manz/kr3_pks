package ru.mirea.legalservice.service;

import org.junit.jupiter.api.Test;
import ru.mirea.legalservice.model.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class RequestFilterTest {
    private LegalRequest request() {
        LegalRequest request = new LegalRequest(1, "Анализ договора", "Проверка рисков арендатора", ServiceCategory.CONTRACT_REVIEW,
                Priority.HIGH, LocalDate.now().minusDays(1), BigDecimal.TEN);
        request.setClientName("Иванова Анна");
        request.setLawyerName("Петров Сергей");
        return request;
    }

    @Test
    void searchUsesMeaningfulFieldsAndIgnoresCase() {
        for (String query : new String[]{"ДОГОВОРА", "рисков", "  Анна  ", "сергей", ""}) {
            assertTrue(new RequestFilter(query, null, null, false).matches(request()));
        }
        assertFalse(new RequestFilter("несуществующий", null, null, false).matches(request()));
    }

    @Test
    void combinesAllFiltersAndExcludesClosedOverdueRequests() {
        LegalRequest request = request();
        assertTrue(new RequestFilter("арендатора", RequestStatus.NEW, ServiceCategory.CONTRACT_REVIEW, true).matches(request));
        assertFalse(new RequestFilter("", RequestStatus.NEW, ServiceCategory.FAMILY_LAW, false).matches(request));
        assertFalse(new RequestFilter("", RequestStatus.IN_PROGRESS, null, false).matches(request));
        request.setStatus(RequestStatus.CLOSED);
        assertFalse(new RequestFilter("", null, null, true).matches(request));
    }
}
