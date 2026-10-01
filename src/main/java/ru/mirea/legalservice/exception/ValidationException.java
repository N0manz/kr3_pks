package ru.mirea.legalservice.exception;

// Некорректные данные, введённые пользователем: пустое поле, неверный формат.
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
