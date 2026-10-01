package ru.mirea.legalservice.util;

import ru.mirea.legalservice.exception.DatabaseException;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Пункт меню "Вывести таблицы базы данных": список таблиц, их колонки и число строк. */
public final class DatabaseViewer {

    private DatabaseViewer() {
    }

    public static void printTables() {
        try (Connection connection = DatabaseManager.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            List<String> tables = new ArrayList<>();

            try (ResultSet rs = meta.getTables(null, "public", "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    tables.add(rs.getString("TABLE_NAME"));
                }
            }

            if (tables.isEmpty()) {
                System.out.println("Таблицы не найдены. Выполните schema.sql.");
                return;
            }

            for (String table : tables) {
                System.out.println("\nТаблица: " + table);
                printColumns(meta, table);
                System.out.println("Строк: " + countRows(connection, table));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось прочитать структуру БД: " + e.getMessage(), e);
        }
    }

    private static void printColumns(DatabaseMetaData meta, String table) throws SQLException {
        try (ResultSet rs = meta.getColumns(null, "public", table, "%")) {
            while (rs.next()) {
                System.out.printf("   %-18s %-14s nullable=%s%n",
                        rs.getString("COLUMN_NAME"),
                        rs.getString("TYPE_NAME"),
                        rs.getString("IS_NULLABLE"));
            }
        }
    }

    /**
     * Имя таблицы приходит из метаданных БД, а не от пользователя,
     * поэтому подстановка в текст запроса здесь безопасна: параметром имя таблицы задать нельзя.
     */
    private static int countRows(Connection connection, String table) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + table;
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
            return 0;
        }
    }
}
