package ru.mirea.legalcrm.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.error.AuthenticationFailedException;
import ru.mirea.legalcrm.repository.UserAccountRepository;

import java.util.Optional;

/** Доступ к текущему пользователю из сервисного слоя. */
@Component
public class CurrentUserService {
    private final UserAccountRepository users;

    public CurrentUserService(UserAccountRepository users) {
        this.users = users;
    }

    public UserPrincipal requirePrincipal() {
        return principal().orElseThrow(AuthenticationFailedException::new);
    }

    /** Загружает актуальную сущность пользователя для связей created_by / updated_by / author. */
    public UserAccount requireEntity() {
        UserPrincipal principal = requirePrincipal();
        return users.findById(principal.id()).filter(UserAccount::isEnabled)
                .orElseThrow(AuthenticationFailedException::new);
    }

    public static Optional<UserPrincipal> principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }
}
