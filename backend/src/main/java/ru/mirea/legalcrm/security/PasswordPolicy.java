package ru.mirea.legalcrm.security;

import org.springframework.stereotype.Component;
import ru.mirea.legalcrm.error.BadRequestException;

import java.util.Locale;

/**
 * Серверная политика паролей: 12–128 символов, верхний и нижний регистр, цифра,
 * спецсимвол, пароль не содержит имя учётной записи. Сам пароль не журналируется.
 */
@Component
public class PasswordPolicy {
    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    public void validate(String password, String email) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new BadRequestException("Пароль должен содержать от 12 до 128 символов");
        }
        boolean upper = password.chars().anyMatch(Character::isUpperCase);
        boolean lower = password.chars().anyMatch(Character::isLowerCase);
        boolean digit = password.chars().anyMatch(Character::isDigit);
        boolean special = password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch) && !Character.isWhitespace(ch));
        if (!upper || !lower || !digit || !special) {
            throw new BadRequestException("Пароль должен содержать заглавную и строчную букву, цифру и спецсимвол");
        }
        String localPart = email == null ? "" : email.toLowerCase(Locale.ROOT).split("@", 2)[0];
        if (localPart.length() >= 4 && password.toLowerCase(Locale.ROOT).contains(localPart)) {
            throw new BadRequestException("Пароль не должен содержать имя учётной записи");
        }
    }
}
