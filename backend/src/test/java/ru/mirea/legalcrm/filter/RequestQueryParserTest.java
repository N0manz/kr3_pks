package ru.mirea.legalcrm.filter;

import org.junit.jupiter.api.Test;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.filter.RequestFilter.ArchiveScope;
import ru.mirea.legalcrm.filter.RequestFilter.Operator;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Разбор строки поиска: команды на русском и английском, сравнение стоимости, кавычки. */
class RequestQueryParserTest {
    private final RequestQueryParser parser = new RequestQueryParser();

    @Test
    void emptyQueryShowsOnlyActiveRecords() {
        RequestFilter filter = parser.parse("  ");
        assertThat(filter.terms()).isEmpty();
        assertThat(filter.archive()).isEqualTo(ArchiveScope.ACTIVE);
    }

    @Test
    void parsesMixedRussianQuery() {
        RequestFilter filter = parser.parse(
                "Иванов статус:в_работе услуга:суд приоритет:срочный оплачено:нет риск:высокий тег:VIP стоимость>=10000,5");
        assertThat(filter.terms()).containsExactly("Иванов");
        assertThat(filter.status()).isEqualTo(RequestStatus.IN_PROGRESS);
        assertThat(filter.category()).isEqualTo(ServiceCategory.LITIGATION);
        assertThat(filter.priority()).isEqualTo(Priority.URGENT);
        assertThat(filter.paid()).isFalse();
        assertThat(filter.risk()).isEqualTo(RiskLevel.HIGH);
        assertThat(filter.tag()).isEqualTo("vip");
        assertThat(filter.fees()).singleElement().satisfies(fee -> {
            assertThat(fee.operator()).isEqualTo(Operator.GTE);
            assertThat(fee.value()).isEqualByComparingTo(new BigDecimal("10000.5"));
        });
    }

    @Test
    void supportsEnglishCommandsQuotedPhraseAndArchive() {
        RequestFilter filter = parser.parse("\"договор подряда\" status:closed lawyer:none archived:all fee<5000");
        assertThat(filter.terms()).containsExactly("договор подряда");
        assertThat(filter.status()).isEqualTo(RequestStatus.CLOSED);
        assertThat(filter.unassigned()).isTrue();
        assertThat(filter.archive()).isEqualTo(ArchiveScope.ALL);
        assertThat(filter.fees()).singleElement().extracting(RequestFilter.FeeConstraint::operator).isEqualTo(Operator.LT);
    }

    @Test
    void unknownCommandValueIsRejected() {
        assertThatThrownBy(() -> parser.parse("статус:потеряно"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Неизвестный статус");
    }

    @Test
    void sqlLikeInputIsJustText() {
        RequestFilter filter = parser.parse("' OR 1=1 --");
        assertThat(filter.terms()).containsExactly("'", "OR", "1=1", "--");
        assertThat(filter.status()).isNull();
    }
}
