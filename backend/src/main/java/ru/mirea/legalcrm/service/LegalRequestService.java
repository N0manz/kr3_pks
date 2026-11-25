package ru.mirea.legalcrm.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.config.AppProperties;
import ru.mirea.legalcrm.domain.Client;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.LegalRequest;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.dto.RequestDtos.BulkAction;
import ru.mirea.legalcrm.dto.RequestDtos.BulkFailure;
import ru.mirea.legalcrm.dto.RequestDtos.BulkRequest;
import ru.mirea.legalcrm.dto.RequestDtos.BulkResult;
import ru.mirea.legalcrm.dto.RequestDtos.RequestCreate;
import ru.mirea.legalcrm.dto.RequestDtos.RequestResponse;
import ru.mirea.legalcrm.dto.RequestDtos.RequestUpdate;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.error.BusinessRuleException;
import ru.mirea.legalcrm.error.ConflictException;
import ru.mirea.legalcrm.error.NotFoundException;
import ru.mirea.legalcrm.filter.RequestFilter;
import ru.mirea.legalcrm.filter.RequestSpecifications;
import ru.mirea.legalcrm.repository.ClientRepository;
import ru.mirea.legalcrm.repository.LawyerRepository;
import ru.mirea.legalcrm.repository.LegalRequestRepository;
import ru.mirea.legalcrm.security.CurrentUserService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Прикладной сервис обращений: CRUD, архив, жизненный цикл и массовые операции.
 *
 * <p>Каждое изменение проходит две фазы: {@code plan*} проверяет все правила и ничего
 * не меняет, {@code apply*} изменяет сущность. Благодаря этому CSV-импорт показывает
 * ошибки на этапе предварительной проверки тем же кодом, что и обычный PUT.</p>
 */
