package ru.mirea.legalcrm.error;

/**
 * Нарушение бизнес-правила предметной области (запрещённый переход статуса,
 * неподходящая специализация юриста, превышение лимита) → HTTP 409.
 * Запрос корректен по форме, но противоречит текущему состоянию данных.
 */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) { super(message); }
}
