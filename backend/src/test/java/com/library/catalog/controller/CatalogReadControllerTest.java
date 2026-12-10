package com.library.catalog.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookSummary;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.NamedRef;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.service.BookWriteService;
import com.library.catalog.service.CatalogReadService;
import com.library.catalog.service.CatalogWriteService;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.support.ImportSecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** R-02: the catalog reads are public and send the mock's JSON. */
@WebMvcTest({BookController.class, CatalogController.class})
@ImportSecurityConfig
class CatalogReadControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogReadService readService;

    @MockitoBean
    private BookWriteService bookWriteService;

    @MockitoBean
    private CatalogWriteService catalogWriteService;

    @Test
    void aGuestListsBooksWithPagingAndSort() throws Exception {
        BookSummary book = new BookSummary(1L, "9780132350884", "Clean Code", List.of("Robert C. Martin"), null, 1L,
                "en", 2008, 2, 3, "A-01-1", 1, 4.5, 2);
        when(readService.listBooks(any())).thenReturn(new PageResponse<>(List.of(book), 1, 5, 6, 2));

        mockMvc.perform(get("/api/v1/books").param("page", "1").param("size", "5").param("sort", "title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].authors[0]").value("Robert C. Martin"))
                .andExpect(jsonPath("$.content[0].availableCopies").value(2))
                .andExpect(jsonPath("$.content[0].shelfLocation").value("A-01-1"))
                .andExpect(jsonPath("$.content[0].averageRating").value(4.5))
                .andExpect(jsonPath("$.totalPages").value(2));
        verify(readService).listBooks(PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "title")));
    }

    @Test
    void aGuestOpensABook() throws Exception {
        BookDetail detail = new BookDetail(1L, "9780132350884", "Clean Code", "A Handbook", 2008, "en", 464,
                "About code", null, Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-02T00:00:00Z"), 1L,
                List.of(new NamedRef(1L, "Robert C. Martin")), List.of(new NamedRef(1L, "Computer Science")),
                new NamedRef(1L, "Prentice Hall"), 3, 3, "A-01-1", 0, 0, 0);
        when(readService.getBook(1L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authors[0].name").value("Robert C. Martin"))
                .andExpect(jsonPath("$.categories[0].id").value(1))
                .andExpect(jsonPath("$.publisher.name").value("Prentice Hall"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-01T00:00:00Z"))
                .andExpect(jsonPath("$.coverUrl").isEmpty());
    }

    @Test
    void anUnknownBookIs404WithItsCode() throws Exception {
        when(readService.getBook(9L)).thenThrow(ApiException.notFound("BOOK_NOT_FOUND", "Book not found",
                Map.of("id", 9L)));

        mockMvc.perform(get("/api/v1/books/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"))
                .andExpect(jsonPath("$.params.id").value(9));
    }

    @Test
    void aGuestReadsAuthorsCategoriesAndPublishers() throws Exception {
        when(readService.listAuthors("nguyen")).thenReturn(List.of(new AuthorResponse(22L, "Nguyễn Du", null)));
        when(readService.listCategories(true)).thenReturn(List.of(new CategoryResponse(1L, "CS", null, 6L)));
        when(readService.listCategories(false)).thenReturn(List.of(new CategoryResponse(1L, "CS", null, null)));
        when(readService.listPublishers()).thenReturn(List.of(new PublisherResponse(1L, "Prentice Hall")));

        mockMvc.perform(get("/api/v1/authors").param("q", "nguyen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Nguyễn Du"));
        mockMvc.perform(get("/api/v1/categories").param("withCounts", "true"))
                .andExpect(jsonPath("$[0].bookCount").value(6));
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(jsonPath("$[0].bookCount").doesNotExist());
        mockMvc.perform(get("/api/v1/publishers"))
                .andExpect(jsonPath("$[0].name").value("Prentice Hall"));
    }
}
