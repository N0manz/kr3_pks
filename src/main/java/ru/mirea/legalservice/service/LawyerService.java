package ru.mirea.legalservice.service;

import ru.mirea.legalservice.exception.EntityNotFoundException;
import ru.mirea.legalservice.exception.BusinessException;
import ru.mirea.legalservice.exception.ValidationException;
import ru.mirea.legalservice.model.LegalRequest;
import ru.mirea.legalservice.model.Lawyer;
import ru.mirea.legalservice.model.ServiceCategory;
import ru.mirea.legalservice.repository.LawyerRepository;
import ru.mirea.legalservice.repository.LegalRequestRepository;
import ru.mirea.legalservice.util.Validator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Бизнес-логика работы с юристами. */
public class LawyerService {

    private final LawyerRepository lawyerRepository;
    private final LegalRequestRepository requestRepository;

    public LawyerService(LawyerRepository lawyerRepository, LegalRequestRepository requestRepository) {
        this.lawyerRepository = lawyerRepository;
        this.requestRepository = requestRepository;
    }

    public Lawyer create(String fullName, String phone, ServiceCategory specialization, String license) {
        String checkedName = Validator.requireText(fullName, "ФИО юриста", 3, 120);
        String checkedPhone = Validator.requirePhone(phone);
        Validator.requireNotNull(specialization, "Специализация");
        String checkedLicense = Validator.requireText(license, "Номер удостоверения", 4, 30);

        requireUniqueLicense(checkedLicense, 0);
        Lawyer lawyer = new Lawyer(0, checkedName, checkedPhone, specialization, checkedLicense);
        return lawyerRepository.save(lawyer);
    }

    /** Обновляет контакты, сохраняя специализацию исполнителя активных дел. */
    public Lawyer update(long id, String fullName, String phone, ServiceCategory specialization, String license) {
        Lawyer lawyer = findById(id);
        String name = Validator.requireText(fullName, "ФИО юриста", 3, 120);
        String checkedPhone = Validator.requirePhone(phone);
        String checkedLicense = Validator.requireText(license, "Номер удостоверения", 4, 30);
        Validator.requireNotNull(specialization, "Специализация");
        requireUniqueLicense(checkedLicense, id);
        if (specialization != lawyer.getSpecialization() && hasOpenRequests(id)) {
            throw new BusinessException("Нельзя менять специализацию юриста с незакрытыми обращениями");
        }
        lawyer.setFullName(name);
        lawyer.setPhone(checkedPhone);
        lawyer.setSpecialization(specialization);
        lawyer.setLicenseNumber(checkedLicense);
        lawyerRepository.update(lawyer);
        return lawyer;
    }

    public void delete(long id) {
        findById(id);
        if (hasOpenRequests(id)) {
            throw new BusinessException("У юриста есть незакрытые обращения. Сначала завершите их");
        }
        lawyerRepository.deleteById(id);
    }

    private boolean hasOpenRequests(long id) {
        for (LegalRequest request : requestRepository.findByLawyer(id)) {
            if (!request.getStatus().isFinal()) return true;
        }
        return false;
    }

    private void requireUniqueLicense(String license, long exceptId) {
        for (Lawyer lawyer : lawyerRepository.findAll()) {
            if (lawyer.getId() != exceptId && license.equalsIgnoreCase(lawyer.getLicenseNumber())) {
                throw new ValidationException("Номер удостоверения уже зарегистрирован");
            }
        }
    }

    public List<Lawyer> findAll() {
        return lawyerRepository.findAll();
    }

    public Lawyer findById(long id) {
        Optional<Lawyer> found = lawyerRepository.findById(id);
        if (found.isEmpty()) {
            throw new EntityNotFoundException("Юрист", id);
        }
        return found.get();
    }

    public List<Lawyer> findBySpecialization(ServiceCategory specialization) {
        Validator.requireNotNull(specialization, "Специализация");
        return lawyerRepository.findBySpecialization(specialization);
    }

    /** Текущая нагрузка: сколько дел в статусах ASSIGNED и IN_PROGRESS у каждого юриста. */
    public Map<Lawyer, Integer> workload() {
        Map<Lawyer, Integer> result = new LinkedHashMap<>();
        List<Lawyer> lawyers = lawyerRepository.findAll();
        for (Lawyer lawyer : lawyers) {
            int active = requestRepository.countActiveByLawyer(lawyer.getId());
            result.put(lawyer, active);
        }
        return result;
    }
}
