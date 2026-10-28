package ru.mirea.legalservice.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Читает настройки JDBC из properties, окружения или параметров JVM. */
public final class DatabaseManager {
    private static final Logger LOG = LoggerFactory.getLogger(DatabaseManager.class);
    private static final Properties SETTINGS = loadSettings();
    private DatabaseManager() { }

    private static Properties loadSettings() {
        Properties properties = new Properties();
        try (var input = DatabaseManager.class.getResourceAsStream("/db.properties")) {
            if (input != null) properties.load(input);
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Не удалось прочитать db.properties", error);
        }
        return properties;
    }

    private static String setting(String key, String environment, String fallback) {
        return System.getProperty(key, System.getenv().getOrDefault(environment, SETTINGS.getProperty(key, fallback)));
    }

    public static Connection getConnection() throws SQLException {
        Properties properties = new Properties();
        properties.setProperty("user", setting("db.user", "LEGAL_DB_USER", "postgres"));
        properties.setProperty("password", setting("db.password", "LEGAL_DB_PASSWORD", ""));
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "15");
        String url = setting("db.url", "LEGAL_DB_URL", "jdbc:postgresql://localhost:5432/legal_requests");
        return DriverManager.getConnection(url, properties);
    }

    public static void checkConnection() throws SQLException {
        try (Connection connection = getConnection()) {
            LOG.info("Подключение к {} установлено", connection.getMetaData().getDatabaseProductName());
        }
    }
}
