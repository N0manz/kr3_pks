package ru.mirea.legalcrm.error;

/**
 * Общая ошибка входа → HTTP 401. Сообщение не раскрывает, существует ли email,
 * чтобы нельзя было перебором узнать зарегистрированные учётные записи.
 */
public class AuthenticationFailedException extends RuntimeException {
    public AuthenticationFailedException() {
        super("Неверный логин или пароль, либо вход временно заблокирован");
    }
}
