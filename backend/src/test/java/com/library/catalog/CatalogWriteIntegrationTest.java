package com.library.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.library.audit.service.AuditService;
import com.library.catalog.dto.AuthorRequest;
import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookRequest;
import com.library.catalog.dto.CategoryRequest;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.NamedRef;
import com.library.catalog.dto.PublisherRequest;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.query.BookStatsQuery;
import com.library.catalog.repository.BookRepository;
import com.library.catalog.service.BookSummaries;
import com.library.catalog.service.BookWriteService;
import com.library.catalog.service.CatalogReadService;
import com.library.catalog.service.CatalogWriteService;
import com.library.common.ApiException;
import com.library.common.FieldErrorItem;
import com.library.common.LibraryTime;
import com.library.common.ValidationException;
import com.library.config.ClockConfig;
import com.library.config.JpaAuditingConfig;
import com.library.review.query.BookRatingQuery;
import jakarta.persistence.EntityManager;
import java.time.Year;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F03 writes against a real MySQL with the V4 sample catalog (book 1 Clean Code by author 1, categories 1-10,
 * publishers 1-12) and the V14 copies (three per sample book). Each test rolls back. Skipped when Docker is
 * not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({BookWriteService.class, CatalogWriteService.class, CatalogReadService.class, BookSummaries.class,
        BookStatsQuery.class, BookRatingQuery.class, LibraryTime.class, ClockConfig.class, JpaAuditingConfig.class})
