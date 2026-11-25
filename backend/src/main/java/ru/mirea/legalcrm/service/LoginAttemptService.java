package ru.mirea.legalcrm.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.config.AppProperties;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.repository.UserAccountRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Защита от перебора пароля: после N неудач подряд вход блокируется,
 * и каждая следующая неудача удлиняет блокировку (5, 10, 15 … до 40 минут).
 *
 * <p>Счётчик пишется в отдельной транзакции: откат неудачного входа не обнуляет его.</p>
 */
@Service
public class LoginAttemptService {
    private final UserAccountRepository users;
    private final AppProperties properties;

    public LoginAttemptService(UserAccountRepository users, AppProperties properties) {
        this.users = users;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID userId) {
        users.findById(userId).ifPresent(user -> {
            int failures = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(failures);
            int max = properties.login().maxFailures();
            if (failures >= max) {
                int multiplier = Math.min(8, failures - max + 1);
                user.setLockedUntil(Instant.now().plus(Duration.ofMinutes((long) properties.login().lockMinutes() * multiplier)));
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(UUID userId) {
        users.findById(userId).ifPresent(user -> {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        });
    }

    public boolean isLocked(UserAccount user) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now());
    }
}
