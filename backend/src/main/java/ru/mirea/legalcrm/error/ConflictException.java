package ru.mirea.legalcrm.error;

/** Конфликт версий или уникальности данных → HTTP 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}
