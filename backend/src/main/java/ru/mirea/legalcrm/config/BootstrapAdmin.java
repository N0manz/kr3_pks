package ru.mirea.legalcrm.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.repository.UserAccountRepository;
import ru.mirea.legalcrm.security.PasswordPolicy;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Создаёт первого администратора, только если таблица пользователей пуста.
 * Реквизиты берутся из переменных окружения; временный пароль нужно сменить при первом входе.
 */
@Component
public class BootstrapAdmin implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final UserAccountRepository users;
    private final AppProperties properties;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;

    public BootstrapAdmin(UserAccountRepository users, AppProperties properties,
                          PasswordEncoder encoder, PasswordPolicy policy) {
        this.users = users;
        this.properties = properties;
        this.encoder = encoder;
        this.policy = policy;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        String email = properties.bootstrap().email();
        String password = properties.bootstrap().password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.warn("Пользователей нет, но BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD не заданы");
            return;
        }
        email = email.trim().toLowerCase(Locale.ROOT);
        policy.validate(password, email);
        String name = properties.bootstrap().name() == null || properties.bootstrap().name().isBlank()
                ? "Администратор системы" : properties.bootstrap().name().trim();
        UserAccount admin = new UserAccount(UUID.randomUUID(), email, name, encoder.encode(password),
                Set.of(Role.ADMIN, Role.MANAGER, Role.VIEWER));
        admin.setPasswordChangeRequired(true);
        users.save(admin);
        log.info("Создан первый администратор {}. Временный пароль в журнал не выводится.", email);
    }
}
