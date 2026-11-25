package ru.mirea.legalcrm.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.Client;
import ru.mirea.legalcrm.dto.ClientDtos.ClientRequest;
import ru.mirea.legalcrm.dto.ClientDtos.ClientResponse;
import ru.mirea.legalcrm.dto.PageResponse;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.error.ConflictException;
import ru.mirea.legalcrm.error.NotFoundException;
import ru.mirea.legalcrm.repository.ClientRepository;
import ru.mirea.legalcrm.repository.LegalRequestRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Клиенты: поиск, регистрация, изменение, отключение. Физического удаления нет. */
@Service
public class ClientService {
    private final ClientRepository clients;
    private final LegalRequestRepository requests;
    private final AuditService audit;
    private final Clock clock;

    public ClientService(ClientRepository clients, LegalRequestRepository requests, AuditService audit, Clock clock) {
        this.clients = clients;
        this.requests = requests;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> search(String query, Boolean active, Pageable pageable) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 200) {
            throw new BadRequestException("Строка поиска слишком длинная");
        }
        String like = "%" + normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Specification<Client> spec = (root, cq, cb) -> {
            var predicate = cb.conjunction();
            if (!normalized.isBlank()) {
                predicate = cb.and(predicate, cb.or(
                        cb.like(cb.lower(root.get("fullName")), like, '\\'),
                        cb.like(cb.lower(root.get("email")), like, '\\'),
                        cb.like(cb.lower(root.get("phone")), like, '\\')));
            }
            if (active != null) {
                predicate = cb.and(predicate, cb.equal(root.get("active"), active));
            }
            return predicate;
        };
        Page<Client> page = clients.findAll(spec, pageable);
        Map<UUID, Long> counts = new HashMap<>();
        List<UUID> ids = page.getContent().stream().map(Client::getId).toList();
        if (!ids.isEmpty()) {
            for (Object[] row : requests.countByClients(ids)) {
                counts.put((UUID) row[0], ((Number) row[1]).longValue());
            }
        }
        return PageResponse.from(page.map(client -> toResponse(client, counts.getOrDefault(client.getId(), 0L))));
    }

    @Transactional(readOnly = true)
    public ClientResponse get(UUID id) {
        Client client = require(id);
        return toResponse(client, countFor(id));
    }

    @Transactional
    public ClientResponse create(ClientRequest request) {
        String email = normalizeEmail(request.email());
        if (clients.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Клиент с email " + email + " уже зарегистрирован");
        }
        Client client = new Client(UUID.randomUUID(), clean(request.fullName()), clean(request.phone()), email,
                LocalDate.now(clock));
        clients.save(client);
        audit.record("CLIENT_CREATED", "CLIENT", client.getId(), "Зарегистрирован клиент " + client.getFullName(), Map.of());
        return toResponse(client, 0);
    }

    @Transactional
    public ClientResponse update(UUID id, ClientRequest request) {
        Client client = require(id);
        verifyVersion(request.version(), client.getVersion());
        String email = normalizeEmail(request.email());
        if (clients.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflictException("Клиент с email " + email + " уже зарегистрирован");
        }
        client.setFullName(clean(request.fullName()));
        client.setPhone(clean(request.phone()));
        client.setEmail(email);
        clients.flush();
        audit.record("CLIENT_UPDATED", "CLIENT", id, "Изменены данные клиента " + client.getFullName(), Map.of());
        return toResponse(client, countFor(id));
    }

    /** Отключённый клиент остаётся в истории, но новые обращения для него не создаются. */
    @Transactional
    public ClientResponse setActive(UUID id, boolean active, long version) {
        Client client = require(id);
        verifyVersion(version, client.getVersion());
        client.setActive(active);
        clients.flush();
        audit.record(active ? "CLIENT_ENABLED" : "CLIENT_DISABLED", "CLIENT", id,
                (active ? "Включён" : "Отключён") + " клиент " + client.getFullName(), Map.of());
        return toResponse(client, countFor(id));
    }

    private long countFor(UUID id) {
        return requests.countByClients(List.of(id)).stream().mapToLong(row -> ((Number) row[1]).longValue()).sum();
    }

    private Client require(UUID id) {
        return clients.findById(id).orElseThrow(() -> new NotFoundException("Клиент не найден"));
    }

    private static void verifyVersion(Long requested, long actual) {
        if (requested == null) {
            throw new BadRequestException("Для изменения требуется поле version");
        }
        if (requested != actual) {
            throw new ConflictException("Данные клиента уже изменены другим пользователем. Обновите список");
        }
    }

    private static String clean(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String normalizeEmail(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static ClientResponse toResponse(Client c, long requestCount) {
        return new ClientResponse(c.getId(), c.getFullName(), c.getPhone(), c.getEmail(), c.getRegisteredAt(),
                c.isActive(), requestCount, c.getCreatedAt(), c.getUpdatedAt(), c.getVersion());
    }
}