@Testcontainers(disabledWithoutDocker = true)
class CatalogWriteIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired BookWriteService bookService;
    @Autowired CatalogWriteService catalogService;
    @Autowired CatalogReadService readService;
    @Autowired BookRepository books;
    @Autowired EntityManager entityManager;

    @MockitoBean AuditService audit;

    // ------------------------------------------------------------------ books

    @Test
    void aNewBookIsStoredWithItsAuthorsCategoriesAndPublisher() {
        BookDetail created = bookService.create(request("978-1-4920-7800-5", List.of(2L, 1L), List.of(3L), 3L));
        entityManager.clear();

        BookDetail read = readService.getBook(created.id());
        assertThat(read.isbn()).isEqualTo("9781492078005");
        assertThat(read.title()).isEqualTo("Fluent Python");
        assertThat(read.subtitle()).isNull();
        assertThat(read.authors()).extracting(NamedRef::id).containsExactly(1L, 2L);
        assertThat(read.categories()).containsExactly(new NamedRef(3L, "Algorithms"));
        assertThat(read.publisher()).isEqualTo(new NamedRef(3L, "MIT Press"));
        assertThat(read.publicationYear()).isEqualTo(2022);
        assertThat(read.coverUrl()).isEqualTo("https://example.com/fluent.jpg");
        assertThat(read.createdAt()).isNotNull();
        assertThat(read.totalCopies()).isZero();
        assertThat(created.authors()).isEqualTo(read.authors());
    }

    @Test
    void anIsbnAlreadyUsedIs409EvenWithHyphens() {
        assertThatThrownBy(() -> bookService.create(request("978-0-13-235088-4", List.of(1L), List.of(1L), null)))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCode()).isEqualTo("ISBN_EXISTS");
                    assertThat(e.getParams()).containsEntry("isbn", "9780132350884");
                });
        assertThat(books.count()).isEqualTo(20);
    }

    @Test
    void editingReplacesTheFieldsAndKeepsOrRefusesTheIsbn() {
        BookDetail edited = bookService.update(1L,
                new BookRequest("9780132350884", " Clean Code ", " ", null, 2009, "en", null, "  ", null,
                        List.of(2L), List.of(2L, 4L)));
        assertThat(edited.title()).isEqualTo("Clean Code");
        assertThat(edited.subtitle()).isNull();
        assertThat(edited.description()).isNull();
        assertThat(edited.publisher()).isNull();
        assertThat(edited.authors()).extracting(NamedRef::id).containsExactly(2L);
        assertThat(edited.categories()).extracting(NamedRef::id).containsExactly(2L, 4L);
        assertThat(edited.availableCopies()).isEqualTo(3);

        assertThatThrownBy(() -> bookService.update(1L, request("9780134685991", List.of(1L), List.of(1L), null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("ISBN_EXISTS"));
        assertThatThrownBy(() -> bookService.update(999L, request("9781492078005", List.of(1L), List.of(1L), null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("BOOK_NOT_FOUND"));
    }

    @Test
    void missingIdsAndAYearOutOfRangeAreFieldErrorsTogether() {
        int nextYear = Year.now().getValue() + 1;
        BookRequest bad = new BookRequest("9781492078005", "Fluent Python", null, 99L, nextYear, null, null, null,
                null, List.of(1L, 999L), List.of(888L));

        assertThatThrownBy(() -> bookService.create(bad)).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.getFieldErrors()).containsExactly(
                        new FieldErrorItem("publicationYear", "must be between 1450 and " + (nextYear - 1)),
                        new FieldErrorItem("authorIds", "Author 999 not found"),
                        new FieldErrorItem("categoryIds", "Category 888 not found"),
                        new FieldErrorItem("publisherId", "Publisher 99 not found")));
    }

    @Test
    void aBookWithCopiesCannotBeDeleted() {
        assertThatThrownBy(() -> bookService.delete(1L)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(409);
            assertThat(e.getCode()).isEqualTo("BOOK_HAS_COPIES");
            assertThat(e.getParams()).containsEntry("id", 1L);
        });
        assertThat(books.existsById(1L)).isTrue();
        verifyNoInteractions(audit);
    }

    @Test
    void aBookWithoutCopiesIsDeletedOffEveryWishlistAndAudited() {
        long id = bookService.create(request("9781492078005", List.of(1L), List.of(1L), null)).id();
        sql("INSERT INTO wishlist_items (member_id, book_id, created_at) SELECT id, " + id
                + ", UTC_TIMESTAMP(6) FROM users WHERE email = 'member1@library.local'");

        bookService.delete(id);

        assertThat(books.existsById(id)).isFalse();
        assertThat(count("SELECT COUNT(*) FROM wishlist_items WHERE book_id = " + id)).isZero();
        assertThat(count("SELECT COUNT(*) FROM book_authors WHERE book_id = " + id)).isZero();
        verify(audit).record("BOOK_DELETED", "BOOK", id, Map.of("isbn", "9781492078005", "title", "Fluent Python"));
    }

    // ------------------------------------------------- authors, categories, publishers

    @Test
    void authorsMayShareANameAndCannotBeDeletedWhileUsed() {
        AuthorResponse twin = catalogService.createAuthor(new AuthorRequest(" Robert C. Martin ", " "));
        assertThat(twin.name()).isEqualTo("Robert C. Martin");
        assertThat(twin.bio()).isNull();

        AuthorResponse edited = catalogService.updateAuthor(twin.id(), new AuthorRequest("Bob Martin", "Second"));
        assertThat(edited).isEqualTo(new AuthorResponse(twin.id(), "Bob Martin", "Second"));

        assertCode(() -> catalogService.deleteAuthor(1L), 409, "AUTHOR_IN_USE");
        catalogService.deleteAuthor(twin.id());
        assertCode(() -> catalogService.updateAuthor(twin.id(), new AuthorRequest("X", null)), 404,
                "AUTHOR_NOT_FOUND");
    }

    @Test
    void categoryNamesAreUniqueWithoutCaseOrAccents() {
        assertThatThrownBy(() -> catalogService.createCategory(new CategoryRequest("  computer science ", null)))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo("CATEGORY_EXISTS");
                    assertThat(e.getParams()).containsEntry("name", "computer science");
                });
        assertCode(() -> catalogService.createCategory(new CategoryRequest("Van hoc Viet Nam", null)), 409,
                "CATEGORY_EXISTS");
        assertCode(() -> catalogService.updateCategory(5L, new CategoryRequest("History", null)), 409,
                "CATEGORY_EXISTS");

        CategoryResponse renamed = catalogService.updateCategory(5L, new CategoryRequest("fantasy", " Magic "));
        assertThat(renamed).isEqualTo(new CategoryResponse(5L, "fantasy", "Magic", null));

        CategoryResponse poetry = catalogService.createCategory(new CategoryRequest("Poetry", ""));
        assertThat(poetry.description()).isNull();
        assertCode(() -> catalogService.deleteCategory(1L), 409, "CATEGORY_IN_USE");
        catalogService.deleteCategory(poetry.id());
        assertThat(readService.listCategories(false)).extracting(CategoryResponse::name).doesNotContain("Poetry");
    }

    @Test
    void publisherNamesAreUniqueAndUsedOnesStay() {
        assertCode(() -> catalogService.createPublisher(new PublisherRequest("nxb tre")), 409,
                "PUBLISHER_EXISTS");

        PublisherResponse created = catalogService.createPublisher(new PublisherRequest(" O'Reilly "));
        assertThat(created.name()).isEqualTo("O'Reilly");
        assertThat(catalogService.updatePublisher(created.id(), new PublisherRequest("O'REILLY")).name())
                .isEqualTo("O'REILLY");

        assertCode(() -> catalogService.deletePublisher(2L), 409, "PUBLISHER_IN_USE");
        catalogService.deletePublisher(created.id());
        assertCode(() -> catalogService.deletePublisher(created.id()), 404, "PUBLISHER_NOT_FOUND");
    }

    // ---------------------------------------------------------------- helpers

    private static BookRequest request(String isbn, List<Long> authorIds, List<Long> categoryIds, Long publisherId) {
        return new BookRequest(isbn, "Fluent Python", "", publisherId, 2022, "en", 1012, null,
                " https://example.com/fluent.jpg ", authorIds, categoryIds);
    }

    private static void assertCode(Runnable call, int status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(status);
            assertThat(e.getCode()).isEqualTo(code);
        });
    }

    private long count(String query) {
        entityManager.flush();
        return ((Number) entityManager.createNativeQuery(query).getSingleResult()).longValue();
    }

    private void sql(String statement) {
        entityManager.flush();
        entityManager.createNativeQuery(statement).executeUpdate();
        entityManager.clear();
    }
}
