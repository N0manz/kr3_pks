package ru.mirea.legalcrm.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.legalcrm.config.AppProperties;
import ru.mirea.legalcrm.domain.Client;
import ru.mirea.legalcrm.domain.Lawyer;
import ru.mirea.legalcrm.domain.LegalRequest;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.dto.ImportDtos.ImportMode;
import ru.mirea.legalcrm.dto.ImportDtos.ImportPreview;
import ru.mirea.legalcrm.dto.ImportDtos.ImportResult;
import ru.mirea.legalcrm.dto.ImportDtos.RowIssue;
import ru.mirea.legalcrm.dto.RequestDtos.RequestCreate;
import ru.mirea.legalcrm.dto.RequestDtos.RequestUpdate;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.error.BusinessRuleException;
import ru.mirea.legalcrm.error.ConflictException;
import ru.mirea.legalcrm.filter.RequestFilter;
import ru.mirea.legalcrm.filter.RequestQueryParser;
import ru.mirea.legalcrm.filter.RequestSpecifications;
import ru.mirea.legalcrm.repository.ClientRepository;
import ru.mirea.legalcrm.repository.LawyerRepository;
import ru.mirea.legalcrm.repository.LegalRequestRepository;
import ru.mirea.legalcrm.security.CurrentUserService;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * CSV-импорт и экспорт обращений.
 *
 * <p>Импорт выполняется в два запроса: {@code preview} проверяет файл и ничего не пишет,
 * {@code apply} повторно проверяет файл и сохраняет корректные строки. Каждая строка сохраняется
 * в своей транзакции, поэтому ошибка одной строки не отменяет остальные. Бизнес-правила те же,
 * что у REST API: проверки вызываются из {@link LegalRequestService}.</p>
 *
 * <p>Экспорт учитывает текущий фильтр, пишет UTF-8 с BOM и разделитель «;» (удобно для Excel)
 * и экранирует значения, которые Excel принял бы за формулу.</p>
 */
@Service
public class CsvRequestService {
    static final String[] REQUIRED_HEADERS = {
            "number", "subject", "description", "clientEmail", "lawyerLicense", "category",
            "priority", "status", "deadline", "fee", "paid", "tags", "resolution"
    };
    private static final String[] EXPORT_HEADERS = {
            "number", "subject", "description", "clientEmail", "lawyerLicense", "category",
            "priority", "status", "deadline", "fee", "paid", "tags", "resolution",
            "clientName", "lawyerName", "riskLevel", "createdAt", "closedAt", "archived"
    };
    private static final DateTimeFormatter RU_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LegalRequestRepository requests;
    private final ClientRepository clients;
    private final LawyerRepository lawyers;
    private final LegalRequestService requestService;
    private final CurrentUserService currentUser;
    private final Validator validator;
    private final AppProperties properties;
    private final AuditService audit;
    private final TransactionTemplate readTx;
    private final TransactionTemplate rowTx;

