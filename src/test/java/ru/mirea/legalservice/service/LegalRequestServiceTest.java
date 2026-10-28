package ru.mirea.legalservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.mirea.legalservice.exception.*;
import ru.mirea.legalservice.model.*;
import ru.mirea.legalservice.repository.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LegalRequestServiceTest {
    private final MemoryRequests requests = new MemoryRequests();
    private final Client client = new Client(1, "Иванов Иван", "+79001234567", "ivan@mail.ru", LocalDate.now());
    private final Lawyer lawyer = new Lawyer(1, "Петров Пётр", "+79001234568", ServiceCategory.CONSULTATION, "1234");
    private LegalRequestService service;

    @BeforeEach
    void setup() {
        ClientRepository clients = new ClientRepository() {
            @Override public Optional<Client> findById(Long id) { return id == 1 ? Optional.of(client) : Optional.empty(); }
        };
        LawyerRepository lawyers = new LawyerRepository() {
            @Override public Optional<Lawyer> findById(Long id) { return id == 1 ? Optional.of(lawyer) : Optional.empty(); }
        };
        service = new LegalRequestService(requests, clients, lawyers);
    }

    private LegalRequest create() {
        return service.create(1, "Проверка договора", "Требуется юридическая консультация", ServiceCategory.CONSULTATION,
                Priority.NORMAL, LocalDate.now().plusDays(1), new BigDecimal("2500.50"));
    }

    @Test
    void fullLifecycleKeepsResolutionAndDates() {
        LegalRequest request = create();
        assertEquals(RequestStatus.NEW, request.getStatus());
        service.update(request.getId(), "Новая тема обращения", "Подробное описание ситуации", Priority.HIGH);
        service.assignLawyer(request.getId(), 1);
        service.changeStatus(request.getId(), RequestStatus.IN_PROGRESS);
        service.close(request.getId(), "Консультация проведена успешно");
        assertEquals(RequestStatus.CLOSED, request.getStatus());
        assertEquals(LocalDate.now(), request.getClosedAt());
        assertEquals("Консультация проведена успешно", request.getResolution());
        assertThrows(BusinessException.class, () -> service.update(request.getId(), "Ещё одна тема", null, null));
        assertThrows(BusinessException.class, () -> service.delete(request.getId()));
    }

    @Test
    void onlyNewRequestCanBeDeleted() {
        LegalRequest request = create();
        service.delete(request.getId());
        assertThrows(EntityNotFoundException.class, () -> service.findById(request.getId()));
    }

    @Test
    void validatesClientDatesAndTextBeforeSaving() {
        assertThrows(EntityNotFoundException.class, () -> service.create(99, "Тема обращения", "Полное описание", ServiceCategory.CONSULTATION, Priority.NORMAL, null, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> service.create(1, "x".repeat(201), "Полное описание", ServiceCategory.CONSULTATION, Priority.NORMAL, null, BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> service.create(1, "Тема обращения", "Полное описание", ServiceCategory.CONSULTATION, Priority.NORMAL, LocalDate.now().minusDays(1), BigDecimal.ZERO));
        assertTrue(requests.values.isEmpty());
    }

    @Test
    void assignmentChecksSpecializationAndCapacity() {
        LegalRequest request = create();
        lawyer.setSpecialization(ServiceCategory.FAMILY_LAW);
        assertThrows(BusinessException.class, () -> service.assignLawyer(request.getId(), 1));
        lawyer.setSpecialization(ServiceCategory.CONSULTATION);
        requests.active = 5;
        assertThrows(BusinessException.class, () -> service.assignLawyer(request.getId(), 1));
        requests.active = 4;
        service.assignLawyer(request.getId(), 1);
        requests.active = 5;
        assertDoesNotThrow(() -> service.assignLawyer(request.getId(), 1));
    }

    @Test
    void statusCannotBypassLawyerAssignmentOrClosingResult() {
        LegalRequest request = create();
        assertThrows(BusinessException.class, () -> service.changeStatus(request.getId(), RequestStatus.ASSIGNED));
        assertThrows(BusinessException.class, () -> service.changeStatus(request.getId(), RequestStatus.IN_PROGRESS));
        service.assignLawyer(request.getId(), 1);
        service.changeStatus(request.getId(), RequestStatus.IN_PROGRESS);
        assertThrows(BusinessException.class, () -> service.changeStatus(request.getId(), RequestStatus.CLOSED));
        assertThrows(ValidationException.class, () -> service.close(request.getId(), ""));
        assertNull(request.getClosedAt());
    }

    @Test
    void resumingCannotExceedCapacity() {
        LegalRequest request = create();
        service.assignLawyer(request.getId(), 1);
        service.changeStatus(request.getId(), RequestStatus.ON_HOLD);
        requests.active = 5;
        assertThrows(BusinessException.class, () -> service.changeStatus(request.getId(), RequestStatus.IN_PROGRESS));
        assertEquals(RequestStatus.ON_HOLD, request.getStatus());
        requests.active = 4;
        service.changeStatus(request.getId(), RequestStatus.IN_PROGRESS);
        assertEquals(RequestStatus.IN_PROGRESS, request.getStatus());
    }

    private static class MemoryRequests extends LegalRequestRepository {
        private final Map<Long, LegalRequest> values = new LinkedHashMap<>();
        private int active;
        @Override public LegalRequest save(LegalRequest request) { request.setId(values.size() + 1); values.put(request.getId(), request); return request; }
        @Override public Optional<LegalRequest> findById(Long id) { return Optional.ofNullable(values.get(id)); }
        @Override public boolean update(LegalRequest request) { values.put(request.getId(), request); return true; }
        @Override public boolean deleteById(Long id) { return values.remove(id) != null; }
        @Override public int countActiveByLawyer(long id) { return active; }
    }
}
