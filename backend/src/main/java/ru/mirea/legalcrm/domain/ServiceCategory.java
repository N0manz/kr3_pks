package ru.mirea.legalcrm.domain;

/**
 * Вид юридической услуги и специализация юриста (КР №1).
 * Назначить можно только юриста, чья специализация совпадает с видом услуги.
 */
public enum ServiceCategory {
    CONSULTATION("Устная консультация", 1),
    CONTRACT_REVIEW("Анализ договора", 3),
    REAL_ESTATE("Сделки с недвижимостью", 10),
    FAMILY_LAW("Семейное право", 14),
    CORPORATE("Корпоративное право", 14),
    LITIGATION("Судебное представительство", 30);

    private final String title;
    /** Нормативный срок оказания услуги в днях: предлагается как срок по умолчанию. */
    private final int standardTermDays;

    ServiceCategory(String title, int standardTermDays) {
        this.title = title;
        this.standardTermDays = standardTermDays;
    }

    public String title() {
        return title;
    }

    public int standardTermDays() {
        return standardTermDays;
    }
}
