package ru.mirea.legalservice.service;

import ru.mirea.legalservice.exception.BusinessException;
import ru.mirea.legalservice.exception.EntityNotFoundException;
import ru.mirea.legalservice.exception.ValidationException;
import ru.mirea.legalservice.model.Client;
import ru.mirea.legalservice.model.Lawyer;
import ru.mirea.legalservice.model.LegalRequest;
import ru.mirea.legalservice.model.Priority;
import ru.mirea.legalservice.model.RequestStatus;
import ru.mirea.legalservice.model.ServiceCategory;
import ru.mirea.legalservice.repository.ClientRepository;
import ru.mirea.legalservice.repository.LawyerRepository;
import ru.mirea.legalservice.repository.LegalRequestRepository;
import ru.mirea.legalservice.util.Validator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Бизнес-логика обращений. Здесь собраны все проверки предметной области:
 * консольное меню и репозиторий их не дублируют.
 */
public class LegalRequestService {

    /** Бизнес-правило: больше пяти дел в работе на одного юриста не назначается. */
    public static final int MAX_ACTIVE_PER_LAWYER = 5;

    private final LegalRequestRepository requestRepository;
    private final ClientRepository clientRepository;
    private final LawyerRepository lawyerRepository;

    public LegalRequestService(LegalRequestRepository requestRepository,
                               ClientRepository clientRepository,
                               LawyerRepository lawyerRepository) {
        this.requestRepository = requestRepository;
        this.clientRepository = clientRepository;
        this.lawyerRepository = lawyerRepository;
    }

    // ==================== CRUD ====================

    /**
     * Правило 1: клиент должен существовать.
     * Правило 2: тема, описание, вид услуги и приоритет обязательны, стоимость не отрицательна.
     * Правило 3: срок исполнения не может быть раньше даты регистрации.
     */
    public LegalRequest create(long clientId, String subject, String description,
                               ServiceCategory category, Priority priority,
                               LocalDate deadline, BigDecimal fee) {

        Optional<Client> client = clientRepository.findById(clientId);
        if (client.isEmpty()) {
            throw new EntityNotFoundException("Клиент", clientId);
        }

        String checkedSubject = Validator.requireText(subject, "Тема обращения", 5);
        String checkedDescription = Validator.requireText(description, "Описание ситуации", 10);
        Validator.requireNotNull(category, "Вид услуги");
        Validator.requireNotNull(priority, "Приоритет");
        BigDecimal checkedFee = Validator.requireNotNegative(fee, "Стоимость услуги");

        LocalDate today = LocalDate.now();
        if (deadline != null && deadline.isBefore(today)) {
            throw new ValidationException("Срок исполнения не может быть раньше даты регистрации");
        }

        LegalRequest request = new LegalRequest(clientId, checkedSubject, checkedDescription,
                category, priority, deadline, checkedFee);
        requestRepository.save(request);
        request.setClientName(client.get().getFullName());
        return request;
    }

    public List<LegalRequest> findAll() {
        return requestRepository.findAll();
    }

    public LegalRequest findById(long id) {
        Optional<LegalRequest> found = requestRepository.findById(id);
        if (found.isEmpty()) {
            throw new EntityNotFoundException("Обращение", id);
        }
        return found.get();
    }

    /**
     * Изменение темы, описания и приоритета. null означает "не менять".
     * Правило: закрытое или отклонённое обращение не редактируется.
     */
    public LegalRequest update(long id, String subject, String description, Priority priority) {
        LegalRequest request = findById(id);
        if (request.getStatus().isFinal()) {
            throw new BusinessException("Обращение в статусе \"" + request.getStatus().getTitle()
                    + "\" изменению не подлежит");
        }

        if (subject != null) {
            request.setSubject(Validator.requireText(subject, "Тема обращения", 5));
        }
        if (description != null) {
            request.setDescription(Validator.requireText(description, "Описание ситуации", 10));
        }
        if (priority != null) {
            request.setPriority(priority);
        }

        requestRepository.update(request);
        return request;
    }

    /** Правило: удалить можно только новое обращение, остальные закрываются или отклоняются. */
    public void delete(long id) {
        LegalRequest request = findById(id);
        if (request.getStatus() != RequestStatus.NEW) {
            throw new BusinessException("Удалить можно только обращение в статусе \""
                    + RequestStatus.NEW.getTitle() + "\". Текущий статус: "
                    + request.getStatus().getTitle());
        }
        requestRepository.deleteById(request.getId());
    }

    // ==================== Бизнес-операции ====================

    /**
     * Правило 4: специализация юриста должна совпадать с видом услуги.
     * Правило 5: у юриста не более MAX_ACTIVE_PER_LAWYER дел в работе.
     * Назначение переводит обращение в статус ASSIGNED, переход проверяется автоматом статусов.
     */
    public LegalRequest assignLawyer(long requestId, long lawyerId) {
        LegalRequest request = findById(requestId);

        Optional<Lawyer> found = lawyerRepository.findById(lawyerId);
        if (found.isEmpty()) {
            throw new EntityNotFoundException("Юрист", lawyerId);
        }
        Lawyer lawyer = found.get();

        if (lawyer.getSpecialization() != request.getCategory()) {
            throw new BusinessException("Юрист специализируется на \""
                    + lawyer.getSpecialization().getTitle() + "\", а обращение относится к \""
                    + request.getCategory().getTitle() + "\"");
        }

        int active = requestRepository.countActiveByLawyer(lawyerId);
        if (active >= MAX_ACTIVE_PER_LAWYER) {
            throw new BusinessException("У юриста уже " + active
                    + " дел в работе, лимит — " + MAX_ACTIVE_PER_LAWYER);
        }

        if (request.getStatus() != RequestStatus.ASSIGNED) {
            requireTransition(request.getStatus(), RequestStatus.ASSIGNED);
            request.setStatus(RequestStatus.ASSIGNED);
        }
        request.setLawyerId(lawyerId);
        request.setLawyerName(lawyer.getFullName());

        requestRepository.update(request);
        return request;
    }

