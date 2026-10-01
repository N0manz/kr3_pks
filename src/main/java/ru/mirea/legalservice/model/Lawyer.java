package ru.mirea.legalservice.model;

// Юрист-исполнитель. Специализация ограничивает круг обращений, которые ему можно назначить.
public class Lawyer extends Person {

    private ServiceCategory specialization;
    private String licenseNumber;

    public Lawyer() {
    }

    public Lawyer(long id, String fullName, String phone,
                  ServiceCategory specialization, String licenseNumber) {
        super(id, fullName, phone);
        this.specialization = specialization;
        this.licenseNumber = licenseNumber;
    }

    @Override
    public String getRole() {
        return "Юрист";
    }

    public ServiceCategory getSpecialization() {
        return specialization;
    }

    public void setSpecialization(ServiceCategory specialization) {
        this.specialization = specialization;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    @Override
    public String toString() {
        return super.toString() + " (" + specialization.getTitle() + ")";
    }
}
