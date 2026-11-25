package ru.mirea.legalcrm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Клиент юридической фирмы (таблица clients из КР №1).
 * Физически не удаляется: история обращений должна сохраняться, поэтому есть признак active.
 */
@Entity
@Table(name = "clients")
public class Client extends AuditedVersionedEntity {

    @Id
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(name = "registered_at", nullable = false)
    private LocalDate registeredAt;

    @Column(nullable = false)
    private boolean active = true;

    protected Client() {
    }

    public Client(UUID id, String fullName, String phone, String email, LocalDate registeredAt) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.registeredAt = registeredAt;
    }

    public UUID getId() { return id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public LocalDate getRegisteredAt() { return registeredAt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
