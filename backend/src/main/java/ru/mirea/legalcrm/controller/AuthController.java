package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.config.AppProperties;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.dto.AuthDtos.AuthResponse;
import ru.mirea.legalcrm.dto.AuthDtos.ChangePasswordRequest;
import ru.mirea.legalcrm.dto.AuthDtos.ClientType;
import ru.mirea.legalcrm.dto.AuthDtos.CurrentUser;
import ru.mirea.legalcrm.dto.AuthDtos.InitialPasswordChangeRequest;
import ru.mirea.legalcrm.dto.AuthDtos.LoginRequest;
import ru.mirea.legalcrm.dto.AuthDtos.RefreshRequest;
import ru.mirea.legalcrm.security.JwtAuthenticationFilter;
import ru.mirea.legalcrm.service.AuthService;

import java.time.Duration;
import java.time.Instant;

/**
 * Аутентификация.
 *
 * <p>WEB-клиент (React) получает refresh-токен только в HttpOnly-cookie: JavaScript его не видит,
 * значит XSS не может его украсть. NATIVE-клиенты (JavaFX, Android) получают refresh-токен в JSON
 * и хранят его в защищённом хранилище устройства.</p>
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Аутентификация")
public class AuthController {
    public static final String REFRESH_COOKIE = "legalcrm_refresh";

    private final AuthService auth;
    private final AppProperties properties;

    public AuthController(AuthService auth, AppProperties properties) {
        this.auth = auth;
        this.properties = properties;
    }

    @PostMapping("/login")
    @Operation(summary = "Вход по email и паролю")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthResponse issued = auth.login(request);
        if (request.effectiveClientType() == ClientType.WEB) {
            setRefreshCookie(response, issued.refreshToken(), issued.refreshExpiresAt());
            syncSwaggerCookie(response, issued);
            return withoutRefreshToken(issued);
        }
        return issued;
    }

    @PostMapping("/refresh")
    @Operation(summary = "Новый access JWT по refresh-токену (из cookie или тела запроса)")
    public AuthResponse refresh(@RequestBody(required = false) RefreshRequest request,
                                @CookieValue(name = REFRESH_COOKIE, required = false) String cookie,
                                HttpServletResponse response) {
        boolean web = cookie != null && !cookie.isBlank();
        AuthResponse issued = auth.refresh(web ? cookie : request == null ? null : request.refreshToken());
        if (web) {
            setRefreshCookie(response, issued.refreshToken(), issued.refreshExpiresAt());
            syncSwaggerCookie(response, issued);
            return withoutRefreshToken(issued);
        }
        return issued;
    }

    @PostMapping("/logout")
    @Operation(summary = "Выход: отзыв refresh-сессии")
    public ResponseEntity<Void> logout(@RequestBody(required = false) RefreshRequest request,
                                       @CookieValue(name = REFRESH_COOKIE, required = false) String cookie,
                                       HttpServletResponse response) {
        auth.logout(cookie != null && !cookie.isBlank() ? cookie : request == null ? null : request.refreshToken());
        clearCookie(response, REFRESH_COOKIE, "/api/auth");
        clearCookie(response, JwtAuthenticationFilter.SWAGGER_COOKIE, "/");
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Текущий пользователь")
    public CurrentUser me() {
        return auth.me();
    }

    @PostMapping("/change-password")
    @Operation(summary = "Смена пароля (отзывает все refresh-сессии)")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        auth.changePassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-initial-password")
    @Operation(summary = "Обязательная замена временного пароля после первого входа")
    public ResponseEntity<Void> changeInitialPassword(@Valid @RequestBody InitialPasswordChangeRequest request) {
        auth.changeInitialPassword(request);
        return ResponseEntity.noContent().build();
    }

    private void setRefreshCookie(HttpServletResponse response, String value, Instant expiresAt) {
        Duration maxAge = Duration.between(Instant.now(), expiresAt);
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/api/auth")   // браузер отправляет cookie только на эндпоинты аутентификации
                .maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    /** Swagger открывается обычной навигацией, поэтому администратору выдаётся отдельный HttpOnly-cookie. */
    private void syncSwaggerCookie(HttpServletResponse response, AuthResponse issued) {
        boolean admin = issued.user().roles().contains(Role.ADMIN);
        if (!admin || issued.user().passwordChangeRequired()) {
            clearCookie(response, JwtAuthenticationFilter.SWAGGER_COOKIE, "/");
            return;
        }
        Duration maxAge = Duration.between(Instant.now(), issued.accessExpiresAt());
        ResponseCookie cookie = ResponseCookie.from(JwtAuthenticationFilter.SWAGGER_COOKIE, issued.accessToken())
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearCookie(HttpServletResponse response, String name, String path) {
        ResponseCookie cookie = ResponseCookie.from(name, "")
                .httpOnly(true).secure(properties.cookieSecure()).sameSite("Strict")
                .path(path).maxAge(Duration.ZERO).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private static AuthResponse withoutRefreshToken(AuthResponse source) {
        return new AuthResponse(source.accessToken(), source.accessExpiresAt(), null,
                source.refreshExpiresAt(), source.user());
    }
}
