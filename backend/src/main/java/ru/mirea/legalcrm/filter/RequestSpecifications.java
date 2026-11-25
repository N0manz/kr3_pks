package ru.mirea.legalcrm.filter;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.legalcrm.domain.Client;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.LegalRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Превращает {@link RequestFilter} в JPA Specification (Criteria API).
 * Все значения уходят в SQL как bind-параметры, поэтому SQL-инъекция невозможна.
 */
public final class RequestSpecifications {
    private RequestSpecifications() {
    }

    public static Specification<LegalRequest> from(RequestFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            switch (filter.archive()) {
                case ACTIVE -> predicates.add(cb.isFalse(root.get("archived")));
                case ARCHIVED -> predicates.add(cb.isTrue(root.get("archived")));
                case ALL -> { }
            }
            if (filter.status() != null) predicates.add(cb.equal(root.get("status"), filter.status()));
            if (filter.category() != null) predicates.add(cb.equal(root.get("category"), filter.category()));
            if (filter.priority() != null) predicates.add(cb.equal(root.get("priority"), filter.priority()));
            if (filter.paid() != null) predicates.add(cb.equal(root.get("paid"), filter.paid()));
            if (filter.risk() != null) predicates.add(cb.equal(root.get("riskLevel"), filter.risk()));
            if (filter.lawyerId() != null) predicates.add(cb.equal(root.get("lawyer").get("id"), filter.lawyerId()));
            if (filter.unassigned()) predicates.add(cb.isNull(root.get("lawyer")));
            if (filter.clientId() != null) predicates.add(cb.equal(root.get("client").get("id"), filter.clientId()));

            if (filter.tag() != null && !filter.tag().isBlank()) {
                // MEMBER OF → подзапрос по legal_request_tag: строки не дублируются, DISTINCT не нужен
                Expression<Set<String>> tags = root.get("tags");
                predicates.add(cb.isMember(filter.tag().trim().toLowerCase(Locale.ROOT), tags));
            }

            boolean needsJoins = !filter.terms().isEmpty() || filter.lawyerName() != null;
            if (needsJoins) {
                Join<LegalRequest, Client> client = root.join("client", JoinType.INNER);
                Join<LegalRequest, Lawyer> lawyer = root.join("lawyer", JoinType.LEFT);
                if (filter.lawyerName() != null) {
                    predicates.add(like(cb, lawyer.get("fullName"), filter.lawyerName()));
                }
                for (String term : filter.terms()) {
                    predicates.add(cb.or(
                            like(cb, root.get("number"), term),
                            like(cb, root.get("subject"), term),
                            like(cb, root.get("description"), term),
                            like(cb, client.get("fullName"), term),
                            like(cb, client.get("email"), term),
                            like(cb, lawyer.get("fullName"), term)));
                }
            }

            for (RequestFilter.FeeConstraint fee : filter.fees()) {
                predicates.add(fee(cb, root, fee));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate fee(CriteriaBuilder cb, Root<LegalRequest> root, RequestFilter.FeeConstraint constraint) {
        Expression<BigDecimal> fee = root.get("fee");
        BigDecimal value = constraint.value();
        return switch (constraint.operator()) {
            case LT -> cb.lessThan(fee, value);
            case LTE -> cb.lessThanOrEqualTo(fee, value);
            case EQ -> cb.equal(fee, value);
            case GTE -> cb.greaterThanOrEqualTo(fee, value);
            case GT -> cb.greaterThan(fee, value);
        };
    }

    /** lower(поле) LIKE %значение% с экранированием спецсимволов LIKE (% _ \). */
    private static Predicate like(CriteriaBuilder cb, Expression<String> field, String value) {
        String escaped = value.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return cb.like(cb.lower(field), "%" + escaped + "%", '\\');
    }
}
