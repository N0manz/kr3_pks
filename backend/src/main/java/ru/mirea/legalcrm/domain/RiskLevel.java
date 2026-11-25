package ru.mirea.legalcrm.domain;

/**
 * Вычисляемый показатель: риск срыва срока исполнения обращения.
 * Значение рассчитывает {@code RiskCalculator}; клиент его не передаёт.
 */
public enum RiskLevel {
    NOT_APPLICABLE("Не применяется"),
    LOW("Низкий"),
    MEDIUM("Средний"),
    HIGH("Высокий"),
    OVERDUE("Просрочено");

    private final String title;

    RiskLevel(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
