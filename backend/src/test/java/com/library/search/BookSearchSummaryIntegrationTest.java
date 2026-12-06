package com.library.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.library.common.PageResponse;
import com.library.review.query.BookRatingQuery;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookStats;
import com.library.search.dto.BookSummary;
import com.library.search.query.BookSearchQuery;
import com.library.search.query.SearchSummaryQuery;
import com.library.search.service.BookSearchService;
import com.library.search.service.BookSummaries;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F05-03: what each search result shows besides the book, against a real MySQL. Uses the V4 sample books
 * with their three {@code AVAILABLE} copies from V14 (barcode {@code LIB-<id>-<n>}, shelf
 * {@code A-<id>-<n>} for books 1–5), changed in {@link #setUp()}; each test rolls back. Skipped when Docker
 * is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({BookSearchQuery.class, SearchSummaryQuery.class, BookRatingQuery.class, BookSummaries.class,
        BookSearchService.class})
@Testcontainers(disabledWithoutDocker = true)
class BookSearchSummaryIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired SearchSummaryQuery summaryQuery;
    @Autowired BookSearchService searchService;
    @Autowired EntityManager entityManager;

    @BeforeEach
    void setUp() {
        // Book 1 (Clean Code): one copy on loan, one withdrawn, one available.
        copy(1, 1, "ON_LOAN");
        copy(1, 2, "WITHDRAWN");
        // Book 2: every copy out, two members waiting and one hold ready.
        copy(2, 1, "ON_LOAN");
        copy(2, 2, "ON_LOAN");
        copy(2, 3, "ON_LOAN");
        hold(2, "member1@library.local", "PENDING");
        hold(2, "member2@library.local", "PENDING");
        hold(2, "member3@library.local", "READY");
        // Book 3: the available copies have no shelf yet, the copy on loan has one.
        copy(3, 1, "ON_LOAN");
        sql("UPDATE book_copies SET location = NULL WHERE barcode IN ('LIB-0003-2', 'LIB-0003-3')");
        // Book 4: every copy withdrawn.
        sql("UPDATE book_copies SET status = 'WITHDRAWN' WHERE book_id = 4");
        // Clean Architecture: a new book without copies, authors or categories.
        sql("""
                INSERT INTO books (id, isbn, title, publication_year, language, created_at, updated_at)
                VALUES (101, '9781111111101', 'Clean Architecture', NULL, 'en', UTC_TIMESTAMP(6),
                        UTC_TIMESTAMP(6))""");
        review(1, "member1@library.local", 5);
        review(1, "member2@library.local", 4);
    }

    @Test
    void copiesOutsideTheCollectionDoNotCountAndTheShelfPrefersAnAvailableCopy() {
        Map<Long, BookStats> stats = summaryQuery.statsOf(List.of(1L, 2L, 3L, 4L, 5L, 101L));

        assertThat(stats.get(1L)).isEqualTo(new BookStats(1, 2, "A-01-3", 0));
        assertThat(stats.get(2L)).isEqualTo(new BookStats(0, 3, "A-02-1", 2));
        assertThat(stats.get(3L)).isEqualTo(new BookStats(2, 3, "A-03-1", 0));
        assertThat(stats.get(4L)).isEqualTo(BookStats.NONE);
        assertThat(stats.get(5L)).isEqualTo(new BookStats(3, 3, "A-05-1", 0));
        assertThat(stats.get(101L)).isEqualTo(BookStats.NONE);
        assertThat(summaryQuery.statsOf(List.of())).isEmpty();
    }

    @Test
    void authorsAndTheFirstCategoryComeForTheWholePage() {
        assertThat(summaryQuery.authorNamesOf(List.of(1L, 3L, 101L)))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        1L, List.of("Robert C. Martin"),
                        3L, List.of("David Thomas", "Andrew Hunt")));
        assertThat(summaryQuery.firstCategoryOf(List.of(6L, 7L, 101L)))
                .containsExactlyInAnyOrderEntriesOf(Map.of(6L, 1L, 7L, 4L));
    }

    @Test
    void aSearchReturnsBookSummariesWithCountsAndRatings() {
        PageResponse<BookSummary> page = searchService.search(BookSearchCriteria.keyword("clean"), null,
                PageRequest.of(0, 20));

        assertThat(page.content()).extracting(BookSummary::id).containsExactly(1L, 101L);
        assertThat(page.content().get(0)).isEqualTo(new BookSummary(1L, "9780132350884",
                "Clean Code", List.of("Robert C. Martin"), null, 1L, "en", 2008,
                1, 2, "A-01-3", 0, 4.5, 2));
        assertThat(page.content().get(1)).isEqualTo(new BookSummary(101L, "9781111111101",
                "Clean Architecture", List.of(), null, null, "en", null, 0, 0, null, 0, 0.0, 0));
        assertThat(page.totalElements()).isEqualTo(2);
    }

    @Test
    void availableKeepsOnlyBooksWithAnAvailableCopy() {
        PageResponse<BookSummary> page = searchService.search(
                new BookSearchCriteria(null, null, null, null, true, null, null), "title,asc",
                PageRequest.of(0, 100));

        assertThat(page.content()).extracting(BookSummary::id).doesNotContain(2L, 4L, 101L).contains(1L, 3L);
        assertThat(page.content()).allSatisfy(b -> assertThat(b.availableCopies()).isPositive());
    }

    private void copy(int bookId, int n, String status) {
        sql("UPDATE book_copies SET status = '%s' WHERE barcode = '%s'"
                .formatted(status, "LIB-%04d-%d".formatted(bookId, n)));
    }

    private void hold(int bookId, String email, String status) {
        sql("""
                INSERT INTO reservations (book_id, member_id, status, created_at, updated_at)
                SELECT %d, id, '%s', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) FROM users WHERE email = '%s'"""
                .formatted(bookId, status, email));
    }

    private void review(int bookId, String email, int rating) {
        sql("""
                INSERT INTO reviews (book_id, member_id, rating, created_at, updated_at)
                SELECT %d, id, %d, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) FROM users WHERE email = '%s'"""
                .formatted(bookId, rating, email));
    }

    private void sql(String statement) {
        entityManager.createNativeQuery(statement).executeUpdate();
    }
}
