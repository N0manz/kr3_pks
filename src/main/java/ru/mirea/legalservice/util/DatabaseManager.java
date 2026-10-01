package ru.mirea.legalservice.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Единственная точка получения JDBC-соединения.
 * Параметры читаются из classpath-ресурса db.properties, при его отсутствии
 * берутся значения по умолчанию.
 */
public final class DatabaseManager {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/legal_requests";
    private static final String DEFAULT_USER = "postgres";
    private static final String DEFAULT_PASSWORD = "postgres";

    private static final String url;
    private static final String user;
    private static final String password;

    static {
        Properties props = new Properties();
        try (var in = DatabaseManager.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (Exception e) {
            System.err.println("Не удалось прочитать db.properties, используются значения по умолчанию");
        }
        url = props.getProperty("db.url", DEFAULT_URL);
        user = props.getProperty("db.user", DEFAULT_USER);
        password = props.getProperty("db.password", DEFAULT_PASSWORD);
    }

    private DatabaseManager() {
    }

    /**
     * Соединение отдаётся вызывающему коду и закрывается им же
     * (try-with-resources в репозитории).
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /** Проверка доступности БД при старте приложения. */
    public static void checkConnection() throws SQLException {
        try (Connection connection = getConnection()) {
            var meta = connection.getMetaData();
            System.out.printf("БД: %s %s (%s)%n",
                    meta.getDatabaseProductName(),
                    meta.getDatabaseProductVersion(),
                    url);
        }
    }
}
