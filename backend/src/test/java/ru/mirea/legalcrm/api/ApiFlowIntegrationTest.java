package ru.mirea.legalcrm.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.mirea.legalcrm.domain.Client;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.repository.ClientRepository;
import ru.mirea.legalcrm.repository.LawyerRepository;
import ru.mirea.legalcrm.repository.UserAccountRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сквозные проверки REST API на H2: аутентификация, роли, жизненный цикл обращения,
 * конфликт версий, архив, массовая операция, CSV и формат ошибок.
 * Каждый тест создаёт собственные данные, поэтому тесты не зависят от порядка.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiFlowIntegrationTest {
    private static final String PASSWORD = "Strong-Pass-2026!";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserAccountRepository users;
    @Autowired private ClientRepository clients;
    @Autowired private LawyerRepository lawyers;
    @Autowired private PasswordEncoder encoder;

    @Test
    void requestWithoutTokenGetsUnifiedJson401() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void viewerReadsButCannotWrite() throws Exception {
        String token = login(user(Set.of(Role.VIEWER), false));
        mvc.perform(get("/api/requests").header("Authorization", bearer(token))).andExpect(status().isOk());
        mvc.perform(post("/api/requests").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get("/api/admin/users").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void temporaryPasswordMustBeReplacedFirst() throws Exception {
        String token = login(user(Set.of(Role.MANAGER, Role.VIEWER), true));
        mvc.perform(get("/api/requests").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mvc.perform(post("/api/auth/change-initial-password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"newPassword\":\"Another-Pass-2027#\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/requests").header("Authorization", bearer(token))).andExpect(status().isOk());
    }

    @Test
    void accountIsLockedAfterFiveFailures() throws Exception {
        String email = user(Set.of(Role.VIEWER), false);
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("email", email, "password", "Wrong-Pass-0000!"))))
                    .andExpect(status().isUnauthorized());
        }
        // Даже верный пароль не принимается, пока действует блокировка
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isUnauthorized());
        assertThat(users.findByEmailIgnoreCase(email).orElseThrow().getLockedUntil()).isNotNull();
    }

    @Test
    void validationErrorsAreReportedByField() throws Exception {
        String token = login(user(Set.of(Role.MANAGER, Role.VIEWER), false));
        Map<String, Object> invalid = new LinkedHashMap<>();
        invalid.put("subject", "abc");
        invalid.put("description", "коротко");
        invalid.put("fee", -5);
        mvc.perform(post("/api/requests").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.validationErrors.subject").exists())
                .andExpect(jsonPath("$.validationErrors.clientId").exists())
                .andExpect(jsonPath("$.validationErrors.fee").exists());
    }

    @Test
    void fullLifecycleWithVersionConflictArchiveAndRestore() throws Exception {
        String token = login(user(Set.of(Role.MANAGER, Role.VIEWER), false));
        Client client = client();
        Lawyer lawyer = lawyer(ServiceCategory.LITIGATION);

        JsonNode created = send(post("/api/requests"), token, createBody(client.getId(), lawyer.getId(), "LITIGATION"), 201);
        String id = created.get("id").asText();
        assertThat(created.get("status").asText()).isEqualTo("ASSIGNED");
        assertThat(created.get("number").asText()).startsWith("LR-");
        long version = created.get("version").asLong();

        // Изменение с устаревшей версией → 409
        Map<String, Object> stale = updateBody(created, "IN_PROGRESS", null);
        stale.put("version", version + 7);
        mvc.perform(put("/api/requests/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body(stale)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        JsonNode inProgress = send(put("/api/requests/" + id), token, updateBody(created, "IN_PROGRESS", null), 200);
        assertThat(inProgress.get("status").asText()).isEqualTo("IN_PROGRESS");

        // Закрытие без результата нарушает бизнес-правило
        mvc.perform(put("/api/requests/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body(updateBody(inProgress, "CLOSED", null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));

        // В работе — архивировать нельзя
        mvc.perform(delete("/api/requests/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isConflict());

        JsonNode closed = send(put("/api/requests/" + id), token,
                updateBody(inProgress, "CLOSED", "Иск удовлетворён, задолженность взыскана."), 200);
        assertThat(closed.get("status").asText()).isEqualTo("CLOSED");
        assertThat(closed.get("riskLevel").asText()).isEqualTo("NOT_APPLICABLE");
        assertThat(closed.get("closedAt").asText()).isNotBlank();

        JsonNode archived = send(delete("/api/requests/" + id), token, null, 200);
        assertThat(archived.get("archived").asBoolean()).isTrue();

        // По умолчанию список показывает только активные записи
        JsonNode activeList = send(get("/api/requests?q=" + client.getEmail()), token, null, 200);
        assertThat(activeList.get("totalElements").asLong()).isZero();
        JsonNode allList = send(get("/api/requests?archived=all&q=" + client.getEmail()), token, null, 200);
        assertThat(allList.get("totalElements").asLong()).isEqualTo(1);

        JsonNode restored = send(post("/api/requests/" + id + "/restore"), token, null, 200);
        assertThat(restored.get("archived").asBoolean()).isFalse();
    }

    @Test
    void bulkOperationReportsFailuresPerRecord() throws Exception {
        String token = login(user(Set.of(Role.MANAGER, Role.VIEWER), false));
        Client client = client();
        Lawyer lawyer = lawyer(ServiceCategory.CORPORATE);
        String fresh = send(post("/api/requests"), token, createBody(client.getId(), null, "CORPORATE"), 201)
                .get("id").asText();
        String assigned = send(post("/api/requests"), token, createBody(client.getId(), lawyer.getId(), "CORPORATE"), 201)
                .get("id").asText();
        String missing = UUID.randomUUID().toString();

        JsonNode result = send(post("/api/requests/bulk"), token,
                Map.of("ids", List.of(fresh, assigned, missing), "action", "ARCHIVE"), 200);
        assertThat(result.get("requested").asInt()).isEqualTo(3);
        assertThat(result.get("succeeded").asInt()).isEqualTo(1);
        assertThat(result.get("failures")).hasSize(2);

        JsonNode tagged = send(post("/api/requests/bulk"), token,
                Map.of("ids", List.of(assigned), "action", "ADD_TAG", "tag", "Срочно"), 200);
        assertThat(tagged.get("succeeded").asInt()).isEqualTo(1);
        JsonNode filtered = send(get("/api/requests?tag=срочно&q=" + client.getEmail()), token, null, 200);
        assertThat(filtered.get("totalElements").asLong()).isEqualTo(1);
    }

    @Test
    void lawyerLimitAndSpecializationAreEnforced() throws Exception {
        String token = login(user(Set.of(Role.MANAGER, Role.VIEWER), false));
        Client client = client();
        Lawyer lawyer = lawyer(ServiceCategory.REAL_ESTATE);
        for (int i = 0; i < 5; i++) {
            send(post("/api/requests"), token, createBody(client.getId(), lawyer.getId(), "REAL_ESTATE"), 201);
        }
        mvc.perform(post("/api/requests").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(createBody(client.getId(), lawyer.getId(), "REAL_ESTATE"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("лимит")));
        mvc.perform(post("/api/requests").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(createBody(client.getId(), lawyer.getId(), "FAMILY_LAW"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("специализируется")));
    }

    @Test
    void csvPreviewCountsRowsAndApplyCreatesOnlyValidOnes() throws Exception {
        String token = login(user(Set.of(Role.MANAGER, Role.VIEWER), false));
        Client client = client();
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String csv = String.join("\n",
                "number;subject;description;clientEmail;lawyerLicense;category;priority;status;deadline;fee;paid;tags;resolution",
                "IMP-" + suffix + "-1;Консультация по аренде;Клиент уточняет порядок расторжения договора аренды.;"
                        + client.getEmail() + ";;CONSULTATION;NORMAL;NEW;;3000;нет;аренда|импорт;",
                "IMP-" + suffix + "-2;Коротко;мало;unknown@nowhere.ru;;CONSULTATION;NORMAL;NEW;;-1;нет;;",
                "IMP-" + suffix + "-3;Проверка устава общества;Требуется проверить устав перед продажей доли.;"
                        + client.getEmail() + ";;Корпоративное право;Высокий;;" + LocalDate.now().plusDays(10)
                        + ";25 000,00;да;;");
        MockMultipartFile file = new MockMultipartFile("file", "import.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        MvcResult preview = mvc.perform(multipart("/api/requests/import/preview").file(file)
                        .param("mode", "CREATE_ONLY").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode p = json.readTree(preview.getResponse().getContentAsByteArray());
        assertThat(p.get("totalRows").asInt()).isEqualTo(3);
        assertThat(p.get("validRows").asInt()).isEqualTo(2);
        assertThat(p.get("invalidRows").asInt()).isEqualTo(1);

        MvcResult apply = mvc.perform(multipart("/api/requests/import/apply").file(file)
                        .param("mode", "CREATE_ONLY").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode a = json.readTree(apply.getResponse().getContentAsByteArray());
        assertThat(a.get("created").asInt()).isEqualTo(2);
        assertThat(a.get("skipped").asInt()).isEqualTo(1);

        // Повторный импорт в режиме «только новые» не создаёт дубликаты
        MvcResult again = mvc.perform(multipart("/api/requests/import/preview").file(file)
                        .param("mode", "CREATE_ONLY").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(again.getResponse().getContentAsByteArray()).get("validRows").asInt()).isZero();

        MvcResult export = mvc.perform(get("/api/requests/export").param("q", "IMP-" + suffix)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        String exported = export.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(exported).contains("IMP-" + suffix + "-1").contains("IMP-" + suffix + "-3")
                .doesNotContain("IMP-" + suffix + "-2");
    }

    // ---------------------------------------------------------------- helpers

    private String user(Set<Role> roles, boolean temporaryPassword) {
        String email = "user-" + UUID.randomUUID().toString().substring(0, 8) + "@legal.test";
        UserAccount account = new UserAccount(UUID.randomUUID(), email, "Тестовый пользователь",
                encoder.encode(PASSWORD), roles);
        account.setPasswordChangeRequired(temporaryPassword);
        users.save(account);
        return email;
    }

    private Client client() {
        String email = "client-" + UUID.randomUUID().toString().substring(0, 8) + "@mail.test";
        return clients.save(new Client(UUID.randomUUID(), "Клиент Тестовый", "+7 (900) 123-45-67", email,
                LocalDate.now()));
    }

    private Lawyer lawyer(ServiceCategory specialization) {
        return lawyers.save(new Lawyer(UUID.randomUUID(), "Юрист Тестовый", "+7 (900) 765-43-21", specialization,
                "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()));
    }

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray()).get("accessToken").asText();
    }

    private static Map<String, Object> createBody(UUID clientId, UUID lawyerId, String category) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subject", "Тестовое обращение по делу");
        body.put("description", "Подробное описание ситуации клиента для теста.");
        body.put("clientId", clientId.toString());
        if (lawyerId != null) body.put("lawyerId", lawyerId.toString());
        body.put("category", category);
        body.put("priority", "NORMAL");
        body.put("deadline", LocalDate.now().plusDays(20).toString());
        body.put("fee", 15000);
        body.put("paid", false);
        body.put("tags", List.of("тест"));
        return body;
    }

    private static Map<String, Object> updateBody(JsonNode current, String status, String resolution) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("number", current.get("number").asText());
        body.put("subject", current.get("subject").asText());
        body.put("description", current.get("description").asText());
        body.put("clientId", current.get("client").get("id").asText());
        if (current.hasNonNull("lawyer")) body.put("lawyerId", current.get("lawyer").get("id").asText());
        body.put("category", current.get("category").asText());
        body.put("priority", current.get("priority").asText());
        body.put("status", status);
        body.put("deadline", current.get("deadline").asText());
        body.put("fee", current.get("fee").decimalValue());
        body.put("paid", current.get("paid").asBoolean());
        body.put("tags", List.of("тест"));
        if (resolution != null) body.put("resolution", resolution);
        body.put("version", current.get("version").asLong());
        return body;
    }

    private JsonNode send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                          String token, Object payload, int expectedStatus) throws Exception {
        request.header("Authorization", bearer(token));
        if (payload != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body(payload));
        }
        MvcResult result = mvc.perform(request).andReturn();
        assertThat(result.getResponse().getStatus())
                .as(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo(expectedStatus);
        byte[] content = result.getResponse().getContentAsByteArray();
        return content.length == 0 ? null : json.readTree(content);
    }

    private String body(Object value) throws Exception {
        return json.writeValueAsString(value);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
