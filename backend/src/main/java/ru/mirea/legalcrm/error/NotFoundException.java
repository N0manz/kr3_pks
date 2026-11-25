package ru.mirea.legalcrm.error;

/** Запрошенная запись отсутствует → HTTP 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}
