package com.library.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class IsbnValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"9780132350884", "978-0-13-235088-4", " 978 0 13 235088 4 ", "0596007124",
            "0-596-00712-4", "080442957X", "080442957x"})
    void acceptsIsbn10And13WithAValidCheckDigit(String isbn) {
        assertThat(IsbnValidator.isValid(isbn)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"9780132350885", "0596007125", "059600712X", "978013235088", "97801323508844",
            "X804429570", "978013235088A", "abc"})
    void rejectsAWrongCheckDigitOrLength(String isbn) {
        assertThat(IsbnValidator.isValid(isbn)).isFalse();
    }

    @Test
    void normalizeDropsHyphensAndSpacesAndUpperCasesTheX() {
        assertThat(IsbnValidator.normalize(" 0-8044-2957-x ")).isEqualTo("080442957X");
        assertThat(IsbnValidator.normalize(null)).isEmpty();
    }
}
