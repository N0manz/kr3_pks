package ru.mirea.legalcrm.dto;

import java.util.List;

/** Контракты проверки и применения CSV-импорта. */
public final class ImportDtos {
    private ImportDtos() {
    }

    /** CREATE_ONLY — только новые записи; UPSERT_BY_NUMBER — обновление по номеру обращения. */
    public enum ImportMode { CREATE_ONLY, UPSERT_BY_NUMBER }

    public record RowIssue(long row, String field, String message) {
    }

    public record ImportPreview(
            ImportMode mode,
            int totalRows,
            int validRows,
            int invalidRows,
            int toCreate,
            int toUpdate,
            List<RowIssue> issues) {
    }

    public record ImportResult(
            ImportMode mode,
            int totalRows,
            int created,
            int updated,
            int skipped,
            List<RowIssue> issues) {
    }
}
