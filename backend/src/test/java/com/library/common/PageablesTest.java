package com.library.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageablesTest {

    private static final List<String> ALLOWED = List.of("id", "title");

    @Test
    void withoutASortTheFallbackIsUsedWithAnIdTieBreaker() {
        Pageable page = Pageables.withSort(PageRequest.of(2, 10), ALLOWED, Sort.by("title"));

        assertThat(page).isEqualTo(PageRequest.of(2, 10, Sort.by("title").and(Sort.by("id"))));
    }

    @Test
    void anAllowedSortIsKeptAndAnIdSortGetsNoSecondId() {
        Sort desc = Sort.by(Sort.Direction.DESC, "title");
        assertThat(Pageables.withSort(PageRequest.of(0, 5, desc), ALLOWED, Sort.by("id")).getSort())
                .isEqualTo(desc.and(Sort.by("id")));
        assertThat(Pageables.withSort(PageRequest.of(0, 5), ALLOWED, Sort.by("id")).getSort())
                .isEqualTo(Sort.by("id"));
    }

    @Test
    void anyOtherPropertyIsInvalidSortNamingTheAllowedOnes() {
        assertThatThrownBy(() -> Pageables.withSort(PageRequest.of(0, 5, Sort.by("password")), ALLOWED,
                Sort.by("id")))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(400);
                    assertThat(e.getCode()).isEqualTo("INVALID_SORT");
                    assertThat(e.getParams()).containsEntry("allowed", "id, title");
                });
    }
}
