package ru.mirea.legalcrm.filter;

import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.filter.RequestFilter.ArchiveScope;
import ru.mirea.legalcrm.filter.RequestFilter.FeeConstraint;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Объединяет «умную» строку поиска q и явные параметры запроса (их выбирают выпадающие списки UI).
 * Явный параметр имеет приоритет над командой из строки.
 */
@Component
public class RequestFilterFactory {
    private final RequestQueryParser parser;

    public RequestFilterFactory(RequestQueryParser parser) {
        this.parser = parser;
    }

    public RequestFilter build(String q, UUID lawyerId, UUID clientId, RequestStatus status,
                               ServiceCategory category, Priority priority, Boolean paid, RiskLevel risk,
                               String tag, String archived, String feeOp, BigDecimal fee) {
        RequestFilter parsed = parser.parse(q);
        List<FeeConstraint> fees = new ArrayList<>(parsed.fees());
        if (fee != null || (feeOp != null && !feeOp.isBlank())) {
            if (fee == null || feeOp == null || feeOp.isBlank()) {
                throw new BadRequestException("Для фильтра по стоимости укажите и feeOp, и fee");
            }
            if (fee.signum() < 0) {
                throw new BadRequestException("Стоимость в фильтре не может быть отрицательной");
            }
            fees.add(new FeeConstraint(RequestQueryParser.operator(feeOp), fee));
        }
        ArchiveScope archive = archived == null || archived.isBlank()
                ? parsed.archive() : RequestQueryParser.archive(archived.trim().toLowerCase(Locale.ROOT));
        String effectiveTag = tag == null || tag.isBlank() ? parsed.tag() : tag.trim().toLowerCase(Locale.ROOT);
        return new RequestFilter(
                parsed.terms(),
                lawyerId,
                parsed.unassigned(),
                parsed.lawyerName(),
                clientId,
                status != null ? status : parsed.status(),
                category != null ? category : parsed.category(),
                priority != null ? priority : parsed.priority(),
                paid != null ? paid : parsed.paid(),
                risk != null ? risk : parsed.risk(),
                effectiveTag,
                archive,
                List.copyOf(fees));
    }
}
