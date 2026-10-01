package ru.mirea.legalservice.model;

/**
 * Вид юридической услуги. Используется и в обращении, и в специализации юриста
 * (бизнес-правило: назначать можно только профильного исполнителя).
 */
public enum ServiceCategory {

    CONSULTATION("Устная консультация", 1),
    CONTRACT_REVIEW("Анализ договора", 3),
    REAL_ESTATE("Сделки с недвижимостью", 10),
    FAMILY_LAW("Семейное право", 14),
    CORPORATE("Корпоративное право", 14),
    LITIGATION("Судебное представительство", 30);

    private final String title;
    /** Нормативный срок в днях — для дедлайна по умолчанию и статистики просрочек. */
    private final int standardTermDays;

    ServiceCategory(String title, int standardTermDays) {
        this.title = title;
        this.standardTermDays = standardTermDays;
    }

    public String getTitle() {
        return title;
    }

    public int getStandardTermDays() {
        return standardTermDays;
    }

    @Override
    public String toString() {
        return title;
    }
}
