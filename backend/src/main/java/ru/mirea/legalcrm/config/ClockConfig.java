package ru.mirea.legalcrm.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Единые часы приложения в часовом поясе офиса (по умолчанию Europe/Moscow).
 *
 * <p>«Сегодня» для сроков и просрочек считается одинаково на любом сервере,
 * а тесты могут подставить фиксированные часы.</p>
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(AppProperties properties) {
        return Clock.system(properties.zone());
    }
}
