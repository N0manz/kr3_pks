package ru.mirea.legalservice.service;

import ru.mirea.legalservice.exception.EntityNotFoundException;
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
        String checkedName = Validator.requireText(fullName, "ФИО юриста", 3);
        String checkedPhone = Validator.requirePhone(phone);
        Validator.requireNotNull(specialization, "Специализация");
        String checkedLicense = Validator.requireText(license, "Номер удостоверения", 4);

        Lawyer lawyer = new Lawyer(0, checkedName, checkedPhone, specialization, checkedLicense);
        return lawyerRepository.save(lawyer);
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
