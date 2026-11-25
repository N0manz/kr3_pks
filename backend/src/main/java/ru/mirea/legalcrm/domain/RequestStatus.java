package ru.mirea.legalcrm.domain;

import java.util.Set;

/**
 * Жизненный цикл обращения (перенесён из КР №1 без изменений).
 *
 * <p>Разрешённые переходы описаны в самом enum, поэтому правило одинаково
 * проверяется в REST API, массовых операциях и CSV-импорте.</p>
 */
public enum RequestStatus {
    NEW("Новое"),
    ASSIGNED("Назначено юристу"),
    IN_PROGRESS("В работе"),
    ON_HOLD("Приостановлено"),
    CLOSED("Закрыто"),
    REJECTED("Отклонено");

    private final String title;

    RequestStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }

    /** Конечный статус: содержательные поля обращения больше не меняются. */
    public boolean isFinal() {
        return this == CLOSED || this == REJECTED;
    }

    /** Статусы, которые занимают юриста и учитываются в лимите нагрузки. */
    public boolean occupiesLawyer() {
        return this == ASSIGNED || this == IN_PROGRESS;
    }

    /** Статус невозможен без назначенного исполнителя. */
    public boolean requiresLawyer() {
        return this == ASSIGNED || this == IN_PROGRESS;
    }

    public Set<RequestStatus> allowedTransitions() {
        return switch (this) {
            case NEW -> Set.of(ASSIGNED, REJECTED);
            case ASSIGNED -> Set.of(IN_PROGRESS, ON_HOLD, REJECTED);
            case IN_PROGRESS -> Set.of(ON_HOLD, CLOSED);
            case ON_HOLD -> Set.of(IN_PROGRESS, REJECTED);
            case CLOSED, REJECTED -> Set.of();
        };
    }

    public boolean canTransitionTo(RequestStatus target) {
        return target != null && allowedTransitions().contains(target);
    }
}
