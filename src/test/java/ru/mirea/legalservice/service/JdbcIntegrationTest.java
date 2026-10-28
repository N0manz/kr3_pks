package ru.mirea.legalservice.service;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import ru.mirea.legalservice.exception.*;
import ru.mirea.legalservice.model.*;
import ru.mirea.legalservice.repository.*;
import ru.mirea.legalservice.util.DatabaseManager;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "legal.db.tests", matches = "true")
class JdbcIntegrationTest {
    private static final String SCHEMA = "legal_test_" + UUID.randomUUID().toString().replace("-", "");
    private static String originalUrl;
    private static final ClientRepository clients = new ClientRepository();
    private static final LawyerRepository lawyers = new LawyerRepository();
    private static final LegalRequestRepository requests = new LegalRequestRepository();
    private final ClientService clientService = new ClientService(clients, requests);
    private final LawyerService lawyerService = new LawyerService(lawyers, requests);
    private final LegalRequestService requestService = new LegalRequestService(requests, clients, lawyers);

    @BeforeAll
    static void prepareSchema() throws Exception {
        originalUrl = System.getProperty("db.url");
        try (var connection = DatabaseManager.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + SCHEMA);
            String url = connection.getMetaData().getURL();
            System.setProperty("db.url", url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA);
        }
        try (var connection = DatabaseManager.getConnection(); var statement = connection.createStatement()) {
            statement.execute(Files.readString(Path.of("schema.sql")));
        }
    }

    @AfterAll
    static void cleanupSchema() throws Exception {
        if (originalUrl == null) System.clearProperty("db.url");
        else System.setProperty("db.url", originalUrl);
        try (var connection = DatabaseManager.getConnection(); var statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        }
    }

    @Test
    void persistsCrudRelationsWorkflowAndStatistics() {
        Client client = clientService.create("Тестовый Клиент", "+79001234567", "integration@mail.ru");
        Lawyer lawyer = lawyerService.create("Тестовый Юрист", "+79001234568", ServiceCategory.CONSULTATION, "TEST-001");
        LegalRequest request = requestService.create(client.getId(), "Проверка работы JDBC", "Консультация по договору", ServiceCategory.CONSULTATION,
                Priority.NORMAL, LocalDate.now().plusDays(1), new BigDecimal("1500.50"));
        requestService.update(request.getId(), "Изменённая тема обращения", "Уточнённое описание ситуации", Priority.HIGH);
        assertEquals("Изменённая тема обращения", requestService.findById(request.getId()).getSubject());
        requestService.assignLawyer(request.getId(), lawyer.getId());
        LegalRequest joined = requestService.findById(request.getId());
        assertEquals(client.getFullName(), joined.getClientName());
        assertEquals(lawyer.getFullName(), joined.getLawyerName());
        requestService.changeStatus(request.getId(), RequestStatus.IN_PROGRESS);
        requestService.close(request.getId(), "Договор проверен и согласован");
        assertEquals(RequestStatus.CLOSED, requestService.findById(request.getId()).getStatus());
        assertEquals("4", new StatisticsService(requests, clients, lawyers).collect().get("Закрыто"));
        assertThrows(BusinessException.class, () -> clientService.delete(client.getId()));
        assertThrows(ValidationException.class, () -> clientService.create("Другой Клиент", "+79001234569", "integration@mail.ru"));
        assertThrows(ValidationException.class, () -> lawyerService.create("Другой Юрист", "+79001234569", ServiceCategory.CONSULTATION, "TEST-001"));
        lawyerService.delete(lawyer.getId());
        assertNull(requestService.findById(request.getId()).getLawyerId());
    }

    @Test
    void newRequestAndUnreferencedPeopleCanBeUpdatedAndDeleted() {
        Client client = clientService.create("Временный Клиент", "+79001234567", "temporary@mail.ru");
        clientService.update(client.getId(), "Изменённый Клиент", "+79001234568", "updated@mail.ru");
        Lawyer lawyer = lawyerService.create("Временный Юрист", "+79001234567", ServiceCategory.CORPORATE, "TEMP-001");
        lawyerService.update(lawyer.getId(), "Изменённый Юрист", "+79001234568", ServiceCategory.FAMILY_LAW, "TEMP-002");
        assertEquals(ServiceCategory.FAMILY_LAW, lawyerService.findById(lawyer.getId()).getSpecialization());
        LegalRequest request = requestService.create(client.getId(), "Временное обращение", "Достаточно подробное описание", ServiceCategory.FAMILY_LAW,
                Priority.LOW, null, BigDecimal.ZERO);
        requestService.delete(request.getId());
        assertThrows(EntityNotFoundException.class, () -> requestService.findById(request.getId()));
        clientService.delete(client.getId());
        lawyerService.delete(lawyer.getId());
        assertThrows(EntityNotFoundException.class, () -> clientService.findById(client.getId()));
    }

    @Test
    void protectsSpecializationAndDeletionOfActiveLawyer() {
        Lawyer lawyer = lawyerService.findById(1);
        assertThrows(BusinessException.class, () -> lawyerService.delete(lawyer.getId()));
        assertThrows(BusinessException.class, () -> lawyerService.update(lawyer.getId(), lawyer.getFullName(), lawyer.getPhone(), ServiceCategory.FAMILY_LAW, lawyer.getLicenseNumber()));
        assertThrows(BusinessException.class, () -> clientService.delete(1));
    }
}
