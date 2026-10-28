package ru.mirea.legalservice.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.mirea.legalservice.model.*;
import java.nio.file.*;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ExporterTest {
    @TempDir Path directory;
    private LegalRequest request() {
        LegalRequest request = new LegalRequest(1, "Договор; \"аренды\"\nпроверка", "Описание обращения", ServiceCategory.CONTRACT_REVIEW,
                Priority.NORMAL, null, new BigDecimal("2500.50"));
        request.setId(42);
        request.setClientName("Иванов Иван");
        return request;
    }

    @Test
    void csvPreservesQuotesSeparatorsAndNewlines() throws Exception {
        Path path = directory.resolve("requests.csv");
        new CsvExporter().export(List.of(request()), path.toString());
        String text = Files.readString(path);
        assertTrue(text.startsWith("\ufeffID;"));
        assertTrue(text.contains("\"Договор; \"\"аренды\"\"\nпроверка\""));
        assertTrue(text.contains("2500.50"));
    }

    @Test
    void excelExportsOnlyProvidedRowsAndNumericMoney() throws Exception {
        Path path = directory.resolve("requests.xlsx");
        new ExcelExporter().export(List.of(request()), path.toString());
        try (var input = Files.newInputStream(path); var workbook = new XSSFWorkbook(input)) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(2, sheet.getPhysicalNumberOfRows());
            assertEquals(42, sheet.getRow(1).getCell(0).getNumericCellValue());
            assertEquals(2500.50, sheet.getRow(1).getCell(10).getNumericCellValue());
            assertEquals(request().getSubject(), sheet.getRow(1).getCell(3).getStringCellValue());
        }
    }
}
