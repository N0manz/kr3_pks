package ru.mirea.legalcrm.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Контракты клиентов. Ограничения совпадают с правилами КР №1. */
public final class ClientDtos {
    private ClientDtos() {
    }

    public record ClientRequest(
            @NotBlank @Size(min = 3, max = 120) String fullName,
            @NotBlank @Size(max = 30)
            @Pattern(regexp = "^[+0-9()\\-\\s]{10,30}$", message = "телефон: цифры, пробелы, + ( ) -, не менее 10 символов")
            String phone,
            @NotBlank @Email @Size(max = 120) String email,
            Long version) {
    }

    public record ClientResponse(
            UUID id,
            String fullName,
            String phone,
            String email,
            LocalDate registeredAt,
            boolean active,
            long requestCount,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }
}
