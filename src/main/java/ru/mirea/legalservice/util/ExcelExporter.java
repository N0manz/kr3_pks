package ru.mirea.legalservice.util;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.mirea.legalservice.exception.AppException;
import ru.mirea.legalservice.model.LegalRequest;

import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Выгрузка обращений в файл .xlsx средствами Apache POI. */
public class ExcelExporter implements Exporter {

    private static final String[] HEADERS = {
            "ID", "Клиент", "Юрист", "Тема", "Вид услуги", "Приоритет",
            "Статус", "Дата регистрации", "Срок", "Дата закрытия", "Стоимость, руб."
    };

    @Override
    public void export(List<LegalRequest> requests, String fileName) {
        try (Workbook workbook = new XSSFWorkbook();
             FileOutputStream out = new FileOutputStream(fileName)) {

            Sheet sheet = workbook.createSheet("Обращения");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (LegalRequest request : requests) {
                Row row = sheet.createRow(rowIndex);
                row.createCell(0).setCellValue(request.getId());
                row.createCell(1).setCellValue(text(request.getClientName()));
                row.createCell(2).setCellValue(text(request.getLawyerName()));
                row.createCell(3).setCellValue(text(request.getSubject()));
                row.createCell(4).setCellValue(request.getCategory().getTitle());
                row.createCell(5).setCellValue(request.getPriority().getTitle());
                row.createCell(6).setCellValue(request.getStatus().getTitle());
                row.createCell(7).setCellValue(date(request.getCreatedAt()));
                row.createCell(8).setCellValue(date(request.getDeadline()));
                row.createCell(9).setCellValue(date(request.getClosedAt()));

                if (request.getFee() == null) {
                    row.createCell(10).setCellValue(0);
                } else {
                    row.createCell(10).setCellValue(request.getFee().doubleValue());
                }
                rowIndex++;
            }

            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
        } catch (IOException e) {
            throw new AppException("Не удалось записать файл " + fileName + ": " + e.getMessage(), e);
        }
    }

    @Override
    public String getFormatName() {
        return "Excel";
    }

    @Override
    public String getExtension() {
        return ".xlsx";
    }

    private String text(String value) {
        if (value == null) {
            return "";
        }
        return value;
    }

    private String date(LocalDate value) {
        if (value == null) {
            return "";
        }
        return value.toString();
    }
}
