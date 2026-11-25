package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.dto.PageResponse;
import ru.mirea.legalcrm.dto.UserDtos.CreateUserRequest;
import ru.mirea.legalcrm.dto.UserDtos.ResetPasswordRequest;
import ru.mirea.legalcrm.dto.UserDtos.UpdateUserRequest;
import ru.mirea.legalcrm.dto.UserDtos.UserResponse;
import ru.mirea.legalcrm.service.UserAdminService;
import ru.mirea.legalcrm.web.PageableFactory;

import java.util.UUID;

/** Администрирование учётных записей. */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Администрирование: пользователи")
public class AdminUserController {
    private final UserAdminService users;
    private final PageableFactory pageables;

    public AdminUserController(UserAdminService users, PageableFactory pageables) {
        this.users = users;
        this.pageables = pageables;
    }

    @GetMapping
    public PageResponse<UserResponse> list(@RequestParam(defaultValue = "") String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size,
                                           @RequestParam(defaultValue = "email,asc") String sort) {
        return PageResponse.from(users.list(q, pageables.users(page, size, sort)));
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(201).body(users.create(request));
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request) {
        return users.update(id, request);
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<Void> resetPassword(@PathVariable UUID id, @Valid @RequestBody ResetPasswordRequest request) {
        users.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }
}
