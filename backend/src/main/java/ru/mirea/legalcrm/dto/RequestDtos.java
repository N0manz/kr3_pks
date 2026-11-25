package ru.mirea.legalcrm.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.ServiceCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Контракты обращений и массовых операций. */
public final class RequestDtos {
    private RequestDtos() {
    }

    public static final String NUMBER_REGEXP = "^[A-Za-zА-Яа-я0-9][A-Za-zА-Яа-я0-9._/\\-]{0,31}$";

    /** Создание: статус задаёт сервер (NEW, а при выбранном юристе — ASSIGNED). */
    public record RequestCreate(
            @Size(max = 32) @Pattern(regexp = NUMBER_REGEXP, message = "номер: буквы, цифры и . _ / -") String number,
            @NotBlank @Size(min = 5, max = 200) String subject,
            @NotBlank @Size(min = 10, max = 10000) String description,
            @NotNull UUID clientId,
            UUID lawyerId,
            @NotNull ServiceCategory category,
            @NotNull Priority priority,
            LocalDate deadline,
            @NotNull @DecimalMin("0.00") @DecimalMax("9999999999.99") @Digits(integer = 10, fraction = 2) BigDecimal fee,
            boolean paid,
            @Size(max = 20) Set<@NotBlank @Size(max = 50) String> tags) {
    }

    /** Полное изменение карточки. Поле version обязательно для контроля конкурентного изменения. */
    public record RequestUpdate(
            @NotBlank @Size(max = 32) @Pattern(regexp = NUMBER_REGEXP, message = "номер: буквы, цифры и . _ / -") String number,
            @NotBlank @Size(min = 5, max = 200) String subject,
            @NotBlank @Size(min = 10, max = 10000) String description,
            @NotNull UUID clientId,
            UUID lawyerId,
            @NotNull ServiceCategory category,
            @NotNull Priority priority,
            @NotNull RequestStatus status,
            LocalDate deadline,
            @NotNull @DecimalMin("0.00") @DecimalMax("9999999999.99") @Digits(integer = 10, fraction = 2) BigDecimal fee,
            boolean paid,
            @Size(max = 20) Set<@NotBlank @Size(max = 50) String> tags,
            @Size(max = 10000) String resolution,
            @NotNull Long version) {
    }

    public record ClientRef(UUID id, String fullName, String email, String phone, boolean active) {
    }

    public record LawyerRef(UUID id, String fullName, String licenseNumber, ServiceCategory specialization,
                            boolean active) {
    }

    public record RequestResponse(
            UUID id,
            String number,
            String subject,
            String description,
            ClientRef client,
            LawyerRef lawyer,
            ServiceCategory category,
            Priority priority,
            RequestStatus status,
            Set<RequestStatus> allowedTransitions,
            LocalDate deadline,
            LocalDate closedAt,
            String resolution,
            BigDecimal fee,
            boolean paid,
            RiskLevel riskLevel,
            boolean archived,
            Instant archivedAt,
            List<String> tags,
            String createdByName,
            String updatedByName,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }

    public enum BulkAction { ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG }

    public record BulkRequest(
            @NotNull @Size(min = 1, max = 500) Set<@NotNull UUID> ids,
            @NotNull BulkAction action,
            RequestStatus status,
            @Size(max = 50) String tag) {
    }

    public record BulkFailure(UUID id, String number, String message) {
    }

    public record BulkResult(BulkAction action, int requested, int succeeded, List<BulkFailure> failures) {
    }
}
