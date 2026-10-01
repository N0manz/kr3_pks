package ru.mirea.legalservice.model;

import java.time.LocalDate;

public class Client extends Person {

    private String email;
    private LocalDate registeredAt;

    public Client() {
    }

    public Client(long id, String fullName, String phone, String email, LocalDate registeredAt) {
        super(id, fullName, phone);
        this.email = email;
        this.registeredAt = registeredAt;
    }

    @Override
    public String getRole() {
        return "Клиент";
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public LocalDate getRegisteredAt() {
        return registeredAt;
    }

    public void setRegisteredAt(LocalDate registeredAt) {
        this.registeredAt = registeredAt;
    }
}
