package ru.mirea.legalcrm.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mirea.legalcrm.repository.UserAccountRepository;

import java.io.IOException;
import java.util.UUID;

/**
 * Создаёт SecurityContext из заголовка {@code Authorization: Bearer <access JWT>}.
 *
 * <p>Для Swagger UI дополнительно принимается HttpOnly-cookie администратора:
 * при обычном переходе браузер не добавляет заголовок Authorization.
 * На прикладной REST API этот cookie не действует.</p>
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    public static final String SWAGGER_COOKIE = "legalcrm_swagger";

    private final JwtService jwtService;
    private final UserAccountRepository users;

    public JwtAuthenticationFilter(JwtService jwtService, UserAccountRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = bearerToken(request);
            if (token == null && isSwaggerRequest(request)) {
                token = cookie(request, SWAGGER_COOKIE);
            }
            authenticate(token);
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            Claims claims = jwtService.parse(token);
            UUID userId = UUID.fromString(claims.getSubject());
            users.findById(userId).filter(user -> user.isEnabled()).ifPresent(user -> {
                UserPrincipal principal = UserPrincipal.from(user);
                var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.authorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            });
        } catch (RuntimeException ignored) {
            // Неверный или просроченный токен: контекст пуст, EntryPoint вернёт единый 401.
            SecurityContextHolder.clearContext();
        }
    }

    private static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        return header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : null;
    }

    private static boolean isSwaggerRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.equals("/swagger-ui.html") || uri.startsWith("/swagger-ui/")
                || uri.equals("/v3/api-docs") || uri.startsWith("/v3/api-docs/");
    }

    private static String cookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
