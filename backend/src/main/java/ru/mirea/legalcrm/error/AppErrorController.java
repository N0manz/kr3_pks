package ru.mirea.legalcrm.error;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.dto.ApiError;

import java.time.Instant;

/**
 * Обработчик ошибок уровня контейнера (/error), например неизвестного URL.
 *
 * <p>REST-клиенты всегда получают {@link ApiError}. Браузер при переходе на неизвестную
 * страницу получает React-приложение с исходным кодом ошибки: страницу «не найдено»
 * рисует клиентский маршрутизатор.</p>
 */
@Hidden
@RestController
public class AppErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<?> error(HttpServletRequest request) {
        int status = resolveStatus(request);
        Object uri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String path = uri == null ? request.getRequestURI() : uri.toString();

        String accept = request.getHeader("Accept");
        ClassPathResource spa = new ClassPathResource("static/index.html");
        if (!path.startsWith("/api/") && accept != null && accept.contains(MediaType.TEXT_HTML_VALUE)
                && spa.exists() && status == 404) {
            return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML)
                    .cacheControl(CacheControl.noStore()).body(spa);
        }
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(Instant.now(), status, code(status), message(status), path,
                        MDC.get("correlationId"), null));
    }

    private static int resolveStatus(HttpServletRequest request) {
        Object value = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        return value instanceof Integer code ? code : 500;
    }

    private static String code(int status) {
        return switch (status) {
            case 400 -> "BAD_REQUEST";
            case 401 -> "UNAUTHORIZED";
            case 403 -> "ACCESS_DENIED";
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 413 -> "PAYLOAD_TOO_LARGE";
            default -> status >= 500 ? "INTERNAL_ERROR" : "CLIENT_ERROR";
        };
    }

    private static String message(int status) {
        return switch (status) {
            case 400 -> "Некорректный запрос";
            case 401 -> "Требуется авторизация";
            case 403 -> "Недостаточно прав для операции";
            case 404 -> "Ресурс не найден";
            case 405 -> "HTTP-метод не поддерживается";
            case 413 -> "Запрос слишком большой";
            default -> status >= 500 ? "Внутренняя ошибка сервера" : "Некорректный запрос";
        };
    }
}
