package ru.mirea.legalcrm.service;

import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.domain.Client;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.LegalRequest;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.dto.RequestDtos.ClientRef;
import ru.mirea.legalcrm.dto.RequestDtos.LawyerRef;
import ru.mirea.legalcrm.dto.RequestDtos.RequestResponse;

import java.util.EnumSet;
import java.util.Set;

/**
 * Entity → DTO. Вызывается внутри транзакции сервиса: ленивые связи ещё доступны,
 * а JPA-сущность наружу из контроллера не выходит.
 */
@Component
public class RequestMapper {

    public RequestResponse toResponse(LegalRequest r) {
        Client client = r.getClient();
        Lawyer lawyer = r.getLawyer();
        Set<RequestStatus> transitions = r.isArchived() || r.getStatus().allowedTransitions().isEmpty()
                ? Set.of() : EnumSet.copyOf(r.getStatus().allowedTransitions());
        return new RequestResponse(
                r.getId(),
                r.getNumber(),
                r.getSubject(),
                r.getDescription(),
                new ClientRef(client.getId(), client.getFullName(), client.getEmail(), client.getPhone(), client.isActive()),
                lawyer == null ? null : new LawyerRef(lawyer.getId(), lawyer.getFullName(), lawyer.getLicenseNumber(),
                        lawyer.getSpecialization(), lawyer.isActive()),
                r.getCategory(),
                r.getPriority(),
                r.getStatus(),
                transitions,
                r.getDeadline(),
                r.getClosedAt(),
                r.getResolution(),
                r.getFee(),
                r.isPaid(),
                r.getRiskLevel(),
                r.isArchived(),
                r.getArchivedAt(),
                r.getTags().stream().sorted().toList(),
                r.getCreatedBy() == null ? null : r.getCreatedBy().getDisplayName(),
                r.getUpdatedBy() == null ? null : r.getUpdatedBy().getDisplayName(),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                r.getVersion());
    }
}
