package ru.mirea.legalcrm.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.dto.LawyerDtos.LawyerRequest;
import ru.mirea.legalcrm.dto.LawyerDtos.LawyerResponse;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.error.BusinessRuleException;
import ru.mirea.legalcrm.error.ConflictException;
import ru.mirea.legalcrm.error.NotFoundException;
import ru.mirea.legalcrm.repository.LawyerRepository;
import ru.mirea.legalcrm.repository.LegalRequestRepository;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Справочник юристов. Изменяет только администратор; вместо удаления — отключение.
 * Правила КР №1: юрист с незавершёнными делами не меняет специализацию и не отключается.
 */
@Service
public class LawyerService {
    private static final Set<RequestStatus> OPEN = EnumSet.of(
            RequestStatus.NEW, RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS, RequestStatus.ON_HOLD);

    private final LawyerRepository lawyers;
    private final LegalRequestRepository requests;
    private final AuditService audit;

    public LawyerService(LawyerRepository lawyers, LegalRequestRepository requests, AuditService audit) {
        this.lawyers = lawyers;
        this.requests = requests;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<LawyerResponse> list(boolean activeOnly, ServiceCategory specialization) {
        Map<UUID, Long> load = new HashMap<>();
        for (Object[] row : requests.countLoadByLawyer(LegalRequestService.OCCUPYING)) {
            load.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return lawyers.findAllByOrderByFullNameAsc().stream()
                .filter(lawyer -> !activeOnly || lawyer.isActive())
                .filter(lawyer -> specialization == null || lawyer.getSpecialization() == specialization)
                .map(lawyer -> toResponse(lawyer, load.getOrDefault(lawyer.getId(), 0L)))
                .toList();
    }

    @Transactional
    public LawyerResponse create(LawyerRequest request) {
        String license = normalizeLicense(request.licenseNumber());
        if (lawyers.existsByLicenseNumberIgnoreCase(license)) {
            throw new ConflictException("Юрист с удостоверением " + license + " уже есть в справочнике");
        }
        Lawyer lawyer = new Lawyer(UUID.randomUUID(), clean(request.fullName()), clean(request.phone()),
                request.specialization(), license);
        lawyers.save(lawyer);
        audit.record("LAWYER_CREATED", "LAWYER", lawyer.getId(), "Добавлен юрист " + lawyer.getFullName(),
                Map.of("specialization", lawyer.getSpecialization().name()));
        return toResponse(lawyer, 0);
    }

    @Transactional
    public LawyerResponse update(UUID id, LawyerRequest request) {
        Lawyer lawyer = require(id);
        verifyVersion(request.version(), lawyer.getVersion());
        String license = normalizeLicense(request.licenseNumber());
        if (lawyers.existsByLicenseNumberIgnoreCaseAndIdNot(license, id)) {
            throw new ConflictException("Юрист с удостоверением " + license + " уже есть в справочнике");
        }
        if (request.specialization() != lawyer.getSpecialization()) {
            long open = requests.countByLawyerIdAndArchivedFalseAndStatusIn(id, OPEN);
            if (open > 0) {
                throw new BusinessRuleException("Нельзя сменить специализацию: у юриста " + open + " незавершённых дел");
            }
        }
        lawyer.setFullName(clean(request.fullName()));
        lawyer.setPhone(clean(request.phone()));
        lawyer.setSpecialization(request.specialization());
        lawyer.setLicenseNumber(license);
        lawyers.flush();
        audit.record("LAWYER_UPDATED", "LAWYER", id, "Изменены данные юриста " + lawyer.getFullName(), Map.of());
        return toResponse(lawyer, load(id));
    }

    @Transactional
    public LawyerResponse setActive(UUID id, boolean active, long version) {
        Lawyer lawyer = require(id);
        verifyVersion(version, lawyer.getVersion());
        if (!active) {
            long open = requests.countByLawyerIdAndArchivedFalseAndStatusIn(id, OPEN);
            if (open > 0) {
                throw new BusinessRuleException("Нельзя отключить юриста: у него " + open
                        + " незавершённых дел. Завершите их или передайте другому юристу");
            }
        }
        lawyer.setActive(active);
        lawyers.flush();
        audit.record(active ? "LAWYER_ENABLED" : "LAWYER_DISABLED", "LAWYER", id,
                (active ? "Включён" : "Отключён") + " юрист " + lawyer.getFullName(), Map.of());
        return toResponse(lawyer, load(id));
    }

    private long load(UUID id) {
        return requests.countByLawyerIdAndArchivedFalseAndStatusIn(id, LegalRequestService.OCCUPYING);
    }

    private Lawyer require(UUID id) {
        return lawyers.findById(id).orElseThrow(() -> new NotFoundException("Юрист не найден"));
    }

    private static void verifyVersion(Long requested, long actual) {
        if (requested == null) {
            throw new BadRequestException("Для изменения требуется поле version");
        }
        if (requested != actual) {
            throw new ConflictException("Запись справочника уже изменена. Обновите список");
        }
    }

    private static String clean(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String normalizeLicense(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static LawyerResponse toResponse(Lawyer l, long activeCases) {
        return new LawyerResponse(l.getId(), l.getFullName(), l.getPhone(), l.getSpecialization(),
                l.getLicenseNumber(), l.isActive(), activeCases, l.getCreatedAt(), l.getUpdatedAt(), l.getVersion());
    }
}
