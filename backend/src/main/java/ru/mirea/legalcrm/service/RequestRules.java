package ru.mirea.legalcrm.service;

import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.error.BusinessRuleException;

import java.util.Comparator;
import java.util.stream.Collectors;

/**
 * Бизнес-правила обращений из КР №1 в виде чистых функций.
 * Одинаково применяются в REST API, массовых операциях и CSV-импорте.
 */
public final class RequestRules {
    /** Не больше пяти дел в статусах «Назначено» и «В работе» на одного юриста. */
    public static final int MAX_ACTIVE_PER_LAWYER = 5;

    private RequestRules() {
    }

    /** Проверяет, что переход статуса разрешён жизненным циклом. */
    public static void requireTransition(RequestStatus current, RequestStatus target) {
        if (current == target) {
            return;
        }
        if (!current.canTransitionTo(target)) {
            String allowed = current.allowedTransitions().isEmpty()
                    ? "нет (статус конечный)"
                    : current.allowedTransitions().stream()
                            .sorted(Comparator.naturalOrder())
                            .map(status -> "«" + status.title() + "»")
                            .collect(Collectors.joining(", "));
            throw new BusinessRuleException("Переход «" + current.title() + "» → «" + target.title()
                    + "» запрещён. Допустимо: " + allowed);
        }
    }

    /** Юрист должен быть активен и специализироваться на виде услуги обращения. */
    public static void requireLawyerFits(Lawyer lawyer, ServiceCategory category) {
        if (!lawyer.isActive()) {
            throw new BusinessRuleException("Юрист " + lawyer.getFullName() + " отключён в справочнике");
        }
        requireSpecialization(lawyer, category);
    }

    /** Специализация юриста совпадает с видом услуги. */
    public static void requireSpecialization(Lawyer lawyer, ServiceCategory category) {
        if (lawyer.getSpecialization() != category) {
            throw new BusinessRuleException("Юрист специализируется на «" + lawyer.getSpecialization().title()
                    + "», а обращение относится к «" + category.title() + "»");
        }
    }

    /** Новое дело не должно превышать лимит нагрузки юриста. */
    public static void requireCapacity(Lawyer lawyer, long currentLoad) {
        if (currentLoad >= MAX_ACTIVE_PER_LAWYER) {
            throw new BusinessRuleException("У юриста " + lawyer.getFullName() + " уже " + currentLoad
                    + " дел в работе, лимит — " + MAX_ACTIVE_PER_LAWYER);
        }
    }

    /** Статусы «Назначено» и «В работе» невозможны без исполнителя. */
    public static void requireLawyerForStatus(RequestStatus status, Lawyer lawyer) {
        if (status.requiresLawyer() && lawyer == null) {
            throw new BusinessRuleException("Для статуса «" + status.title() + "» нужно назначить юриста");
        }
    }

    /** Сменить исполнителя можно, пока работа не началась (КР №1). */
    public static void requireLawyerChangeAllowed(RequestStatus current) {
        if (current != RequestStatus.NEW && current != RequestStatus.ASSIGNED) {
            throw new BusinessRuleException("Сменить юриста можно только у нового или назначенного обращения, "
                    + "текущий статус: «" + current.title() + "»");
        }
    }

    /** Для закрытия обязателен результат оказания услуги. */
    public static String requireResolution(String resolution) {
        String value = resolution == null ? "" : resolution.trim();
        if (value.length() < 10) {
            throw new BusinessRuleException("Для закрытия укажите результат оказания услуги (не менее 10 символов)");
        }
        return value;
    }

    /** В архив отправляются только обращения, работа по которым не идёт. */
    public static void requireArchivable(RequestStatus status) {
        if (status != RequestStatus.NEW && !status.isFinal()) {
            throw new BusinessRuleException("Обращение в статусе «" + status.title()
                    + "» нельзя отправить в архив: сначала закройте или отклоните его");
        }
    }
}
