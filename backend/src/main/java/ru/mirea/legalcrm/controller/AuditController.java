package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.dto.AuditDtos.AuditResponse;
import ru.mirea.legalcrm.dto.PageResponse;
import ru.mirea.legalcrm.service.AuditService;
import ru.mirea.legalcrm.web.PageableFactory;

/** Журнал аудита: только администратор. */
@RestController
@RequestMapping("/api/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Администрирование: аудит")
public class AuditController {
    private final AuditService audit;
    private final PageableFactory pageables;

    public AuditController(AuditService audit, PageableFactory pageables) {
        this.audit = audit;
        this.pageables = pageables;
    }

    @GetMapping
    public PageResponse<AuditResponse> list(@RequestParam(defaultValue = "") String q,
                                            @RequestParam(required = false) String eventType,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "25") int size,
                                            @RequestParam(defaultValue = "occurred,desc") String sort) {
        return PageResponse.from(audit.search(q, eventType, pageables.audit(page, size, sort)));
    }
}
