package ru.mirea.legalcrm.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.dto.UserDtos.CreateUserRequest;
import ru.mirea.legalcrm.dto.UserDtos.ResetPasswordRequest;
import ru.mirea.legalcrm.dto.UserDtos.UpdateUserRequest;
import ru.mirea.legalcrm.dto.UserDtos.UserResponse;
import ru.mirea.legalcrm.error.BusinessRuleException;
import ru.mirea.legalcrm.error.ConflictException;
import ru.mirea.legalcrm.error.NotFoundException;
import ru.mirea.legalcrm.repository.RefreshSessionRepository;
import ru.mirea.legalcrm.repository.UserAccountRepository;
import ru.mirea.legalcrm.security.CurrentUserService;
import ru.mirea.legalcrm.security.PasswordPolicy;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Администрирование учётных записей. Хеши паролей наружу не отдаются. */
@Service
public class UserAdminService {
    private final UserAccountRepository users;
    private final RefreshSessionRepository sessions;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public UserAdminService(UserAccountRepository users, RefreshSessionRepository sessions, PasswordEncoder encoder,
                            PasswordPolicy policy, CurrentUserService currentUser, AuditService audit) {
        this.users = users;
        this.sessions = sessions;
        this.encoder = encoder;
        this.policy = policy;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(String query, Pageable pageable) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Specification<UserAccount> spec = (root, cq, cb) -> {
            if (normalized.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            return cb.or(cb.like(cb.lower(root.get("email")), like, '\\'),
                    cb.like(cb.lower(root.get("displayName")), like, '\\'));
        };
        return users.findAll(spec, pageable).map(UserAdminService::toResponse);
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Пользователь с таким email уже существует");
        }
        policy.validate(request.temporaryPassword(), email);
        Set<Role> roles = withImpliedRoles(request.roles());
        UserAccount user = new UserAccount(UUID.randomUUID(), email, request.displayName().trim(),
                encoder.encode(request.temporaryPassword()), roles);
        user.setPasswordChangeRequired(true);
        users.save(user);
        audit.record("USER_CREATED", "USER", user.getId(), "Создан пользователь " + email, Map.of("roles", roles));
        return toResponse(user);
    }

    @Transactional
    public UserResponse update(UUID id, UpdateUserRequest request) {
        UserAccount user = require(id);
        if (request.version() != user.getVersion()) {
            throw new ConflictException("Пользователь уже изменён. Обновите список");
        }
        String email = normalizeEmail(request.email());
        users.findByEmailIgnoreCase(email).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new ConflictException("Пользователь с таким email уже существует");
        });
        Set<Role> roles = withImpliedRoles(request.roles());
        UserAccount actor = currentUser.requireEntity();
        if (actor.getId().equals(id) && (!request.enabled() || !roles.contains(Role.ADMIN))) {
            throw new BusinessRuleException("Нельзя отключить себя или снять с себя роль администратора");
        }
        user.setEmail(email);
        user.setDisplayName(request.displayName().trim());
        user.setEnabled(request.enabled());
        user.setRoles(roles);
        users.flush();
        if (!request.enabled()) {
            // Отключённый пользователь теряет все refresh-сессии; access JWT перестанет работать сразу,
            // так как JwtAuthenticationFilter проверяет enabled в БД на каждом запросе.
            sessions.revokeAllForUser(id, Instant.now());
        }
        audit.record("USER_UPDATED", "USER", id, "Изменён пользователь " + email,
                Map.of("roles", roles, "enabled", request.enabled()));
        return toResponse(user);
    }

    @Transactional
    public void resetPassword(UUID id, ResetPasswordRequest request) {
        UserAccount user = require(id);
        policy.validate(request.temporaryPassword(), user.getEmail());
        user.setPasswordHash(encoder.encode(request.temporaryPassword()));
        user.setPasswordChangeRequired(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        sessions.revokeAllForUser(id, Instant.now());
        audit.record("USER_PASSWORD_RESET", "USER", id, "Администратор сбросил пароль пользователя " + user.getEmail(),
                Map.of());
    }

    /** Права вложены: администратор умеет всё, менеджер — всё, что наблюдатель. */
    static Set<Role> withImpliedRoles(Set<Role> requested) {
        if (requested == null || requested.isEmpty()) {
            throw new ConflictException("У пользователя должна быть хотя бы одна роль");
        }
        EnumSet<Role> roles = EnumSet.copyOf(requested);
        if (roles.contains(Role.ADMIN)) {
            roles.add(Role.MANAGER);
        }
        if (roles.contains(Role.MANAGER)) {
            roles.add(Role.VIEWER);
        }
        return roles;
    }

    private UserAccount require(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Пользователь не найден"));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static UserResponse toResponse(UserAccount user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.isEnabled(),
                user.isPasswordChangeRequired(), Set.copyOf(user.getRoles()), user.getLockedUntil(),
                user.getFailedLoginAttempts(), user.getCreatedAt(), user.getUpdatedAt(), user.getVersion());
    }
}
