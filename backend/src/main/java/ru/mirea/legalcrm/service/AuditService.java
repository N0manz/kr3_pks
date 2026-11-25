package ru.mirea.legalcrm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.AuditEvent;
import ru.mirea.legalcrm.dto.AuditDtos.AuditResponse;
import ru.mirea.legalcrm.repository.AuditEventRepository;
import ru.mirea.legalcrm.security.CurrentUserService;
import ru.mirea.legalcrm.security.UserPrincipal;
import ru.mirea.legalcrm.web.RequestMetadata;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Запись и просмотр журнала аудита. */
@Service
public class AuditService {
    private final AuditEventRepository events;
    private final ObjectMapper objectMapper;
    private final RequestMetadata metadata;

    public AuditService(AuditEventRepository events, ObjectMapper objectMapper, RequestMetadata metadata) {
        this.events = events;
        this.objectMapper = objectMapper;
        this.metadata = metadata;
    }

    /**
     * Событие изменения данных пишется в ТУ ЖЕ транзакцию (REQUIRED):
     * если изменение откатится, запись аудита тоже исчезнет — журнал не врёт.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void record(String eventType, String entityType, UUID entityId, String summary, Map<String, ?> details) {
        UserPrincipal principal = CurrentUserService.principal().orElse(null);
        save(principal == null ? null : principal.id(), principal == null ? null : principal.email(),
                eventType, entityType, entityId, summary, details);
    }

    /**
     * Событие безопасности пишется в ОТДЕЛЬНОЙ транзакции (REQUIRES_NEW):
     * неудачный вход завершится исключением и откатом, но след в журнале останется.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependent(UUID actorId, String actorEmail, String eventType, String entityType,
                                  UUID entityId, String summary, Map<String, ?> details) {
        save(actorId, actorEmail, eventType, entityType, entityId, summary, details);
    }

    @Transactional(readOnly = true)
    public Page<AuditResponse> search(String query, String eventType, Pageable pageable) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String type = eventType == null || eventType.isBlank() ? null : eventType.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() > 200) {
            normalized = normalized.substring(0, 200);
        }
        String like = "%" + normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        boolean hasQuery = !normalized.isBlank();
        Specification<AuditEvent> spec = (root, cq, cb) -> {
            var predicate = cb.conjunction();
            if (hasQuery) {
                predicate = cb.and(predicate, cb.or(
                        cb.like(cb.lower(root.get("actorEmail")), like, '\\'),
                        cb.like(cb.lower(root.get("eventType")), like, '\\'),
                        cb.like(cb.lower(root.get("entityType")), like, '\\'),
                        cb.like(cb.lower(root.get("summary")), like, '\\'),
                        cb.like(cb.lower(root.get("correlationId")), like, '\\')));
            }
            if (type != null) {
                predicate = cb.and(predicate, cb.equal(root.get("eventType"), type));
            }
            return predicate;
        };
        return events.findAll(spec, pageable).map(AuditService::toResponse);
    }

    private void save(UUID actorId, String actorEmail, String eventType, String entityType, UUID entityId,
                      String summary, Map<String, ?> details) {
        String json = null;
        if (details != null && !details.isEmpty()) {
            try {
                json = objectMapper.writeValueAsString(details);
            } catch (JsonProcessingException ex) {
                json = "{\"serialization\":\"failed\"}";
            }
        }
        events.save(new AuditEvent(actorId, actorEmail, eventType, entityType, entityId, summary,
                metadata.correlationId(), metadata.ipAddress(), metadata.userAgent(), json));
    }

    private static AuditResponse toResponse(AuditEvent event) {
        return new AuditResponse(event.getId(), event.getActorId(), event.getActorEmail(), event.getEventType(),
                event.getEntityType(), event.getEntityId(), event.getSummary(), event.getCorrelationId(),
                event.getIpAddress(), event.getOccurredAt(), event.getDetailsJson());
    }
}
