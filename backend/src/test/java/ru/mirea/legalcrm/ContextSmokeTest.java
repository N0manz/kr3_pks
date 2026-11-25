package ru.mirea.legalcrm;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Smoke-тест: весь Spring Context поднимается (бины, конфигурация безопасности, JPA-маппинг). */
@SpringBootTest
@ActiveProfiles("test")
class ContextSmokeTest {
    @Test
    void contextLoads() {
    }
}