    /**
     * Правило 6: переходы статусов ограничены автоматом RequestStatus.
     * Дополнительно: без назначенного юриста обращение нельзя взять в работу.
     */
    public LegalRequest changeStatus(long id, RequestStatus target) {
        LegalRequest request = findById(id);
        Validator.requireNotNull(target, "Новый статус");
        requireTransition(request.getStatus(), target);

        if (target == RequestStatus.IN_PROGRESS && request.getLawyerId() == null) {
            throw new BusinessException("Нельзя взять обращение в работу без назначенного юриста");
        }
        if (target == RequestStatus.CLOSED) {
            throw new BusinessException(
                    "Закрытие выполняется отдельным пунктом меню: требуется указать результат");
        }

        request.setStatus(target);
        requestRepository.update(request);
        return request;
    }

    /**
     * Правило 7: закрыть обращение можно только из статуса "В работе"
     * и только с непустым описанием результата. Дата закрытия проставляется системой.
     */
    public LegalRequest close(long id, String resolution) {
        LegalRequest request = findById(id);
        requireTransition(request.getStatus(), RequestStatus.CLOSED);

        String checkedResolution = Validator.requireText(resolution, "Результат оказания услуги", 10);

        request.setStatus(RequestStatus.CLOSED);
        request.setResolution(checkedResolution);
        request.setClosedAt(LocalDate.now());

        requestRepository.update(request);
        return request;
    }

    private void requireTransition(RequestStatus current, RequestStatus target) {
        if (current == target) {
            throw new BusinessException("Обращение уже в статусе \"" + current.getTitle() + "\"");
        }
        if (!current.canTransitionTo(target)) {
            throw new BusinessException("Переход \"" + current.getTitle() + "\" -> \""
                    + target.getTitle() + "\" запрещён. Допустимые статусы: "
                    + describeAllowed(current));
        }
    }

    private String describeAllowed(RequestStatus current) {
        List<RequestStatus> allowed = new ArrayList<>(current.allowedTransitions());
        if (allowed.isEmpty()) {
            return "нет (статус конечный)";
        }
        StringBuilder builder = new StringBuilder();
        for (RequestStatus status : allowed) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(status.getTitle());
        }
        return builder.toString();
    }

    // ==================== Поиск ====================

    public List<LegalRequest> searchByClient(String query) {
        String checked = Validator.requireText(query, "Строка поиска", 2);
        return requestRepository.searchByClient(checked);
    }

    public List<LegalRequest> searchByText(String query) {
        String checked = Validator.requireText(query, "Строка поиска", 2);
        return requestRepository.searchByText(checked);
    }

    public List<LegalRequest> searchByLawyerName(String query) {
        String checked = Validator.requireText(query, "Строка поиска", 2);
        return requestRepository.searchByLawyerName(checked);
    }

    // ==================== Фильтрация ====================

    public List<LegalRequest> filterByStatus(RequestStatus status) {
        Validator.requireNotNull(status, "Статус");
        return requestRepository.findByStatus(status);
    }

    public List<LegalRequest> filterByCategory(ServiceCategory category) {
        Validator.requireNotNull(category, "Вид услуги");
        return requestRepository.findByCategory(category);
    }

    public List<LegalRequest> filterByLawyer(long lawyerId) {
        Optional<Lawyer> found = lawyerRepository.findById(lawyerId);
        if (found.isEmpty()) {
            throw new EntityNotFoundException("Юрист", lawyerId);
        }
        return requestRepository.findByLawyer(lawyerId);
    }

    public List<LegalRequest> filterByPeriod(LocalDate from, LocalDate to) {
        Validator.requireNotNull(from, "Дата начала периода");
        Validator.requireNotNull(to, "Дата конца периода");
        if (to.isBefore(from)) {
            throw new ValidationException("Конечная дата периода раньше начальной");
        }
        return requestRepository.findByPeriod(from, to);
    }

    /** Просроченные обращения отбираются в памяти обычным циклом по списку. */
    public List<LegalRequest> findOverdue() {
        List<LegalRequest> all = requestRepository.findAll();
        List<LegalRequest> overdue = new ArrayList<>();
        for (LegalRequest request : all) {
            if (request.isOverdue()) {
                overdue.add(request);
            }
        }
        return overdue;
    }

    // ==================== Сортировка ====================

    public List<LegalRequest> sortedBy(SortField field) {
        List<LegalRequest> requests = new ArrayList<>(requestRepository.findAll());

        Comparator<LegalRequest> byCreated = Comparator.comparing(LegalRequest::getCreatedAt);
        Comparator<LegalRequest> byPriority = Comparator.comparing(LegalRequest::getPriority);
        Comparator<LegalRequest> byDeadline = Comparator.comparing(LegalRequest::getDeadline,
                Comparator.nullsLast(Comparator.naturalOrder()));
        Comparator<LegalRequest> byFee = Comparator.comparing(LegalRequest::getFee,
                Comparator.nullsLast(Comparator.naturalOrder()));

        switch (field) {
            case CREATED_AT -> requests.sort(byCreated);
            case PRIORITY -> requests.sort(byPriority.reversed());   // сначала срочные
            case DEADLINE -> requests.sort(byDeadline);              // ближайший срок сверху
            case FEE -> requests.sort(byFee.reversed());             // дорогие услуги сверху
        }
        return requests;
    }
}