    public CsvRequestService(LegalRequestRepository requests, ClientRepository clients, LawyerRepository lawyers,
                             LegalRequestService requestService, CurrentUserService currentUser, Validator validator,
                             AppProperties properties, AuditService audit, PlatformTransactionManager txManager) {
        this.requests = requests;
        this.clients = clients;
        this.lawyers = lawyers;
        this.requestService = requestService;
        this.currentUser = currentUser;
        this.validator = validator;
        this.properties = properties;
        this.audit = audit;
        this.readTx = new TransactionTemplate(txManager);
        this.readTx.setReadOnly(true);
        this.rowTx = new TransactionTemplate(txManager);
        this.rowTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // ===================== Импорт =====================

    public ImportPreview preview(MultipartFile file, ImportMode mode) {
        ImportMode effective = mode == null ? ImportMode.CREATE_ONLY : mode;
        ParsedFile parsed = readTx.execute(status -> parse(file, effective));
        int toCreate = (int) parsed.rows().stream().filter(row -> row.existingId() == null).count();
        return new ImportPreview(effective, parsed.totalRows(), parsed.rows().size(), parsed.invalidRows(),
                toCreate, parsed.rows().size() - toCreate, parsed.issues());
    }

    public ImportResult apply(MultipartFile file, ImportMode mode) {
        ImportMode effective = mode == null ? ImportMode.CREATE_ONLY : mode;
        ParsedFile parsed = readTx.execute(status -> parse(file, effective));
        List<RowIssue> issues = new ArrayList<>(parsed.issues());
        int created = 0;
        int updated = 0;
        for (ParsedRow row : parsed.rows()) {
            try {
                boolean isCreate = Boolean.TRUE.equals(rowTx.execute(status -> applyRow(row)));
                if (isCreate) created++; else updated++;
            } catch (BusinessRuleException | ConflictException | BadRequestException ex) {
                issues.add(new RowIssue(row.rowNumber(), "row", ex.getMessage()));
            } catch (RuntimeException ex) {
                issues.add(new RowIssue(row.rowNumber(), "row", "Строку не удалось сохранить: данные конфликтуют с базой"));
            }
        }
        int skipped = parsed.totalRows() - created - updated;
        audit.record("REQUEST_CSV_IMPORTED", "LEGAL_REQUEST", null,
                "Импорт CSV: создано " + created + ", обновлено " + updated + ", пропущено " + skipped,
                Map.of("mode", effective.name(), "created", created, "updated", updated, "skipped", skipped,
                        "file", safeFileName(file)));
        issues.sort((a, b) -> Long.compare(a.row(), b.row()));
        return new ImportResult(effective, parsed.totalRows(), created, updated, skipped, List.copyOf(issues));
    }

    /** @return true — запись создана, false — обновлена. */
    private boolean applyRow(ParsedRow row) {
        var actor = currentUser.requireEntity();
        if (row.existingId() == null) {
            requestService.createInternal(row.create(), actor);
            return true;
        }
        LegalRequest existing = requestService.require(row.existingId());
        requestService.updateInternal(existing, row.update(), actor);
        return false;
    }

    private ParsedFile parse(MultipartFile file, ImportMode mode) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Выберите непустой CSV-файл");
        }
        String content = decode(file);
        char delimiter = detectDelimiter(content);
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(delimiter)
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setIgnoreSurroundingSpaces(true)
                .setTrim(true)
                .get();

        List<ParsedRow> rows = new ArrayList<>();
        List<RowIssue> issues = new ArrayList<>();
        Set<String> numbersInFile = new LinkedHashSet<>();
        Map<String, Optional<Client>> clientCache = new HashMap<>();
        Map<String, Optional<Lawyer>> lawyerCache = new HashMap<>();
        int total = 0;
        int invalid = 0;

        try (CSVParser csv = CSVParser.parse(new StringReader(content), format)) {
            validateHeaders(csv.getHeaderMap());
            for (CSVRecord record : csv) {
                total++;
                if (total > properties.importLimits().maxRows()) {
                    throw new BadRequestException("Файл содержит больше " + properties.importLimits().maxRows() + " строк");
                }
                long line = record.getRecordNumber() + 1; // строка 1 — заголовок
                List<RowIssue> rowIssues = new ArrayList<>();
                ParsedRow row = parseRow(record, line, mode, numbersInFile, clientCache, lawyerCache, rowIssues);
                if (row != null && rowIssues.isEmpty()) {
                    rows.add(row);
                } else {
                    invalid++;
                    issues.addAll(rowIssues);
                }
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException ex) {
            throw new BadRequestException("Не удалось разобрать CSV: проверьте заголовок и кавычки");
        }
        return new ParsedFile(total, invalid, List.copyOf(rows), List.copyOf(issues));
    }

