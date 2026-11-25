package ru.mirea.legalcrm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Точка входа REST API CRM юридических услуг.
 *
 * <p>Класс только запускает Spring Boot. Бизнес-логика находится в service,
 * доступ к PostgreSQL — в repository, безопасность — в security и config.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class LegalCrmApplication {

    public static void main(String[] args) {
        SpringApplication.run(LegalCrmApplication.class, args);
    }
}
