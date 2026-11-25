package ru.mirea.legalcrm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.mirea.legalcrm.domain.ServiceCategory;

import java.time.Instant;
import java.util.UUID;

/** Контракты справочника юристов. */
public final class LawyerDtos {
    private LawyerDtos() {
    }

    public record LawyerRequest(
            @NotBlank @Size(min = 3, max = 120) String fullName,
            @NotBlank @Size(max = 30)
            @Pattern(regexp = "^[+0-9()\\-\\s]{10,30}$", message = "телефон: цифры, пробелы, + ( ) -, не менее 10 символов")
            String phone,
            @NotNull ServiceCategory specialization,
            @NotBlank @Size(max = 30)
            @Pattern(regexp = "^[A-Za-zА-Яа-я0-9][A-Za-zА-Яа-я0-9\\-/]{2,29}$", message = "номер удостоверения: буквы, цифры, - и /")
            String licenseNumber,
            Long version) {
    }

    public record LawyerResponse(
            UUID id,
            String fullName,
            String phone,
            ServiceCategory specialization,
            String licenseNumber,
            boolean active,
            long activeCases,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }
}