    private ParsedRow parseRow(CSVRecord record, long line, ImportMode mode, Set<String> numbersInFile,
                               Map<String, Optional<Client>> clientCache, Map<String, Optional<Lawyer>> lawyerCache,
                               List<RowIssue> issues) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String header : REQUIRED_HEADERS) {
            values.put(header, value(record, header));
        }

        String number = values.get("number");
        if (number != null && !numbersInFile.add(number.toLowerCase(Locale.ROOT))) {
            issues.add(new RowIssue(line, "number", "Номер " + number + " повторяется в файле"));
            return null;
        }
        if (mode == ImportMode.UPSERT_BY_NUMBER && number == null) {
            issues.add(new RowIssue(line, "number", "В режиме обновления номер обращения обязателен"));
            return null;
        }

        UUID clientId = null;
        String clientEmail = values.get("clientEmail");
        if (clientEmail == null) {
            issues.add(new RowIssue(line, "clientEmail", "Укажите email клиента"));
        } else {
            Optional<Client> client = clientCache.computeIfAbsent(clientEmail.toLowerCase(Locale.ROOT),
                    clients::findByEmailIgnoreCase);
            if (client.isEmpty()) {
                issues.add(new RowIssue(line, "clientEmail", "Клиент с email " + clientEmail + " не найден"));
            } else {
                clientId = client.get().getId();
            }
        }

        UUID lawyerId = null;
        String license = values.get("lawyerLicense");
        if (license != null) {
            Optional<Lawyer> lawyer = lawyerCache.computeIfAbsent(license.toUpperCase(Locale.ROOT),
                    lawyers::findByLicenseNumberIgnoreCase);
            if (lawyer.isEmpty()) {
                issues.add(new RowIssue(line, "lawyerLicense", "Юрист с удостоверением " + license + " не найден"));
            } else {
                lawyerId = lawyer.get().getId();
            }
        }

        ServiceCategory category = parseOrIssue(values.get("category"), "category", line, issues, true,
                CsvRequestService::category);
        Priority priority = values.get("priority") == null ? Priority.NORMAL
                : parseOrIssue(values.get("priority"), "priority", line, issues, true, CsvRequestService::priority);
        RequestStatus status = values.get("status") == null ? null
                : parseOrIssue(values.get("status"), "status", line, issues, true, CsvRequestService::status);
        LocalDate deadline = parseOrIssue(values.get("deadline"), "deadline", line, issues, false,
                CsvRequestService::parseDate);
        BigDecimal fee = values.get("fee") == null ? BigDecimal.ZERO
                : parseOrIssue(values.get("fee"), "fee", line, issues, true, CsvRequestService::parseMoney);
        Boolean paid = values.get("paid") == null ? Boolean.FALSE
                : parseOrIssue(values.get("paid"), "paid", line, issues, true,
                        value -> RequestQueryParser.yesNo(value.toLowerCase(Locale.ROOT), "paid"));
        Set<String> tags = parseTags(values.get("tags"));

        if (!issues.isEmpty()) {
            return null;
        }

        Optional<LegalRequest> existing = number == null ? Optional.empty() : requests.findByNumberIgnoreCase(number);
        if (existing.isPresent() && mode == ImportMode.CREATE_ONLY) {
            issues.add(new RowIssue(line, "number", "Обращение " + number + " уже существует (режим «только новые»)"));
            return null;
        }

        try {
            if (existing.isEmpty()) {
                if (status != null && status != RequestStatus.NEW && status != RequestStatus.ASSIGNED) {
                    throw new BusinessRuleException("Новое обращение создаётся в статусе «Новое» или «Назначено юристу», "
                            + "а не «" + status.title() + "»");
                }
                if (status == RequestStatus.ASSIGNED && lawyerId == null) {
                    throw new BusinessRuleException("Для статуса «Назначено юристу» укажите lawyerLicense");
                }
                RequestCreate create = new RequestCreate(number, values.get("subject"), values.get("description"),
                        clientId, lawyerId, category, priority, deadline, fee, paid, tags);
                if (!validate(create, line, issues)) {
                    return null;
                }
                requestService.validateCreate(create);
                return new ParsedRow(line, null, create, null);
            }
            LegalRequest current = existing.get();
            RequestUpdate update = new RequestUpdate(current.getNumber(), values.get("subject"),
                    values.get("description"), clientId, lawyerId, category, priority,
                    status == null ? current.getStatus() : status, deadline, fee, paid, tags,
                    values.get("resolution"), current.getVersion());
            if (!validate(update, line, issues)) {
                return null;
            }
            requestService.validateUpdate(current.getId(), update);
            return new ParsedRow(line, current.getId(), null, update);
        } catch (BusinessRuleException | ConflictException | BadRequestException ex) {
            issues.add(new RowIssue(line, "row", ex.getMessage()));
            return null;
        }
    }

    private <T> boolean validate(T command, long line, List<RowIssue> issues) {
        Set<ConstraintViolation<T>> violations = validator.validate(command);
        for (ConstraintViolation<T> violation : violations) {
            issues.add(new RowIssue(line, violation.getPropertyPath().toString(), violation.getMessage()));
        }
        return violations.isEmpty();
    }

    // ===================== Экспорт =====================

    /** Потоковая выгрузка страницами по 500 записей: весь набор в память не загружается. */
    public void export(RequestFilter filter, OutputStream output) throws IOException {
        output.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}); // UTF-8 BOM для Excel
        Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
        CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder()
                .setDelimiter(';').setHeader(EXPORT_HEADERS).get());
        int[] exported = {0};
        int page = 0;
        boolean last;
        do {
            int current = page;
            last = Boolean.TRUE.equals(readTx.execute(status -> {
                Page<LegalRequest> result = requests.findAll(RequestSpecifications.from(filter),
                        PageRequest.of(current, 500, Sort.by("number").ascending()));
                for (LegalRequest r : result.getContent()) {
                    try {
                        printer.printRecord(
                                safe(r.getNumber()), safe(r.getSubject()), safe(r.getDescription()),
                                safe(r.getClient().getEmail()),
                                r.getLawyer() == null ? "" : safe(r.getLawyer().getLicenseNumber()),
                                r.getCategory().name(), r.getPriority().name(), r.getStatus().name(),
                                r.getDeadline() == null ? "" : r.getDeadline().toString(),
                                r.getFee().toPlainString(), r.isPaid() ? "да" : "нет",
                                safe(String.join("|", r.getTags().stream().sorted().toList())),
                                safe(r.getResolution()),
                                safe(r.getClient().getFullName()),
                                r.getLawyer() == null ? "" : safe(r.getLawyer().getFullName()),
                                r.getRiskLevel().name(), r.getCreatedAt().toString(),
                                r.getClosedAt() == null ? "" : r.getClosedAt().toString(),
                                r.isArchived() ? "да" : "нет");
                        exported[0]++;
                    } catch (IOException ex) {
                        throw new IllegalStateException(ex);
                    }
                }
                return result.isLast();
            }));
            page++;
        } while (!last);
        printer.flush();
        audit.record("REQUEST_CSV_EXPORTED", "LEGAL_REQUEST", null, "Экспорт CSV: " + exported[0] + " обращений",
                Map.of("rows", exported[0]));
    }

    // ===================== Разбор значений =====================

    private static String decode(MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Не удалось прочитать файл");
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ex) {
            // Excel в русской Windows сохраняет CSV в кодировке windows-1251.
            text = new String(bytes, Charset.forName("windows-1251"));
        }
        return text.startsWith("﻿") ? text.substring(1) : text;
    }

    private static char detectDelimiter(String content) {
        int end = content.indexOf('\n');
        String header = end < 0 ? content : content.substring(0, end);
        long semicolons = header.chars().filter(ch -> ch == ';').count();
        long commas = header.chars().filter(ch -> ch == ',').count();
        return semicolons >= commas ? ';' : ',';
    }

    private static void validateHeaders(Map<String, Integer> actual) {
        List<String> missing = Arrays.stream(REQUIRED_HEADERS).filter(header -> !actual.containsKey(header)).toList();
        if (!missing.isEmpty()) {
            throw new BadRequestException("В заголовке CSV нет колонок: " + String.join(", ", missing));
        }
    }

    private static String value(CSVRecord record, String header) {
        if (!record.isMapped(header) || !record.isSet(header)) {
            return null;
        }
        String value = record.get(header);
        if (value == null) {
            return null;
        }
        value = value.trim();
        // Экспорт экранирует формулы апострофом — при обратном импорте он снимается.
        if (value.length() > 1 && value.charAt(0) == '\'' && "=+-@".indexOf(value.charAt(1)) >= 0) {
            value = value.substring(1);
        }
        return value.isEmpty() ? null : value;
    }

    private interface ValueParser<T> {
        T parse(String value);
    }

    private static <T> T parseOrIssue(String value, String field, long line, List<RowIssue> issues,
                                      boolean required, ValueParser<T> parser) {
        if (value == null) {
            if (required) {
                issues.add(new RowIssue(line, field, "Поле обязательно"));
            }
            return null;
        }
        try {
            return parser.parse(value);
        } catch (RuntimeException ex) {
            issues.add(new RowIssue(line, field, ex.getMessage() == null ? "Некорректное значение" : ex.getMessage()));
            return null;
        }
    }

    static ServiceCategory category(String value) {
        for (ServiceCategory item : ServiceCategory.values()) {
            if (item.name().equalsIgnoreCase(value) || item.title().equalsIgnoreCase(value)) return item;
        }
        return RequestQueryParser.category(value.toLowerCase(Locale.ROOT).replace(' ', '_'));
    }

    static Priority priority(String value) {
        for (Priority item : Priority.values()) {
            if (item.name().equalsIgnoreCase(value) || item.title().equalsIgnoreCase(value)) return item;
        }
        return RequestQueryParser.priority(value.toLowerCase(Locale.ROOT));
    }

    static RequestStatus status(String value) {
        for (RequestStatus item : RequestStatus.values()) {
            if (item.name().equalsIgnoreCase(value) || item.title().equalsIgnoreCase(value)) return item;
        }
        return RequestQueryParser.status(value.toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_'));
    }

    static LocalDate parseDate(String value) {
        try {
            return value.contains(".") ? LocalDate.parse(value, RU_DATE) : LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Дата должна быть в формате ГГГГ-ММ-ДД или ДД.ММ.ГГГГ");
        }
    }

    static BigDecimal parseMoney(String value) {
        String normalized = value.replace(" ", "").replace(" ", "").replace(',', '.');
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Стоимость должна быть числом, например 15000.00");
        }
    }

    static Set<String> parseTags(String value) {
        if (value == null) {
            return Set.of();
        }
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        Arrays.stream(value.split("[|,]")).map(String::trim).filter(tag -> !tag.isEmpty()).forEach(tags::add);
        return tags;
    }

    /** Защита от CSV/Formula injection: Excel не исполнит значение, начинающееся с апострофа. */
    static String safe(String value) {
        if (value == null) {
            return "";
        }
        if (!value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
            return "'" + value;
        }
        return value;
    }

    private static String safeFileName(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null) {
            return "";
        }
        name = name.replaceAll("[^\\p{L}\\p{N}._ -]", "_");
        return name.length() > 100 ? name.substring(0, 100) : name;
    }

    private record ParsedRow(long rowNumber, UUID existingId, RequestCreate create, RequestUpdate update) {
    }

    private record ParsedFile(int totalRows, int invalidRows, List<ParsedRow> rows, List<RowIssue> issues) {
    }
}
