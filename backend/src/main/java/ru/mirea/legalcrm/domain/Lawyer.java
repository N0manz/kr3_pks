package ru.mirea.legalcrm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Справочная сущность: юрист-исполнитель (таблица lawyers из КР №1).
 * Изменять справочник может только администратор; вместо удаления — отключение.
 */
@Entity
@Table(name = "lawyers")
public class Lawyer extends AuditedVersionedEntity {

    @Id
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, length = 30)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ServiceCategory specialization;

    @Column(name = "license_number", nullable = false, unique = true, length = 30)
    private String licenseNumber;

    @Column(nullable = false)
    private boolean active = true;

    protected Lawyer() {
    }

    public Lawyer(UUID id, String fullName, String phone, ServiceCategory specialization, String licenseNumber) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
        this.specialization = specialization;
        this.licenseNumber = licenseNumber;
    }

    public UUID getId() { return id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public ServiceCategory getSpecialization() { return specialization; }
    public void setSpecialization(ServiceCategory specialization) { this.specialization = specialization; }
    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
