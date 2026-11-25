package ru.mirea.legalcrm.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.legalcrm.domain.Lawyer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LawyerRepository extends JpaRepository<Lawyer, UUID> {
    List<Lawyer> findAllByOrderByFullNameAsc();
    Optional<Lawyer> findByLicenseNumberIgnoreCase(String licenseNumber);
    boolean existsByLicenseNumberIgnoreCase(String licenseNumber);
    boolean existsByLicenseNumberIgnoreCaseAndIdNot(String licenseNumber, UUID id);
}
