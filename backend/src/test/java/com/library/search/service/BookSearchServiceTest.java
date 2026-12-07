package com.library.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.library.catalog.query.BookStatsQuery;
import com.library.catalog.service.BookSummaries;
import com.library.common.ApiException;
import com.library.review.query.BookRatingQuery;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookSort;
import com.library.search.query.BookSearchQuery;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class BookSearchServiceTest {

    private final BookSearchQuery query = mock(BookSearchQuery.class);
    private final BookSearchService service = new BookSearchService(query,
            new BookSummaries(mock(BookStatsQuery.class), mock(BookRatingQuery.class)));

    @Test
    void sortDefaultsToRelevanceWithAKeywordAndNewestWithout() {
        when(query.search(any(), any(), any())).thenReturn(Page.empty());
        BookSearchCriteria clean = BookSearchCriteria.keyword("clean");
        BookSearchCriteria browse = BookSearchCriteria.keyword("  ");

        service.search(clean, null, PageRequest.of(0, 20));
        service.search(browse, "", PageRequest.of(0, 20));

        verify(query).search(clean, BookSort.RELEVANCE, PageRequest.of(0, 20));
        verify(query).search(browse, BookSort.CREATED_AT, PageRequest.of(0, 20));
    }

    @Test
    void theNamedSortIsUsedAndThePageablesOwnSortIsDropped() {
        when(query.search(any(), any(), any())).thenReturn(Page.empty());

        service.search(BookSearchCriteria.keyword("clean"), "popularity,desc",
                PageRequest.of(2, 10, Sort.by("title")));

        verify(query).search(any(), eq(BookSort.POPULARITY), eq(PageRequest.of(2, 10)));
    }

    @Test
    void anUnknownSortIs400InvalidSortWithTheAllowedValues() {
        assertThatThrownBy(() -> service.search(BookSearchCriteria.keyword("clean"), "rating,desc",
                PageRequest.of(0, 20)))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(400);
                    assertThat(e.getCode()).isEqualTo("INVALID_SORT");
                    assertThat(e.getParams()).isEqualTo(Map.of("allowed",
                            "relevance, title,asc, publicationYear,desc, popularity,desc, createdAt,desc"));
                });
        verifyNoInteractions(query);
    }

    @Test
    void yearFromAfterYearToIs400InvalidYearRange() {
        BookSearchCriteria criteria = new BookSearchCriteria(null, null, null, null, false, 2020, 2019);

        assertThatThrownBy(() -> service.search(criteria, null, PageRequest.of(0, 20)))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo("INVALID_YEAR_RANGE"));
        verifyNoInteractions(query);
    }

    @Test
    void theKeywordIsTrimmedAndCutTo100CharactersAndBlankMeansBrowse() {
        assertThat(BookSearchCriteria.keyword("  clean  ").q()).isEqualTo("clean");
        assertThat(BookSearchCriteria.keyword("a".repeat(150)).q()).hasSize(100);
        assertThat(BookSearchCriteria.keyword("\t ").hasKeyword()).isFalse();
        assertThat(new BookSearchCriteria(null, null, null, " ", false, null, null).language()).isNull();
    }
}
