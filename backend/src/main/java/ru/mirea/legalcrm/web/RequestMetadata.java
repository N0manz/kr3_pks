package ru.mirea.legalcrm.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Метаданные текущего HTTP-запроса для аудита и refresh-сессий.
 * Вне HTTP-запроса (планировщик, тест) возвращает null.
 */
@Component
public class RequestMetadata {

    public String correlationId() {
        return MDC.get("correlationId");
    }

    public String userAgent() {
        HttpServletRequest request = current();
        return request == null ? null : trim(request.getHeader("User-Agent"), 500);
    }

    /** X-Forwarded-For не читается напрямую: его подделывает любой клиент. */
    public String ipAddress() {
        HttpServletRequest request = current();
        return request == null ? null : trim(request.getRemoteAddr(), 64);
    }

    private static HttpServletRequest current() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
    }

    private static String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
