package com.library.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordValidatorTest {

    private final PasswordValidator validator = new PasswordValidator();

    @ParameterizedTest
    @ValueSource(strings = { "abcdefg1", "Password@123", "12345678a", "mật khẩu 1a" })
    void acceptsEightTo72CharactersWithALetterAndADigit(String password) {
        assertThat(validator.isValid(password, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc1234", "abcdefgh", "12345678", "", "        " })
    void rejectsShortPasswordsOrOnesWithoutALetterAndADigit(String password) {
        assertThat(validator.isValid(password, null)).isFalse();
    }

    @Test
    void enforcesBothTheCharacterAndTheBcryptByteLimit() {
        assertThat(validator.isValid("a1" + "x".repeat(70), null)).isTrue();
        assertThat(validator.isValid("a1" + "x".repeat(71), null)).isFalse();
        // 40 characters, but "ệ" is 3 bytes in UTF-8: 2 + 38 * 3 = 116 bytes > 72.
        assertThat(validator.isValid("a1" + "ệ".repeat(38), null)).isFalse();
    }

    @Test
    void nullIsLeftToNotBlank() {
        assertThat(validator.isValid(null, null)).isTrue();
    }
}
