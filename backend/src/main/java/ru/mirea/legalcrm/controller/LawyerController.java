package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.dto.LawyerDtos.LawyerRequest;
import ru.mirea.legalcrm.dto.LawyerDtos.LawyerResponse;
import ru.mirea.legalcrm.service.LawyerService;

import java.util.List;
import java.util.UUID;

/** Справочник юристов: читают все роли, изменяет только администратор. */
@RestController
@RequestMapping("/api/lawyers")
@Tag(name = "Справочник юристов")
public class LawyerController {
    private final LawyerService lawyers;

    public LawyerController(LawyerService lawyers) {
        this.lawyers = lawyers;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('VIEWER','MANAGER','ADMIN')")
    public List<LawyerResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly,
                                     @RequestParam(required = false) ServiceCategory specialization) {
        return lawyers.list(activeOnly, specialization);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LawyerResponse> create(@Valid @RequestBody LawyerRequest request) {
        return ResponseEntity.status(201).body(lawyers.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public LawyerResponse update(@PathVariable UUID id, @Valid @RequestBody LawyerRequest request) {
        return lawyers.update(id, request);
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public LawyerResponse setActive(@PathVariable UUID id, @RequestParam boolean active, @RequestParam long version) {
        return lawyers.setActive(id, active, version);
    }
}
