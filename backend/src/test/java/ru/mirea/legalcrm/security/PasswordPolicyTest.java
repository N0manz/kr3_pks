package ru.mirea.legalcrm.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import ru.mirea.legalcrm.error.BadRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Политика паролей и свойства BCrypt. */
class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsStrongPassword() {
        assertThatCode(() -> policy.validate("Correct-Horse-2026!", "manager@legal.local")).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortOrSimplePasswords() {
        assertThatThrownBy(() -> policy.validate("Ab1!", "x@legal.local")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> policy.validate("onlylowercaseletters1", "x@legal.local"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsPasswordContainingLogin() {
        assertThatThrownBy(() -> policy.validate("Manager-Strong-2026!", "manager@legal.local"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("имя учётной записи");
    }

    @Test
    void bcryptUsesSaltSoHashesDiffer() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        String first = encoder.encode("Correct-Horse-2026!");
        String second = encoder.encode("Correct-Horse-2026!");
        assertThat(first).isNotEqualTo(second).startsWith("$2a$04$");
        assertThat(encoder.matches("Correct-Horse-2026!", first)).isTrue();
        assertThat(encoder.matches("wrong", first)).isFalse();
    }
}
