package ru.mirea.legalservice.model;

/**
 * Общий предок участников предметной области.
 * Даёт инкапсуляцию (private-поля + геттеры) и полиморфизм:
 * getRole() и toString() переопределяются наследниками.
 */
public abstract class Person {

    private long id;
    private String fullName;
    private String phone;

    protected Person() {
    }

    protected Person(long id, String fullName, String phone) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
    }

    /** Роль участника в системе — реализуется наследниками. */
    public abstract String getRole();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    @Override
    public String toString() {
        return getRole() + " #" + id + " " + fullName;
    }
}
