package ru.mirea.legalservice.util;

import ru.mirea.legalservice.exception.AppException;
import ru.mirea.legalservice.model.LegalRequest;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Выгрузка в CSV с разделителем ";" — такой файл Excel открывает без импорта. */
public class CsvExporter implements Exporter {

    private static final String SEPARATOR = ";";

    @Override
    public void export(List<LegalRequest> requests, String fileName) {
        Path path = Path.of(fileName);
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {

            // BOM, иначе Excel показывает кириллицу как набор символов
            writer.write('\ufeff');
            writer.write(header());
            writer.newLine();

            for (LegalRequest request : requests) {
                writer.write(toRow(request));
                writer.newLine();
            }
        } catch (IOException e) {
            throw new AppException("Не удалось записать файл " + fileName + ": " + e.getMessage(), e);
        }
    }

    @Override
    public String getFormatName() {
        return "CSV";
    }

    @Override
    public String getExtension() {
        return ".csv";
    }

    private String header() {
        return String.join(SEPARATOR,
                "ID", "Клиент", "Юрист", "Тема", "Вид услуги", "Приоритет",
                "Статус", "Дата регистрации", "Срок", "Дата закрытия", "Стоимость");
    }

    private String toRow(LegalRequest request) {
        StringBuilder row = new StringBuilder();
        row.append(request.getId()).append(SEPARATOR);
        row.append(escape(request.getClientName())).append(SEPARATOR);
        row.append(escape(request.getLawyerName())).append(SEPARATOR);
        row.append(escape(request.getSubject())).append(SEPARATOR);
        row.append(request.getCategory().getTitle()).append(SEPARATOR);
        row.append(request.getPriority().getTitle()).append(SEPARATOR);
        row.append(request.getStatus().getTitle()).append(SEPARATOR);
        row.append(text(request.getCreatedAt())).append(SEPARATOR);
        row.append(text(request.getDeadline())).append(SEPARATOR);
        row.append(text(request.getClosedAt())).append(SEPARATOR);
        row.append(text(request.getFee()));
        return row.toString();
    }

    /** Разделитель внутри значения ломает структуру файла, поэтому заменяется. */
    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace(SEPARATOR, ",").replace("\n", " ");
    }

    private String text(Object value) {
        if (value == null) {
            return "";
        }
        return value.toString();
    }
}
