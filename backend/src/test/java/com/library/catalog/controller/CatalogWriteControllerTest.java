package com.library.catalog.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.catalog.dto.AuthorRequest;
import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookRequest;
import com.library.catalog.dto.CategoryRequest;
import com.library.catalog.dto.NamedRef;
import com.library.catalog.dto.PublisherRequest;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.service.BookWriteService;
import com.library.catalog.service.CatalogReadService;
import com.library.catalog.service.CatalogWriteService;
import com.library.common.ApiException;
import com.library.common.ValidationException;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** F03 writes: staff only, with the mock's validation messages and error codes. */
@WebMvcTest({BookController.class, CatalogController.class})
@ImportSecurityConfig
class CatalogWriteControllerTest {

    private static final String BOOK = """
            {"isbn": "978-1-4920-7800-5", "title": "Fluent Python", "authorIds": [3], "categoryIds": [1],
             "publisherId": null, "publicationYear": 2022, "language": "en", "pages": 1012,
             "coverUrl": "", "description": null}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogReadService readService;

    @MockitoBean
    private BookWriteService bookService;

    @MockitoBean
    private CatalogWriteService catalogService;

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianCreatesABook() throws Exception {
        when(bookService.create(any())).thenReturn(detail());

        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content(BOOK))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(21))
                .andExpect(jsonPath("$.authors[0].name").value("Luciano Ramalho"));
        verify(bookService).create(new BookRequest("978-1-4920-7800-5", "Fluent Python", null, null, 2022, "en",
                1012, null, "", List.of(3L), List.of(1L)));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminEditsABook() throws Exception {
        when(bookService.update(eq(21L), any())).thenReturn(detail());

        mockMvc.perform(put("/api/v1/books/21").contentType(MediaType.APPLICATION_JSON).content(BOOK))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fluent Python"));
    }

    @Test
    @WithLibraryUser(id = 3, role = Role.MEMBER)
    void aMemberCannotWriteTheCatalog() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content(BOOK))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/books/1")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/authors").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"A\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/categories/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"A\"}")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/publishers/1")).andExpect(status().isForbidden());
        verifyNoInteractions(bookService, catalogService);
    }

    @Test
    void aGuestMustSignIn() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content(BOOK))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/authors/1")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aBadBookListsEveryFieldError() throws Exception {
        String body = """
                {"isbn": "978-0-13-235088-5", "title": "  ", "authorIds": [], "categoryIds": null,
                 "pages": 0, "coverUrl": "ftp://x", "subtitle": "%s"}""".formatted("s".repeat(256));

        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("isbn", "title", "subtitle",
                        "pages", "coverUrl", "authorIds", "categoryIds")))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'isbn')].message").value("Invalid ISBN"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'coverUrl')].message")
                        .value("must start with http:// or https://"));
        verifyNoInteractions(bookService);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void serviceErrorsKeepTheirCodeAndFields() throws Exception {
        when(bookService.create(any())).thenThrow(ApiException.conflict("ISBN_EXISTS",
                "A book with this ISBN already exists", Map.of("isbn", "9781492078005")));
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content(BOOK))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_EXISTS"))
                .andExpect(jsonPath("$.params.isbn").value("9781492078005"));

        when(bookService.update(eq(21L), any())).thenThrow(ValidationException.of("authorIds", "Author 99 not found"));
        mockMvc.perform(put("/api/v1/books/21").contentType(MediaType.APPLICATION_JSON).content(BOOK))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("authorIds"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Author 99 not found"));

        doThrow(ApiException.conflict("BOOK_HAS_COPIES", "Remove or withdraw its copies first", Map.of("id", 1L)))
                .when(bookService).delete(1L);
        mockMvc.perform(delete("/api/v1/books/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOK_HAS_COPIES"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void deletingABookAnswers204() throws Exception {
        mockMvc.perform(delete("/api/v1/books/21")).andExpect(status().isNoContent());
        verify(bookService).delete(21L);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void authorsCategoriesAndPublishersHaveCrud() throws Exception {
        when(catalogService.createAuthor(any())).thenReturn(new AuthorResponse(27L, "Luciano Ramalho", null));
        mockMvc.perform(post("/api/v1/authors").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Luciano Ramalho\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(27));
        verify(catalogService).createAuthor(new AuthorRequest("Luciano Ramalho", null));

        when(catalogService.updatePublisher(eq(3L), any())).thenReturn(new PublisherResponse(3L, "MIT"));
        mockMvc.perform(put("/api/v1/publishers/3").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"MIT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("MIT"));
        verify(catalogService).updatePublisher(3L, new PublisherRequest("MIT"));

        mockMvc.perform(delete("/api/v1/categories/5")).andExpect(status().isNoContent());
        verify(catalogService).deleteCategory(5L);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aBlankOrLongNameIsAFieldError() throws Exception {
        mockMvc.perform(post("/api/v1/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + "c".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must not be blank (max 100)"));
        mockMvc.perform(post("/api/v1/authors").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must not be blank (max 150)"));
        verifyNoInteractions(catalogService);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void nameConflictsAndItemsInUseAre409() throws Exception {
        when(catalogService.createCategory(any())).thenThrow(ApiException.conflict("CATEGORY_EXISTS",
                "A category with this name already exists", Map.of("name", "Fantasy")));
        mockMvc.perform(post("/api/v1/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"fantasy\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_EXISTS"))
                .andExpect(jsonPath("$.params.name").value("Fantasy"));
        verify(catalogService).createCategory(new CategoryRequest("fantasy", null));

        doThrow(ApiException.conflict("AUTHOR_IN_USE", "Author is used by a book", Map.of("id", 1L)))
                .when(catalogService).deleteAuthor(1L);
        mockMvc.perform(delete("/api/v1/authors/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTHOR_IN_USE"));
    }

    private static BookDetail detail() {
        Instant now = Instant.parse("2026-12-08T03:00:00Z");
        return new BookDetail(21L, "9781492078005", "Fluent Python", null, 2022, "en", 1012, null, null, now, now,
                1L, List.of(new NamedRef(3L, "Luciano Ramalho")), List.of(new NamedRef(1L, "Computer Science")),
                null, 0, 0, null, 0, 0.0, 0);
    }
}
