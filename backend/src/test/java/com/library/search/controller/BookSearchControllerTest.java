package com.library.search.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.catalog.dto.BookSummary;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.service.BookSearchService;
import com.library.support.ImportSecurityConfig;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BookSearchController.class)
@ImportSecurityConfig
class BookSearchControllerTest {

    private static final BookSummary CLEAN_CODE = new BookSummary(1L, "9780132350884", "Clean Code",
            List.of("Robert C. Martin"), null, 1L, "en", 2008, 1, 2, "A-01-3", 0, 4.5, 2);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookSearchService searchService;

    @Test
    void aGuestSearchesWithoutATokenAndGetsTheMockShape() throws Exception {
        when(searchService.search(any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(CLEAN_CODE), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/books/search").param("q", "clean"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].authors[0]").value("Robert C. Martin"))
                .andExpect(jsonPath("$.content[0].categoryId").value(1))
                .andExpect(jsonPath("$.content[0].publicationYear").value(2008))
                .andExpect(jsonPath("$.content[0].availableCopies").value(1))
                .andExpect(jsonPath("$.content[0].totalCopies").value(2))
                .andExpect(jsonPath("$.content[0].shelfLocation").value("A-01-3"))
                .andExpect(jsonPath("$.content[0].waitingCount").value(0))
                .andExpect(jsonPath("$.content[0].averageRating").value(4.5))
                .andExpect(jsonPath("$.content[0].reviewCount").value(2))
                .andExpect(jsonPath("$.content[0].coverUrl").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(1));
        verify(searchService).search(BookSearchCriteria.keyword("clean"), null, PageRequest.of(0, 20));
    }

    @Test
    void everyFilterAndTheSortReachTheService() throws Exception {
        when(searchService.search(any(), any(), any())).thenReturn(new PageResponse<>(List.of(), 1, 10, 0, 0));

        mockMvc.perform(get("/api/v1/books/search").param("q", "  kiều ").param("categoryId", "8")
                        .param("authorId", "22").param("language", "vi").param("available", "true")
                        .param("yearFrom", "1800").param("yearTo", "2000").param("sort", "title,asc")
                        .param("page", "1").param("size", "10"))
                .andExpect(status().isOk());
        verify(searchService).search(eq(new BookSearchCriteria("kiều", 8L, 22L, "vi", true, 1800, 2000)),
                eq("title,asc"), any(Pageable.class));
    }

    @Test
    void availableOnlyWorksLikeAvailableAsInTheMock() throws Exception {
        when(searchService.search(any(), any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/books/search").param("availableOnly", "true")).andExpect(status().isOk());
        verify(searchService).search(eq(new BookSearchCriteria(null, null, null, null, true, null, null)),
                isNull(), any(Pageable.class));
    }

    @Test
    void sizeDefaultsTo20AndIsCappedAt100() throws Exception {
        when(searchService.search(any(), any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 100, 0, 0));

        mockMvc.perform(get("/api/v1/books/search").param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
        verify(searchService).search(any(), isNull(), eq(PageRequest.of(0, 100)));
    }

    @Test
    void aServiceErrorKeepsItsCodeAndParams() throws Exception {
        when(searchService.search(any(), eq("rating,desc"), any())).thenThrow(ApiException.badRequest(
                "INVALID_SORT", "sort must be one of relevance", java.util.Map.of("allowed", "relevance")));

        mockMvc.perform(get("/api/v1/books/search").param("sort", "rating,desc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"))
                .andExpect(jsonPath("$.params.allowed").value("relevance"));
    }

    @Test
    void aNonNumericFilterIs400OnThatParameter() throws Exception {
        mockMvc.perform(get("/api/v1/books/search").param("categoryId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("categoryId"));
        verifyNoInteractions(searchService);
    }
}
