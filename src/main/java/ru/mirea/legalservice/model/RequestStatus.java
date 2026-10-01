package ru.mirea.legalservice.model;

import java.util.Set;

/**
 * Жизненный цикл обращения клиента.
 * Разрешённые переходы описаны здесь же — бизнес-правило проверяется сервисом
 * через canTransitionTo(), а не условиями в коде меню.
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

    public String getTitle() {
        return title;
    }

    /** Терминальный статус: изменять обращение после него нельзя. */
    public boolean isFinal() {
        return this == CLOSED || this == REJECTED;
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

    @Override
    public String toString() {
        return title;
    }
}