@Service
public class LegalRequestService {
    static final Set<RequestStatus> OCCUPYING = EnumSet.of(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS);
    private static final Pattern TAG = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} _\\-]{0,49}$");
    private static final int MAX_TAGS = 20;

    private final LegalRequestRepository requests;
    private final ClientRepository clients;
    private final LawyerRepository lawyers;
    private final CurrentUserService currentUser;
    private final RequestMapper mapper;
    private final RiskCalculator riskCalculator;
    private final RequestNumberGenerator numbers;
    private final AuditService audit;
    private final AppProperties properties;
    private final Clock clock;

    public LegalRequestService(LegalRequestRepository requests, ClientRepository clients, LawyerRepository lawyers,
                               CurrentUserService currentUser, RequestMapper mapper, RiskCalculator riskCalculator,
                               RequestNumberGenerator numbers, AuditService audit, AppProperties properties,
                               Clock clock) {
        this.requests = requests;
        this.clients = clients;
        this.lawyers = lawyers;
        this.currentUser = currentUser;
        this.mapper = mapper;
        this.riskCalculator = riskCalculator;
        this.numbers = numbers;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    // ===================== Чтение =====================

    @Transactional(readOnly = true)
    public Page<RequestResponse> search(RequestFilter filter, Pageable pageable) {
        return requests.findAll(RequestSpecifications.from(filter), pageable).map(mapper::toResponse);
    }

    /** Карточка доступна и для архивной записи. */
    @Transactional(readOnly = true)
    public RequestResponse get(UUID id) {
        return mapper.toResponse(require(id));
    }

    // ===================== Создание =====================

    @Transactional
    public RequestResponse create(RequestCreate cmd) {
        LegalRequest created = createInternal(cmd, currentUser.requireEntity());
        requests.flush(); // ограничения БД проверяются здесь, а не при коммите после ответа
        audit.record("REQUEST_CREATED", "LEGAL_REQUEST", created.getId(),
                "Создано обращение " + created.getNumber() + ": " + created.getSubject(),
                Map.of("status", created.getStatus().name()));
        return mapper.toResponse(created);
    }

    /** Проверяет создание без записи в базу (предварительная проверка CSV). */
    @Transactional(readOnly = true)
    public void validateCreate(RequestCreate cmd) {
        prepareCreate(cmd);
    }

    /** Создание внутри уже открытой транзакции (CSV-импорт), без записи аудита. */
    public LegalRequest createInternal(RequestCreate cmd, UserAccount actor) {
        CreatePlan plan = prepareCreate(cmd);
        String number = plan.number() != null ? plan.number() : numbers.next();
        LegalRequest request = new LegalRequest(UUID.randomUUID(), number, plan.client(), actor);
        request.setSubject(cleanLine(cmd.subject()));
        request.setDescription(cleanText(cmd.description()));
        request.setCategory(cmd.category());
        request.setPriority(cmd.priority());
        request.setDeadline(cmd.deadline());
        request.setFee(money(cmd.fee()));
        request.setPaid(cmd.paid());
        request.setTags(plan.tags());
        request.setLawyer(plan.lawyer());
        // КР №1: новое обращение — «Новое»; если юрист выбран сразу — «Назначено юристу».
        request.setStatus(plan.lawyer() == null ? RequestStatus.NEW : RequestStatus.ASSIGNED);
        request.setRiskLevel(risk(request));
        return requests.save(request);
    }

    private CreatePlan prepareCreate(RequestCreate cmd) {
        String number = cleanNullable(cmd.number());
        if (number != null && requests.existsByNumberIgnoreCase(number)) {
            throw new ConflictException("Номер обращения " + number + " уже используется");
        }
        Client client = requireClient(cmd.clientId());
        if (!client.isActive()) {
            throw new BusinessRuleException("Клиент «" + client.getFullName() + "» отключён: новые обращения не регистрируются");
        }
        Lawyer lawyer = null;
        if (cmd.lawyerId() != null) {
            lawyer = requireLawyer(cmd.lawyerId());
            RequestRules.requireLawyerFits(lawyer, cmd.category());
            RequestRules.requireCapacity(lawyer,
                    requests.countByLawyerIdAndArchivedFalseAndStatusIn(lawyer.getId(), OCCUPYING));
        }
        LocalDate today = today();
        if (cmd.deadline() != null && cmd.deadline().isBefore(today)) {
            throw new BusinessRuleException("Срок исполнения не может быть раньше даты регистрации (" + today + ")");
        }
        return new CreatePlan(number, client, lawyer, normalizeTags(cmd.tags()));
    }

    // ===================== Изменение =====================

    @Transactional
    public RequestResponse update(UUID id, RequestUpdate cmd) {
        LegalRequest request = require(id);
        RequestStatus before = request.getStatus();
        applyUpdate(request, planUpdate(request, cmd), currentUser.requireEntity());
        // Hibernate увеличивает version только при UPDATE во время flush; без него клиент получил бы старую версию.
        requests.flush();
        boolean statusChanged = before != request.getStatus();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("version", cmd.version());
        if (statusChanged) {
            details.put("from", before.name());
            details.put("to", request.getStatus().name());
        }
        audit.record(statusChanged ? "REQUEST_STATUS_CHANGED" : "REQUEST_UPDATED", "LEGAL_REQUEST", id,
                statusChanged
                        ? "Обращение " + request.getNumber() + ": «" + before.title() + "» → «" + request.getStatus().title() + "»"
                        : "Изменено обращение " + request.getNumber(),
                details);
        return mapper.toResponse(request);
    }

    /** Проверяет изменение без записи в базу (предварительная проверка CSV). */
    @Transactional(readOnly = true)
    public void validateUpdate(UUID id, RequestUpdate cmd) {
        planUpdate(require(id), cmd);
    }

    /** Изменение внутри уже открытой транзакции (CSV-импорт, массовые операции). */
    public void updateInternal(LegalRequest request, RequestUpdate cmd, UserAccount actor) {
        applyUpdate(request, planUpdate(request, cmd), actor);
    }

    private UpdatePlan planUpdate(LegalRequest r, RequestUpdate cmd) {
        if (r.isArchived()) {
            throw new BusinessRuleException("Обращение " + r.getNumber() + " в архиве. Восстановите его, чтобы изменить");
        }
        verifyVersion(cmd.version(), r);

        Set<String> tags = normalizeTags(cmd.tags());
        BigDecimal fee = money(cmd.fee());
        String number = cleanLine(cmd.number());
        String subject = cleanLine(cmd.subject());
        String description = cleanText(cmd.description());
        RequestStatus current = r.getStatus();
        UUID currentLawyerId = r.getLawyer() == null ? null : r.getLawyer().getId();

        if (current.isFinal()) {
            // КР №1: завершённое обращение не изменяется. Оплата может поступить позже, поэтому paid и теги доступны.
            String resolution = cleanNullableText(cmd.resolution());
            boolean changed = !number.equalsIgnoreCase(r.getNumber())
                    || !subject.equals(r.getSubject())
                    || !description.equals(r.getDescription())
                    || !cmd.clientId().equals(r.getClient().getId())
                    || !Objects.equals(cmd.lawyerId(), currentLawyerId)
                    || cmd.category() != r.getCategory()
                    || cmd.priority() != r.getPriority()
                    || cmd.status() != current
                    || !Objects.equals(cmd.deadline(), r.getDeadline())
                    || fee.compareTo(r.getFee()) != 0
                    || (resolution != null && !resolution.equals(r.getResolution()));
            if (changed) {
                throw new BusinessRuleException("Обращение в статусе «" + current.title()
                        + "» завершено: можно изменить только отметку об оплате и теги");
            }
            return new UpdatePlan(r.getNumber(), r.getSubject(), r.getDescription(), r.getClient(), r.getLawyer(),
                    r.getCategory(), r.getPriority(), current, r.getDeadline(), r.getFee(), cmd.paid(), tags,
                    r.getResolution(), r.getClosedAt());
        }

        if (!number.equalsIgnoreCase(r.getNumber()) && requests.existsByNumberIgnoreCaseAndIdNot(number, r.getId())) {
            throw new ConflictException("Номер обращения " + number + " уже используется");
        }

        Client client = r.getClient();
        if (!cmd.clientId().equals(client.getId())) {
            client = requireClient(cmd.clientId());
            if (!client.isActive()) {
                throw new BusinessRuleException("Клиент «" + client.getFullName() + "» отключён");
            }
        }

        LocalDate registered = LocalDate.ofInstant(r.getCreatedAt(), clock.getZone());
        if (cmd.deadline() != null && !cmd.deadline().equals(r.getDeadline()) && cmd.deadline().isBefore(registered)) {
            throw new BusinessRuleException("Срок исполнения не может быть раньше даты регистрации (" + registered + ")");
        }

        boolean lawyerChanged = !Objects.equals(cmd.lawyerId(), currentLawyerId);
        Lawyer lawyer = r.getLawyer();
        if (lawyerChanged) {
            RequestRules.requireLawyerChangeAllowed(current);
            lawyer = cmd.lawyerId() == null ? null : requireLawyer(cmd.lawyerId());
            if (lawyer != null) {
                RequestRules.requireLawyerFits(lawyer, cmd.category());
            }
        } else if (lawyer != null && cmd.category() != r.getCategory()) {
            RequestRules.requireSpecialization(lawyer, cmd.category());
        }

        RequestStatus target = cmd.status();
        if (current == RequestStatus.NEW && target == RequestStatus.NEW && lawyer != null) {
            target = RequestStatus.ASSIGNED; // выбор юриста для нового обращения = назначение
        }
        RequestRules.requireTransition(current, target);
        RequestRules.requireLawyerForStatus(target, lawyer);

        // Лимит проверяется, когда обращение начинает занимать юриста: назначение, смена юриста, возобновление.
        boolean alreadyCounted = current.occupiesLawyer() && !lawyerChanged;
        if (lawyer != null && target.occupiesLawyer() && !alreadyCounted) {
            RequestRules.requireCapacity(lawyer, requests.countByLawyerIdAndArchivedFalseAndStatusInAndIdNot(
                    lawyer.getId(), OCCUPYING, r.getId()));
        }

        String resolution = null;
        LocalDate closedAt = null;
        if (target == RequestStatus.CLOSED) {
            resolution = RequestRules.requireResolution(cmd.resolution());
            closedAt = today();
        } else if (target == RequestStatus.REJECTED) {
            resolution = cleanNullableText(cmd.resolution()); // необязательная причина отказа
        }

        return new UpdatePlan(number, subject, description, client, lawyer, cmd.category(), cmd.priority(), target,
                cmd.deadline(), fee, cmd.paid(), tags, resolution, closedAt);
    }

    private void applyUpdate(LegalRequest r, UpdatePlan plan, UserAccount actor) {
        r.setNumber(plan.number());
        r.setSubject(plan.subject());
        r.setDescription(plan.description());
        r.setClient(plan.client());
        r.setLawyer(plan.lawyer());
        r.setCategory(plan.category());
        r.setPriority(plan.priority());
        r.setStatus(plan.status());
        r.setDeadline(plan.deadline());
        r.setFee(plan.fee());
        r.setPaid(plan.paid());
        if (!r.getTags().equals(plan.tags())) {
            r.setTags(plan.tags());
        }
        r.setResolution(plan.resolution());
        r.setClosedAt(plan.closedAt());
        r.setRiskLevel(risk(r));
        r.setUpdatedBy(actor);
    }

    // ===================== Архив и удаление =====================

    @Transactional
    public RequestResponse archive(UUID id) {
        LegalRequest request = require(id);
        archiveInternal(request, currentUser.requireEntity());
        requests.flush();
        audit.record("REQUEST_ARCHIVED", "LEGAL_REQUEST", id, "Обращение " + request.getNumber() + " перемещено в архив", Map.of());
        return mapper.toResponse(request);
    }

    @Transactional
    public RequestResponse restore(UUID id) {
        LegalRequest request = require(id);
        restoreInternal(request, currentUser.requireEntity());
        requests.flush();
        audit.record("REQUEST_RESTORED", "LEGAL_REQUEST", id, "Обращение " + request.getNumber() + " восстановлено из архива", Map.of());
        return mapper.toResponse(request);
    }

    /** Окончательное удаление: только администратор, только из архива, с явным подтверждением. */
    @Transactional
    public void permanentDelete(UUID id, String confirmation) {
        if (!properties.permanentDeleteEnabled()) {
            throw new BusinessRuleException("Окончательное удаление отключено настройкой PERMANENT_DELETE_ENABLED");
        }
        if (!"PERMANENTLY_DELETE".equals(confirmation)) {
            throw new BadRequestException("Требуется заголовок X-Confirm-Delete: PERMANENTLY_DELETE");
        }
        LegalRequest request = require(id);
        if (!request.isArchived()) {
            throw new BusinessRuleException("Окончательно удалить можно только архивное обращение");
        }
        String number = request.getNumber();
        requests.delete(request);
        audit.record("REQUEST_DELETED", "LEGAL_REQUEST", id, "Обращение " + number + " удалено окончательно", Map.of());
    }

    private static void archiveInternal(LegalRequest request, UserAccount actor) {
        if (request.isArchived()) {
            throw new BusinessRuleException("Обращение уже в архиве");
        }
        RequestRules.requireArchivable(request.getStatus());
        request.archive(actor);
    }

    private static void restoreInternal(LegalRequest request, UserAccount actor) {
        if (!request.isArchived()) {
            throw new BusinessRuleException("Обращение не находится в архиве");
        }
        request.restore(actor);
    }

    // ===================== Массовые операции =====================

    /**
     * Применяет действие к каждому UUID отдельно и собирает ошибки по записям.
     * Ошибка одной записи не отменяет остальные: проверки выполняются до изменения сущности.
     */
    @Transactional
    public BulkResult bulk(BulkRequest request) {
        validateBulk(request);
        UserAccount actor = currentUser.requireEntity();
        List<BulkFailure> failures = new ArrayList<>();
        int succeeded = 0;
        for (UUID id : request.ids()) {
            LegalRequest item = requests.findById(id).orElse(null);
            if (item == null) {
                failures.add(new BulkFailure(id, null, "Обращение не найдено"));
                continue;
            }
            try {
                applyBulk(item, request, actor);
                succeeded++;
            } catch (BusinessRuleException | ConflictException | BadRequestException ex) {
                failures.add(new BulkFailure(id, item.getNumber(), ex.getMessage()));
            }
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("requested", request.ids().size());
        details.put("succeeded", succeeded);
        details.put("failed", failures.size());
        if (request.status() != null) details.put("status", request.status().name());
        if (request.tag() != null) details.put("tag", request.tag());
        audit.record("REQUEST_BULK_" + request.action().name(), "LEGAL_REQUEST", null,
                "Массовая операция " + request.action().name() + ": успешно " + succeeded + " из " + request.ids().size(),
                details);
        return new BulkResult(request.action(), request.ids().size(), succeeded, List.copyOf(failures));
    }

    private static void validateBulk(BulkRequest request) {
        if (request.action() == BulkAction.SET_STATUS) {
            if (request.status() == null) {
                throw new BadRequestException("Для SET_STATUS укажите status");
            }
            if (request.status() == RequestStatus.CLOSED || request.status() == RequestStatus.ASSIGNED) {
                throw new BadRequestException("Массово нельзя перевести в «Закрыто» или «Назначено»: нужны результат и юрист");
            }
        }
        if ((request.action() == BulkAction.ADD_TAG || request.action() == BulkAction.REMOVE_TAG)
                && (request.tag() == null || request.tag().isBlank())) {
            throw new BadRequestException("Для операции с тегом укажите tag");
        }
    }

    private void applyBulk(LegalRequest item, BulkRequest request, UserAccount actor) {
        switch (request.action()) {
            case ARCHIVE -> archiveInternal(item, actor);
            case RESTORE -> restoreInternal(item, actor);
            case SET_STATUS -> {
                if (item.getStatus() == request.status()) {
                    throw new BusinessRuleException("Обращение уже в статусе «" + request.status().title() + "»");
                }
                updateInternal(item, snapshot(item, request.status()), actor);
            }
            case ADD_TAG -> {
                requireEditable(item);
                String tag = normalizeTag(request.tag());
                if (item.getTags().contains(tag)) {
                    throw new BusinessRuleException("Тег «" + tag + "» уже назначен");
                }
                if (item.getTags().size() >= MAX_TAGS) {
                    throw new BusinessRuleException("У обращения уже " + MAX_TAGS + " тегов");
                }
                item.getTags().add(tag);
                item.setUpdatedBy(actor);
            }
            case REMOVE_TAG -> {
                requireEditable(item);
                String tag = normalizeTag(request.tag());
                if (!item.getTags().remove(tag)) {
                    throw new BusinessRuleException("У обращения нет тега «" + tag + "»");
                }
                item.setUpdatedBy(actor);
            }
        }
    }

    private static void requireEditable(LegalRequest item) {
        if (item.isArchived()) {
            throw new BusinessRuleException("Обращение в архиве");
        }
    }

    /** Команда изменения, совпадающая с текущим состоянием, но с другим статусом. */
    private static RequestUpdate snapshot(LegalRequest r, RequestStatus status) {
        return new RequestUpdate(r.getNumber(), r.getSubject(), r.getDescription(), r.getClient().getId(),
                r.getLawyer() == null ? null : r.getLawyer().getId(), r.getCategory(), r.getPriority(), status,
                r.getDeadline(), r.getFee(), r.isPaid(), new LinkedHashSet<>(r.getTags()), r.getResolution(),
                r.getVersion());
    }

    // ===================== Вспомогательное =====================

    public LegalRequest require(UUID id) {
        return requests.findWithRefsById(id).orElseThrow(() -> new NotFoundException("Обращение не найдено"));
    }

    private Client requireClient(UUID id) {
        return clients.findById(id).orElseThrow(() -> new BadRequestException("Клиент не найден"));
    }

    private Lawyer requireLawyer(UUID id) {
        return lawyers.findById(id).orElseThrow(() -> new BadRequestException("Юрист не найден в справочнике"));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private ru.mirea.legalcrm.domain.RiskLevel risk(LegalRequest r) {
        return riskCalculator.calculate(r.getStatus(), r.getPriority(), r.getDeadline(), r.getLawyer() != null, today());
    }

    private static void verifyVersion(Long requested, LegalRequest r) {
        if (requested == null) {
            throw new BadRequestException("Для изменения требуется поле version");
        }
        if (requested != r.getVersion()) {
            throw new ConflictException("Обращение " + r.getNumber() + " уже изменено другим пользователем "
                    + "(версия " + r.getVersion() + ", у вас " + requested + "). Обновите карточку");
        }
    }

    static Set<String> normalizeTags(Set<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return Set.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String tag : tags) {
            result.add(normalizeTag(tag));
        }
        if (result.size() > MAX_TAGS) {
            throw new BadRequestException("Допустимо не более " + MAX_TAGS + " тегов");
        }
        return result;
    }

    static String normalizeTag(String value) {
        String tag = value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        if (!TAG.matcher(tag).matches()) {
            throw new BadRequestException("Тег «" + value + "»: 1–50 символов, буквы, цифры, пробел, - и _");
        }
        return tag;
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String cleanLine(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private static String cleanNullable(String value) {
        return value == null || value.isBlank() ? null : cleanLine(value);
    }

    private static String cleanText(String value) {
        return value == null ? "" : value.trim();
    }

    private static String cleanNullableText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record CreatePlan(String number, Client client, Lawyer lawyer, Set<String> tags) {
    }

    private record UpdatePlan(String number, String subject, String description, Client client, Lawyer lawyer,
                              ServiceCategory category, Priority priority, RequestStatus status, LocalDate deadline,
                              BigDecimal fee, boolean paid, Set<String> tags, String resolution, LocalDate closedAt) {
    }
}
