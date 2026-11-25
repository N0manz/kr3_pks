package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.dto.ImportDtos.ImportMode;
import ru.mirea.legalcrm.dto.ImportDtos.ImportPreview;
import ru.mirea.legalcrm.dto.ImportDtos.ImportResult;
import ru.mirea.legalcrm.dto.PageResponse;
import ru.mirea.legalcrm.dto.RequestDtos.BulkRequest;
import ru.mirea.legalcrm.dto.RequestDtos.BulkResult;
import ru.mirea.legalcrm.dto.RequestDtos.RequestCreate;
import ru.mirea.legalcrm.dto.RequestDtos.RequestResponse;
import ru.mirea.legalcrm.dto.RequestDtos.RequestUpdate;
import ru.mirea.legalcrm.filter.RequestFilter;
import ru.mirea.legalcrm.filter.RequestFilterFactory;
import ru.mirea.legalcrm.service.CsvRequestService;
import ru.mirea.legalcrm.service.LegalRequestService;
import ru.mirea.legalcrm.web.PageableFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * REST API основной сущности — обращений клиентов.
 * Контроллер только принимает HTTP-запрос и возвращает DTO; правила находятся в сервисе.
 */
@RestController
@RequestMapping("/api/requests")
@Tag(name = "Обращения")
public class LegalRequestController {
    private static final String READ = "hasAnyRole('VIEWER','MANAGER','ADMIN')";
    private static final String WRITE = "hasAnyRole('MANAGER','ADMIN')";

    private final LegalRequestService requests;
    private final CsvRequestService csv;
    private final RequestFilterFactory filters;
    private final PageableFactory pageables;

    public LegalRequestController(LegalRequestService requests, CsvRequestService csv,
                                  RequestFilterFactory filters, PageableFactory pageables) {
        this.requests = requests;
        this.csv = csv;
        this.filters = filters;
        this.pageables = pageables;
    }

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "Поиск, фильтрация, сортировка и пагинация",
            description = "q — свободный поиск и команды: статус:в_работе юрист:Белова услуга:суд приоритет:срочный "
                    + "оплачено:нет риск:высокий тег:vip архив:все стоимость>=10000. "
                    + "sort: number|subject|created|updated|deadline|fee|status|client|lawyer,asc|desc")
    public PageResponse<RequestResponse> search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) UUID lawyerId,
            @RequestParam(required = false) UUID clientId,
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) ServiceCategory category,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) Boolean paid,
            @RequestParam(required = false) RiskLevel risk,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String archived,
            @RequestParam(required = false) String feeOp,
            @RequestParam(required = false) BigDecimal fee,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "created,desc") String sort) {
        RequestFilter filter = filters.build(q, lawyerId, clientId, status, category, priority, paid, risk, tag,
                archived, feeOp, fee);
        return PageResponse.from(requests.search(filter, pageables.requests(page, size, sort)));
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Карточка обращения")
    public RequestResponse get(@PathVariable UUID id) {
        return requests.get(id);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    @Operation(summary = "Создание обращения")
    public ResponseEntity<RequestResponse> create(@Valid @RequestBody RequestCreate request) {
        return ResponseEntity.status(201).body(requests.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Изменение обращения (с проверкой version)")
    public RequestResponse update(@PathVariable UUID id, @Valid @RequestBody RequestUpdate request) {
        return requests.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Архивирование вместо удаления")
    public RequestResponse archive(@PathVariable UUID id) {
        return requests.archive(id);
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize(WRITE)
    @Operation(summary = "Восстановление из архива")
    public RequestResponse restore(@PathVariable UUID id) {
        return requests.restore(id);
    }

    @DeleteMapping("/{id}/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Окончательное удаление архивного обращения (только администратор)",
            description = "Требуется заголовок X-Confirm-Delete: PERMANENTLY_DELETE")
    public ResponseEntity<Void> permanentDelete(@PathVariable UUID id,
                                                @RequestHeader(name = "X-Confirm-Delete", required = false) String confirm) {
        requests.permanentDelete(id, confirm);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk")
    @PreAuthorize(WRITE)
    @Operation(summary = "Массовая операция над набором UUID")
    public BulkResult bulk(@Valid @RequestBody BulkRequest request) {
        return requests.bulk(request);
    }

    @PostMapping(value = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(WRITE)
    @Operation(summary = "Предварительная проверка CSV без записи в базу")
    public ImportPreview previewImport(@RequestPart("file") MultipartFile file,
                                       @RequestParam(defaultValue = "CREATE_ONLY") ImportMode mode) {
        return csv.preview(file, mode);
    }

    @PostMapping(value = "/import/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(WRITE)
    @Operation(summary = "Применение CSV: сохраняются только корректные строки")
    public ImportResult applyImport(@RequestPart("file") MultipartFile file,
                                    @RequestParam(defaultValue = "CREATE_ONLY") ImportMode mode) {
        return csv.apply(file, mode);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Экспорт CSV с учётом текущего фильтра")
    public void export(@RequestParam(defaultValue = "") String q,
                       @RequestParam(required = false) UUID lawyerId,
                       @RequestParam(required = false) UUID clientId,
                       @RequestParam(required = false) RequestStatus status,
                       @RequestParam(required = false) ServiceCategory category,
                       @RequestParam(required = false) Priority priority,
                       @RequestParam(required = false) Boolean paid,
                       @RequestParam(required = false) RiskLevel risk,
                       @RequestParam(required = false) String tag,
                       @RequestParam(required = false) String archived,
                       @RequestParam(required = false) String feeOp,
                       @RequestParam(required = false) BigDecimal fee,
                       HttpServletResponse response) throws IOException {
        RequestFilter filter = filters.build(q, lawyerId, clientId, status, category, priority, paid, risk, tag,
                archived, feeOp, fee);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"legal-requests-" + LocalDate.now() + ".csv\"");
        csv.export(filter, response.getOutputStream());
    }
}
