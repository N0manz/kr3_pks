package ru.mirea.legalcrm.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Фоновые задачи. Отдельный бин нужен, чтобы вызов шёл через прокси Spring
 * и @Transactional у {@link RiskRecalculationService} действительно открывал транзакцию.
 */
@Component
public class ScheduledJobs {
    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final RiskRecalculationService service;

    public ScheduledJobs(RiskRecalculationService service) {
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        log.info("Пересчёт риска при запуске: изменено {} обращений", service.recalculateAll());
    }

    /** Каждую ночь в 00:05 по часовому поясу офиса. */
    @Scheduled(cron = "0 5 0 * * *", zone = "${app.zone:Europe/Moscow}")
    public void nightly() {
        int changed = service.recalculateAll();
        int removed = service.removeExpiredSessions();
        log.info("Ночной пересчёт: риск изменён у {} обращений, удалено {} истёкших refresh-сессий", changed, removed);
    }
}
