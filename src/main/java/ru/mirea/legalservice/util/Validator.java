package ru.mirea.legalservice.util;

import ru.mirea.legalservice.exception.ValidationException;

import java.math.BigDecimal;

/** Проверки формата данных. Вызываются из сервисов до обращения к репозиторию. */
public final class Validator {

    private Validator() {
    }

    /** Строка обязательна и не короче minLength символов. */
    public static String requireText(String value, String fieldName, int minLength) {
        if (value == null) {
            throw new ValidationException("Поле \"" + fieldName + "\" обязательно для заполнения");
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new ValidationException("Поле \"" + fieldName + "\" не может быть пустым");
        }
        if (trimmed.length() < minLength) {
            throw new ValidationException(
                    "Поле \"" + fieldName + "\" должно содержать минимум " + minLength + " символов");
        }
        return trimmed;
    }

    public static String requireEmail(String value) {
        String email = requireText(value, "Email", 5);
        int at = email.indexOf('@');
        int dot = email.lastIndexOf('.');
        if (at < 1) {
            throw new ValidationException("Email должен содержать символ @");
        }
        if (dot < at + 2) {
            throw new ValidationException("Email должен содержать домен, например ivanov@mail.ru");
        }
        if (dot == email.length() - 1) {
            throw new ValidationException("Email не может заканчиваться точкой");
        }
        return email;
    }

    /** Телефон: минимум 10 цифр, прочие символы (+, -, скобки, пробелы) допускаются. */
    public static String requirePhone(String value) {
        String phone = requireText(value, "Телефон", 5);
        int digits = 0;
        for (int i = 0; i < phone.length(); i++) {
            if (Character.isDigit(phone.charAt(i))) {
                digits++;
            }
        }
        if (digits < 10) {
            throw new ValidationException("Телефон должен содержать минимум 10 цифр");
        }
        return phone;
    }

    public static BigDecimal requireNotNegative(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new ValidationException("Поле \"" + fieldName + "\" обязательно");
        }
        if (value.signum() < 0) {
            throw new ValidationException("Поле \"" + fieldName + "\" не может быть отрицательным");
        }
        return value;
    }

    public static void requireNotNull(Object value, String fieldName) {
        if (value == null) {
            throw new ValidationException("Поле \"" + fieldName + "\" обязательно");
        }
    }
}
