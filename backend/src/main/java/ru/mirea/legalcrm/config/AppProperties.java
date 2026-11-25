package ru.mirea.legalcrm.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

/**
 * Типобезопасные настройки приложения из блока {@code app} в application.yml.
 *
 * <p>Значения приходят из переменных окружения (.env → docker-compose → Spring).
 * {@link Validated} останавливает запуск, если обязательный параметр не задан.</p>
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotNull ZoneId zone,
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Bootstrap bootstrap,
        @Valid @NotNull Cors cors,
        boolean cookieSecure,
        boolean permanentDeleteEnabled,
        @Valid @NotNull ImportLimits importLimits,
        @Valid @NotNull Login login) {

    /** Подпись JWT и сроки жизни токенов. */
    public record Jwt(
            @NotBlank String secretBase64,
            @NotBlank String issuer,
            @Min(1) long accessMinutes,
            @Min(1) long refreshDays) {
    }

    /** Первый администратор: создаётся только в пустой таблице пользователей. */
    public record Bootstrap(String email, String name, String password) {
    }

    /** Белый список origin для браузерных клиентов. */
    public record Cors(String allowedOrigins) {
        public List<String> asList() {
            if (allowedOrigins == null || allowedOrigins.isBlank()) {
                return List.of();
            }
            return Arrays.stream(allowedOrigins.split(","))
                    .map(String::trim)
                    .filter(value -> !value.isBlank())
                    .toList();
        }
    }

    /** Ограничение размера CSV-импорта. */
    public record ImportLimits(@Min(1) int maxRows) {
    }

    /** Защита от перебора пароля. */
    public record Login(@Min(1) int maxFailures, @Min(1) int lockMinutes) {
    }
}
