package com.library.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LikePatternsTest {

    @Test
    void textIsTrimmedAndWildcardsAreEscaped() {
        assertThat(LikePatterns.contains("  an ")).isEqualTo("%an%");
        assertThat(LikePatterns.contains("50%_off!")).isEqualTo("%50!%!_off!!%");
    }

    @Test
    void blankTextMeansNoFilter() {
        assertThat(LikePatterns.contains(null)).isNull();
        assertThat(LikePatterns.contains("   ")).isNull();
    }
}
