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
import ru.mirea.legalcrm.dto.ClientDtos.ClientRequest;
import ru.mirea.legalcrm.dto.ClientDtos.ClientResponse;
import ru.mirea.legalcrm.dto.PageResponse;
import ru.mirea.legalcrm.service.ClientService;
import ru.mirea.legalcrm.web.PageableFactory;

import java.util.UUID;

/** Клиенты: регистрация и изменение доступны менеджеру, просмотр — всем ролям. */
@RestController
@RequestMapping("/api/clients")
@Tag(name = "Клиенты")
public class ClientController {
    private final ClientService clients;
    private final PageableFactory pageables;

    public ClientController(ClientService clients, PageableFactory pageables) {
        this.clients = clients;
        this.pageables = pageables;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('VIEWER','MANAGER','ADMIN')")
    public PageResponse<ClientResponse> search(@RequestParam(defaultValue = "") String q,
                                               @RequestParam(required = false) Boolean active,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(defaultValue = "name,asc") String sort) {
        return clients.search(q, active, pageables.clients(page, size, sort));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('VIEWER','MANAGER','ADMIN')")
    public ClientResponse get(@PathVariable UUID id) {
        return clients.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ResponseEntity<ClientResponse> create(@Valid @RequestBody ClientRequest request) {
        return ResponseEntity.status(201).body(clients.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ClientResponse update(@PathVariable UUID id, @Valid @RequestBody ClientRequest request) {
        return clients.update(id, request);
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ClientResponse setActive(@PathVariable UUID id, @RequestParam boolean active, @RequestParam long version) {
        return clients.setActive(id, active, version);
    }
}
