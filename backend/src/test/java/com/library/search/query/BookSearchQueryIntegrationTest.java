package com.library.search.query;

import static org.assertj.core.api.Assertions.assertThat;

import com.library.catalog.entity.Book;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookSort;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F05 against a real MySQL, so the collation, {@code LIKE} escaping and the ordering are MySQL's own.
 * Uses the 20 sample books of V4 (three {@code AVAILABLE} copies each, from V14) plus the books added in
 * {@link #addBooks()}; each test rolls back. Skipped when Docker is not available.
 *
 * <p>Sample books used here: 1 Clean Code (Robert C. Martin, 2008), 5 Refactoring (Martin Fowler),
 * 6 Introduction to Algorithms (the only one in category 3), Fiction (category 4): 7 Harry Potter (1997),
 * 8 1984 (1961), 9 To Kill a Mockingbird (2006), 10 The Great Gatsby (2004), 12 The Alchemist (2014);
 * Vietnamese (13–20): 13 Dế Mèn Phiêu Lưu Ký, 15 Truyện Kiều (Nguyễn Du), 16 Tắt Đèn,
 * 17 and 18 by Nguyễn Nhật Ánh.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BookSearchQuery.class)
@Testcontainers(disabledWithoutDocker = true)
class BookSearchQueryIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired BookSearchQuery searchQuery;
    @Autowired EntityManager entityManager;

    @BeforeEach
    void addBooks() {
        // Added a day after the sample books, so they come first when sorted by createdAt.
        sql("""
                INSERT INTO authors (id, name, created_at, updated_at)
                VALUES (101, 'Zebra Author', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))""");
        sql("""
                INSERT INTO books (id, isbn, title, subtitle, publication_year, language, created_at, updated_at)
                SELECT id, isbn, title, subtitle, year, 'en',
                       UTC_TIMESTAMP(6) + INTERVAL 1 DAY, UTC_TIMESTAMP(6) + INTERVAL 1 DAY
                FROM (SELECT 101 id, '9781111111101' isbn, 'Clean Architecture' title,
                             'A Craftsman''s Guide' subtitle, 2017 year
                      UNION ALL SELECT 102, '9781111111102', '100% Wool', NULL, 2001
                      UNION ALL SELECT 103, '9781111111103', '1000 Recipes', NULL, 2001
                      UNION ALL SELECT 104, '9781111111104', 'snake_case style', NULL, 2002
                      UNION ALL SELECT 105, '9781111111105', 'Wow! Books', NULL, 2002
                      UNION ALL SELECT 106, '9781111111106', 'The Zebra', NULL, 2003
                      UNION ALL SELECT 107, '9781111111107', 'Nothing Here', NULL, 2003
                      UNION ALL SELECT 108, '9781111111108', 'Zebra Stripes', NULL, 2003
                      UNION ALL SELECT 109, '9781111111109', 'Savanna', 'On zebras', 2003
                      UNION ALL SELECT 110, '9781111111110', '9780132350884 Notes', NULL, NULL) b""");
        sql("INSERT INTO book_authors (book_id, author_id) VALUES (101, 1), (107, 101)");
    }

    @Test
    void theKeywordMatchesTitleAuthorAndIsbn() {
        assertThat(ids("clean")).containsExactly(1L, 101L);
        assertThat(ids("martin")).containsExactly(1L, 5L, 101L);
        assertThat(ids("978-0-13-235088-4")).first().isEqualTo(1L);
        assertThat(ids(" 978 0132350884 ")).first().isEqualTo(1L);
        assertThat(ids("nothing matches this")).isEmpty();
    }

    @Test
    void matchingIgnoresCaseAndVietnameseAccents() {
        assertThat(ids("CLEAN code")).containsExactly(1L);
        assertThat(ids("nguyen")).containsExactly(15L, 17L, 18L);
        assertThat(ids("de men phieu luu")).containsExactly(13L);
        assertThat(ids("tat den")).containsExactly(16L);
    }

    @Test
    void relevanceRanksIsbnThenTitleStartThenTitleOrSubtitleThenAuthor() {
        // 108 starts with it, 106 and 109 contain it in the title or subtitle, 107 only by its author.
        assertThat(ids("zebra")).containsExactly(108L, 106L, 109L, 107L);
        // 1 has this ISBN; 110's title starts with it.
        assertThat(ids("9780132350884")).containsExactly(1L, 110L);
    }

    @Test
    void likeWildcardsInTheKeywordAreMatchedLiterally() {
        assertThat(ids("100%")).containsExactly(102L);
        assertThat(ids("_")).containsExactly(104L);
        assertThat(ids("wow!")).containsExactly(105L);
        assertThat(ids("!")).containsExactly(105L);
    }

    @Test
    void eachFilterNarrowsTheResults() {
        assertThat(ids(filter(3L, null, null, false, null, null))).containsExactly(6L);
        assertThat(ids(filter(null, 24L, null, false, null, null))).containsExactly(18L, 17L);
        assertThat(ids(filter(null, null, "vi", false, null, null)))
                .containsExactly(20L, 19L, 18L, 17L, 16L, 15L, 14L, 13L);
        assertThat(ids(filter(null, null, null, false, 2019, 2019))).containsExactly(19L, 17L, 16L, 14L, 3L);
        assertThat(ids(filter(null, null, "vi", false, 2020, null))).containsExactly(20L, 13L);
        assertThat(ids(filter(null, null, null, false, null, 1994))).containsExactly(8L, 4L);
        assertThat(ids(filter(null, null, null, false, 99999, null))).isEmpty();
    }

    @Test
    void filtersCombineWithTheKeyword() {
        // Clean Architecture (101) is also by Robert C. Martin, but from 2017.
        assertThat(ids(new BookSearchCriteria("clean", null, 1L, "en", false, 2000, 2010))).containsExactly(1L);
        assertThat(ids(new BookSearchCriteria("martin", 2L, null, null, true, null, null)))
                .containsExactly(1L, 5L);
    }

    @Test
    void availableKeepsOnlyBooksWithAnAvailableCopyButOthersStillShowWithoutIt() {
        sql("UPDATE book_copies SET status = 'ON_LOAN' WHERE book_id = 2");
        sql("UPDATE book_copies SET status = 'WITHDRAWN' WHERE book_id = 4");
        sql("UPDATE book_copies SET status = 'LOST' WHERE book_id = 3 AND barcode <> 'LIB-0003-1'");

        assertThat(ids(filter(1L, null, null, true, null, null))).containsExactly(6L, 5L, 3L, 1L);
        assertThat(ids(filter(1L, null, null, false, null, null))).containsExactly(6L, 5L, 4L, 3L, 2L, 1L);
        // Books without any copy are not available.
        assertThat(ids(new BookSearchCriteria("zebra", null, null, null, true, null, null))).isEmpty();
    }

    @Test
    void sortsByTitleYearPopularityAndNewest() {
        BookSearchCriteria fiction = filter(4L, null, null, false, null, null);
        assertThat(ids(fiction, BookSort.TITLE)).containsExactly(8L, 7L, 12L, 10L, 9L);
        assertThat(ids(fiction, BookSort.PUBLICATION_YEAR)).containsExactly(12L, 9L, 10L, 7L, 8L);
        assertThat(ids(BookSearchCriteria.keyword("9780132350884"), BookSort.PUBLICATION_YEAR))
                .as("a book without a year comes last").containsExactly(1L, 110L);

        loan(9, 1);
        loan(9, 2);
        loan(12, 1);
        assertThat(ids(fiction, BookSort.POPULARITY)).containsExactly(9L, 12L, 7L, 8L, 10L);

        assertThat(ids(BookSearchCriteria.keyword(null), BookSort.CREATED_AT)).startsWith(110L, 109L).endsWith(2L, 1L);
        assertThat(ids(BookSearchCriteria.keyword(null), BookSort.RELEVANCE)).as("nothing to rank: by id")
                .startsWith(1L, 2L).endsWith(109L, 110L);
    }

    @Test
    void pagesCountEveryMatch() {
        Page<Book> second = searchQuery.search(filter(null, null, "vi", false, null, null), BookSort.CREATED_AT,
                PageRequest.of(1, 3));

        assertThat(second.getContent()).extracting(Book::getId).containsExactly(17L, 16L, 15L);
        assertThat(second.getTotalElements()).isEqualTo(8);
        assertThat(second.getTotalPages()).isEqualTo(3);
    }

    private List<Long> ids(String q) {
        return ids(BookSearchCriteria.keyword(q), BookSort.RELEVANCE);
    }

    private List<Long> ids(BookSearchCriteria criteria) {
        return ids(criteria, criteria.hasKeyword() ? BookSort.RELEVANCE : BookSort.CREATED_AT);
    }

    private List<Long> ids(BookSearchCriteria criteria, BookSort sort) {
        return searchQuery.search(criteria, sort, PageRequest.of(0, 100)).getContent().stream()
                .map(Book::getId).toList();
    }

    private static BookSearchCriteria filter(Long categoryId, Long authorId, String language, boolean available,
            Integer yearFrom, Integer yearTo) {
        return new BookSearchCriteria(null, categoryId, authorId, language, available, yearFrom, yearTo);
    }

    /** A returned loan of copy {@code n} of {@code bookId}. */
    private void loan(int bookId, int n) {
        sql("""
                INSERT INTO loans (copy_id, member_id, issued_by, checkout_at, due_date, returned_at, status,
                                   created_at, updated_at)
                SELECT c.id, m.id, s.id, UTC_TIMESTAMP(6), CURRENT_DATE, UTC_TIMESTAMP(6), 'RETURNED',
                       UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
                FROM book_copies c, users m, users s
                WHERE c.barcode = '%s' AND m.email = 'member1@library.local' AND s.email = 'librarian@library.local'
                """.formatted("LIB-%04d-%d".formatted(bookId, n)));
    }

    private void sql(String statement) {
        entityManager.createNativeQuery(statement).executeUpdate();
    }
}
