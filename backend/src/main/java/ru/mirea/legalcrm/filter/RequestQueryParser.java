package ru.mirea.legalcrm.filter;

import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.filter.RequestFilter.ArchiveScope;
import ru.mirea.legalcrm.filter.RequestFilter.FeeConstraint;
import ru.mirea.legalcrm.filter.RequestFilter.Operator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Разбирает строку поиска в {@link RequestFilter}.
 *
 * <p>Поддерживаются команды на русском и английском:
 * {@code статус:в_работе юрист:Белова услуга:суд приоритет:срочный оплачено:нет риск:высокий
 * тег:vip архив:все стоимость>=10000 "точная фраза"}. Остальные слова — свободный поиск.</p>
 *
 * <p>Строка не попадает в SQL: парсер знает только фиксированный набор команд, а значения
 * передаются в Criteria API как параметры.</p>
 */
@Component
public class RequestQueryParser {
    public static final int MAX_LENGTH = 500;

    private static final Pattern TOKEN = Pattern.compile("\"([^\"]*)\"|(\\S+)");
    private static final Pattern FEE = Pattern.compile(
            "^(?:стоимость|сумма|цена|fee|price)(<=|>=|=|<|>)(\\d{1,10}(?:[.,]\\d{1,2})?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Разбирает строку; по умолчанию показываются только активные (неархивные) обращения. */
    public RequestFilter parse(String source) {
        if (source == null || source.isBlank()) {
            return RequestFilter.empty();
        }
        if (source.length() > MAX_LENGTH) {
            throw new BadRequestException("Строка поиска длиннее " + MAX_LENGTH + " символов");
        }

        List<String> terms = new ArrayList<>();
        List<FeeConstraint> fees = new ArrayList<>();
        String lawyerName = null;
        boolean unassigned = false;
        RequestStatus status = null;
        ServiceCategory category = null;
        Priority priority = null;
        Boolean paid = null;
        RiskLevel risk = null;
        String tag = null;
        ArchiveScope archive = ArchiveScope.ACTIVE;

        Matcher matcher = TOKEN.matcher(source.trim());
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                addTerm(terms, matcher.group(1));
                continue;
            }
            String token = matcher.group(2);
            String lower = token.toLowerCase(Locale.ROOT);

            Matcher feeMatcher = FEE.matcher(lower);
            if (feeMatcher.matches()) {
                fees.add(new FeeConstraint(operator(feeMatcher.group(1)),
                        new BigDecimal(feeMatcher.group(2).replace(',', '.'))));
                continue;
            }

            int colon = token.indexOf(':');
            if (colon <= 0 || colon == token.length() - 1) {
                addTerm(terms, token);
                continue;
            }
            String key = lower.substring(0, colon);
            String value = token.substring(colon + 1).trim();
            String normalized = value.toLowerCase(Locale.ROOT).replace('-', '_');
            switch (key) {
                case "статус", "status" -> status = status(normalized);
                case "юрист", "lawyer" -> {
                    if (normalized.equals("нет") || normalized.equals("none")) {
                        unassigned = true;
                    } else {
                        lawyerName = value;
                    }
                }
                case "услуга", "category" -> category = category(normalized);
                case "приоритет", "priority" -> priority = priority(normalized);
                case "оплачено", "оплата", "paid" -> paid = yesNo(normalized, "оплачено");
                case "риск", "risk" -> risk = risk(normalized);
                case "тег", "tag" -> tag = value.toLowerCase(Locale.ROOT);
                case "архив", "archived" -> archive = archive(normalized);
                default -> addTerm(terms, token);
            }
        }
        return new RequestFilter(List.copyOf(terms), null, unassigned, lawyerName, null, status, category,
                priority, paid, risk, tag, archive, List.copyOf(fees));
    }

    private static void addTerm(List<String> terms, String raw) {
        String term = raw.trim();
        if (!term.isEmpty()) {
            if (terms.size() >= 10) {
                throw new BadRequestException("Слишком много слов в строке поиска (не более 10)");
            }
            terms.add(term);
        }
    }

    public static Operator operator(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "<", "lt" -> Operator.LT;
            case "<=", "lte" -> Operator.LTE;
            case "=", "eq" -> Operator.EQ;
            case ">=", "gte" -> Operator.GTE;
            case ">", "gt" -> Operator.GT;
            default -> throw new BadRequestException("Неизвестная операция сравнения: " + value);
        };
    }

    public static RequestStatus status(String value) {
        return switch (value) {
            case "новое", "новые", "new" -> RequestStatus.NEW;
            case "назначено", "назначено_юристу", "assigned" -> RequestStatus.ASSIGNED;
            case "в_работе", "работа", "in_progress" -> RequestStatus.IN_PROGRESS;
            case "приостановлено", "пауза", "on_hold" -> RequestStatus.ON_HOLD;
            case "закрыто", "closed" -> RequestStatus.CLOSED;
            case "отклонено", "rejected" -> RequestStatus.REJECTED;
            default -> throw new BadRequestException("Неизвестный статус: " + value);
        };
    }

    public static ServiceCategory category(String value) {
        return switch (value) {
            case "консультация", "consultation" -> ServiceCategory.CONSULTATION;
            case "договор", "анализ_договора", "contract_review" -> ServiceCategory.CONTRACT_REVIEW;
            case "недвижимость", "real_estate" -> ServiceCategory.REAL_ESTATE;
            case "семья", "семейное", "семейное_право", "family_law" -> ServiceCategory.FAMILY_LAW;
            case "корпоратив", "корпоративное", "корпоративное_право", "corporate" -> ServiceCategory.CORPORATE;
            case "суд", "судебное", "litigation" -> ServiceCategory.LITIGATION;
            default -> throw new BadRequestException("Неизвестный вид услуги: " + value);
        };
    }

    public static Priority priority(String value) {
        return switch (value) {
            case "низкий", "low" -> Priority.LOW;
            case "обычный", "normal" -> Priority.NORMAL;
            case "высокий", "high" -> Priority.HIGH;
            case "срочный", "urgent" -> Priority.URGENT;
            default -> throw new BadRequestException("Неизвестный приоритет: " + value);
        };
    }

    public static RiskLevel risk(String value) {
        return switch (value) {
            case "нет", "не_применяется", "not_applicable", "n/a" -> RiskLevel.NOT_APPLICABLE;
            case "низкий", "low" -> RiskLevel.LOW;
            case "средний", "medium" -> RiskLevel.MEDIUM;
            case "высокий", "high" -> RiskLevel.HIGH;
            case "просрочено", "просрочка", "overdue" -> RiskLevel.OVERDUE;
            default -> throw new BadRequestException("Неизвестный уровень риска: " + value);
        };
    }

    public static Boolean yesNo(String value, String field) {
        return switch (value) {
            case "да", "yes", "true", "1" -> Boolean.TRUE;
            case "нет", "no", "false", "0" -> Boolean.FALSE;
            default -> throw new BadRequestException("Параметр «" + field + "» принимает да/нет");
        };
    }

    public static ArchiveScope archive(String value) {
        return switch (value) {
            case "все", "all" -> ArchiveScope.ALL;
            case "да", "yes", "true", "archived" -> ArchiveScope.ARCHIVED;
            case "нет", "no", "false", "active" -> ArchiveScope.ACTIVE;
            default -> throw new BadRequestException("Параметр «архив» принимает да/нет/все");
        };
    }
}
