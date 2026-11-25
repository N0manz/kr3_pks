package ru.mirea.legalcrm.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mirea.legalcrm.dto.ApiError;

import java.io.IOException;
import java.time.Instant;
import java.util.Set;

/**
 * Пока временный пароль не заменён, доступны только вход, выход, /me и смена пароля.
 * Остальные запросы получают 403 PASSWORD_CHANGE_REQUIRED.
 */
@Component
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {
    private static final Set<String> ALLOWED = Set.of(
            "/api/auth/me",
            "/api/auth/change-password",
            "/api/auth/change-initial-password",
            "/api/auth/logout",
            "/api/auth/refresh",
            "/api/auth/login");

    private final ObjectMapper objectMapper;

    public PasswordChangeRequiredFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        boolean blocked = uri.startsWith("/api/") && !ALLOWED.contains(uri)
                && CurrentUserService.principal().map(UserPrincipal::passwordChangeRequired).orElse(false);
        if (blocked) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getOutputStream(), new ApiError(Instant.now(), 403,
                    "PASSWORD_CHANGE_REQUIRED", "Необходимо заменить временный пароль", uri,
                    MDC.get("correlationId"), null));
            return;
        }
        chain.doFilter(request, response);
    }
}
