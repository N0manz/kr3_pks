package ru.mirea.legalcrm.domain;

/** Важность обращения, выбранная менеджером (КР №1). */
public enum Priority {
    LOW("Низкий"),
    NORMAL("Обычный"),
    HIGH("Высокий"),
    URGENT("Срочный");

    private final String title;

    Priority(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
