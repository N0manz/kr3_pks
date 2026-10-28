package ru.mirea.legalservice.util;

import org.junit.jupiter.api.Test;
import ru.mirea.legalservice.exception.ValidationException;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class ValidatorTest {
    @Test
    void validatesDatabaseStringLimits() {
        assertEquals("Иван", Validator.requireText(" Иван ", "ФИО", 3, 120));
        assertThrows(ValidationException.class, () -> Validator.requireText(" ", "ФИО", 3, 120));
        assertThrows(ValidationException.class, () -> Validator.requireText("x".repeat(121), "ФИО", 3, 120));
    }

    @Test
    void validatesMoneyWithoutRoundingOrOverflow() {
        assertEquals(new BigDecimal("9999999999.99"), Validator.requireNotNegative(new BigDecimal("9999999999.99"), "Стоимость"));
        for (String value : new String[]{"-1", "10000000000", "1.001"}) {
            assertThrows(ValidationException.class, () -> Validator.requireNotNegative(new BigDecimal(value), "Стоимость"));
        }
    }

    @Test
    void rejectsInvalidContactFormats() {
        assertThrows(ValidationException.class, () -> Validator.requireEmail("x@@mail.ru"));
        assertThrows(ValidationException.class, () -> Validator.requireEmail("x @mail.ru"));
        assertThrows(ValidationException.class, () -> Validator.requirePhone("letters9001234567"));
        assertThrows(ValidationException.class, () -> Validator.requirePhone("+123"));
        assertEquals("+7 (900) 123-45-67", Validator.requirePhone("+7 (900) 123-45-67"));
    }
}
