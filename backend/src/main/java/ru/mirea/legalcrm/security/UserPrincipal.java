package ru.mirea.legalcrm.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.domain.UserAccount;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Пользователь в SecurityContext. Строится из актуальной записи БД на каждом запросе,
 * поэтому отключение учётной записи или смена ролей действует сразу, а не после истечения JWT.
 */
public record UserPrincipal(
        UUID id,
        String email,
        String displayName,
        boolean passwordChangeRequired,
        Set<Role> roles) {

    public static UserPrincipal from(UserAccount user) {
        return new UserPrincipal(user.getId(), user.getEmail(), user.getDisplayName(),
                user.isPasswordChangeRequired(), Set.copyOf(user.getRoles()));
    }

    /** Spring Security ожидает роли с префиксом ROLE_: hasRole('ADMIN') ⇔ ROLE_ADMIN. */
    public Collection<? extends GrantedAuthority> authorities() {
        return roles.stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role.name())).toList();
    }
}
