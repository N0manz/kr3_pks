package ru.mirea.legalservice.service;

public enum SortField {

    CREATED_AT("По дате регистрации"),
    PRIORITY("По приоритету"),
    DEADLINE("По сроку исполнения"),
    FEE("По стоимости услуги");

    private final String title;

    SortField(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    @Override
    public String toString() {
        return title;
    }
}
