package com.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookSummary;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.NamedRef;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.query.BookStatsQuery;
import com.library.catalog.service.BookSummaries;
import com.library.catalog.service.CatalogReadService;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.config.CacheConfig;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.service.CopyReadService;
import com.library.review.query.BookRatingQuery;
import com.library.setting.SettingKeys;
import com.library.setting.dto.SettingResponse;
import com.library.setting.service.SettingService;
import com.library.user.dto.UserDetailResponse;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import com.library.user.query.UserStatsQuery;
import com.library.user.service.UserQueryService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * R-06: the read APIs (R-02 to R-05) against a real MySQL with the V4 sample books, the V14 demo users and
 * their three {@code AVAILABLE} copies per book ({@code LIB-<id>-<n>}, shelf {@code <letter>-<id>-<n>}). Each
 * test rolls back. Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({CatalogReadService.class, BookSummaries.class, BookStatsQuery.class, BookRatingQuery.class,
        CopyReadService.class, UserQueryService.class, UserStatsQuery.class, SettingService.class,
        CacheConfig.class})
@Testcontainers(disabledWithoutDocker = true)
class ReadApisIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    static final CurrentUser ADMIN = new CurrentUser(1L, Role.ADMIN);
    static final CurrentUser LIBRARIAN = new CurrentUser(2L, Role.LIBRARIAN);

    @Autowired CatalogReadService catalog;
    @Autowired CopyReadService copies;
    @Autowired UserQueryService users;
    @Autowired SettingService settings;
    @Autowired EntityManager entityManager;

    // ---------------------------------------------------------------- R-02 catalog

    @Test
    void theBookListIsInIdOrderWithSummaries() {
        PageResponse<BookSummary> page = catalog.listBooks(PageRequest.of(0, 5));

        assertThat(page.content()).extracting(BookSummary::id).containsExactly(1L, 2L, 3L, 4L, 5L);
        assertThat(page.totalElements()).isEqualTo(20);
        assertThat(page.content().get(0)).isEqualTo(new BookSummary(1L, "9780132350884", "Clean Code",
                List.of("Robert C. Martin"), null, 1L, "en", 2008, 3, 3, "A-01-1", 0, 0.0, 0));
    }

    @Test
    void theBookListSortsByAnAllowedFieldOnly() {
        PageResponse<BookSummary> byTitle = catalog.listBooks(PageRequest.of(0, 2, Sort.by("title")));
        assertThat(byTitle.content()).extracting(BookSummary::title).containsExactly("1984", "Chí Phèo");

        assertThatThrownBy(() -> catalog.listBooks(PageRequest.of(0, 2, Sort.by("isbn"))))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo("INVALID_SORT");
                    assertThat(e.getParams()).containsEntry("allowed", "id, title, publicationYear, createdAt");
                });
    }

    @Test
    void aBookDetailHasItsAuthorsCategoriesPublisherAndCounts() {
        copy(1, 1, "ON_LOAN");
        sql("""
                INSERT INTO reservations (book_id, member_id, status, created_at, updated_at)
                VALUES (1, (SELECT id FROM users WHERE email = 'member1@library.local'), 'PENDING',
                        UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))""");

        BookDetail book = catalog.getBook(4L);
        assertThat(book.authors()).extracting(NamedRef::name)
                .containsExactly("Erich Gamma", "Richard Helm", "Ralph Johnson", "John Vlissides");
        assertThat(book.categories()).containsExactly(new NamedRef(1L, "Computer Science"),
                new NamedRef(2L, "Software Engineering"));
        assertThat(book.categoryId()).isEqualTo(1L);
        assertThat(book.publisher()).isEqualTo(new NamedRef(2L, "Addison-Wesley"));
        assertThat(book.subtitle()).isEqualTo("Elements of Reusable Object-Oriented Software");
        assertThat(book.pages()).isEqualTo(395);
        assertThat(book.createdAt()).isNotNull();

        BookDetail cleanCode = catalog.getBook(1L);
        assertThat(cleanCode.availableCopies()).isEqualTo(2);
        assertThat(cleanCode.totalCopies()).isEqualTo(3);
        assertThat(cleanCode.shelfLocation()).isEqualTo("A-01-2");
        assertThat(cleanCode.waitingCount()).isEqualTo(1);
    }

    @Test
    void anUnknownBookIs404WithItsId() {
        assertThatThrownBy(() -> catalog.getBook(999L)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(404);
            assertThat(e.getCode()).isEqualTo("BOOK_NOT_FOUND");
            assertThat(e.getParams()).containsEntry("id", 999L);
        });
    }

    @Test
    void authorsMatchTheNameWithoutCaseOrAccents() {
        assertThat(catalog.listAuthors("nguyen")).extracting(AuthorResponse::name)
                .containsExactly("Nguyễn Du", "Nguyễn Nhật Ánh");
        assertThat(catalog.listAuthors("100%")).isEmpty();
        assertThat(catalog.listAuthors(null)).hasSize(26);
        assertThat(catalog.listAuthors("  ").get(0))
                .isEqualTo(new AuthorResponse(1L, "Robert C. Martin", "Software engineer, known as \"Uncle Bob\"."));
    }

    @Test
    void categoriesComeWithBookCountsOnlyWhenAsked() {
        List<CategoryResponse> plain = catalog.listCategories(false);
        assertThat(plain).hasSize(10);
        assertThat(plain).allSatisfy(c -> assertThat(c.bookCount()).isNull());

        List<CategoryResponse> counted = catalog.listCategories(true);
        assertThat(counted).extracting(CategoryResponse::id, CategoryResponse::bookCount).startsWith(
                org.assertj.core.groups.Tuple.tuple(1L, 6L), org.assertj.core.groups.Tuple.tuple(2L, 5L));
        sql("INSERT INTO categories (id, name, created_at, updated_at) VALUES (11, 'Empty', UTC_TIMESTAMP(6), "
                + "UTC_TIMESTAMP(6))");
        assertThat(catalog.listCategories(true)).last().extracting(CategoryResponse::bookCount).isEqualTo(0L);
    }

    @Test
    void publishersAreInIdOrder() {
        List<PublisherResponse> list = catalog.listPublishers();
        assertThat(list).hasSize(12);
        assertThat(list.get(0)).isEqualTo(new PublisherResponse(1L, "Prentice Hall"));
    }

    // ---------------------------------------------------------------- R-03 copies

    @Test
    void aBooksCopiesAreInIdOrderWithTheBook() {
        copy(2, 3, "WITHDRAWN");

        List<CopyResponse> list = copies.listByBook(2L);
        assertThat(list).extracting(CopyResponse::barcode).containsExactly("LIB-0002-1", "LIB-0002-2", "LIB-0002-3");
        assertThat(list.get(2).status().name()).isEqualTo("WITHDRAWN");
        assertThat(list.get(0).book()).isEqualTo(new CopyResponse.BookRef(2L, "Effective Java", "9780134685991"));
        assertThatThrownBy(() -> copies.listByBook(999L)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo("BOOK_NOT_FOUND"));
    }

    @Test
    void theBarcodeLookupTrimsAndUpperCases() {
        CopyResponse copy = copies.findByBarcode("  lib-0001-2 \n");
        assertThat(copy.barcode()).isEqualTo("LIB-0001-2");
        assertThat(copy.location()).isEqualTo("A-01-2");
        assertThat(copy.acquiredAt()).hasToString("2025-01-15");
        assertThat(copy.book().title()).isEqualTo("Clean Code");

        assertThatThrownBy(() -> copies.findByBarcode(" nope ")).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getCode()).isEqualTo("COPY_NOT_FOUND");
            assertThat(e.getParams()).isEqualTo(Map.of("barcode", "NOPE"));
        });
    }

    // ---------------------------------------------------------------- R-04 users

    @Test
    void theUserSearchMatchesNameEmailAndPhone() {
        assertThat(names(users.search("nguyen van", null, null, PageRequest.of(0, 20), ADMIN)))
                .containsExactly("Nguyễn Văn An");
        assertThat(names(users.search("MEMBER2@", null, null, PageRequest.of(0, 20), ADMIN)))
                .containsExactly("Trần Thị Bình");
        assertThat(names(users.search("0901000001", null, null, PageRequest.of(0, 20), ADMIN)))
                .containsExactly("Lê Thủ Thư");
        assertThat(names(users.search("_", null, null, PageRequest.of(0, 20), ADMIN))).isEmpty();
    }

    @Test
    void anAdminSeesEveryoneSortedByNameAndCanFilter() {
        assertThat(names(users.search(null, null, null, PageRequest.of(0, 20), ADMIN))).containsExactly(
                "Lê Thủ Thư", "Nguyễn Văn An", "Phạm Văn Cường", "System Administrator", "Trần Thị Bình");
        assertThat(names(users.search(null, Role.LIBRARIAN, null, PageRequest.of(0, 20), ADMIN)))
                .containsExactly("Lê Thủ Thư");
        assertThat(names(users.search(null, null, UserStatus.DEACTIVATED, PageRequest.of(0, 20), ADMIN)))
                .containsExactly("Phạm Văn Cường");
    }

    @Test
    void aLibrarianOnlySeesMembers() {
        assertThat(names(users.search(null, Role.ADMIN, null, PageRequest.of(0, 20), LIBRARIAN)))
                .containsExactly("Nguyễn Văn An", "Phạm Văn Cường", "Trần Thị Bình");
        assertThatThrownBy(() -> users.get(userId("admin@library.local"), LIBRARIAN))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(users.get(userId("member1@library.local"), LIBRARIAN).fullName()).isEqualTo("Nguyễn Văn An");
        assertThatThrownBy(() -> users.get(999L, ADMIN)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void theUserDetailCountsLoansHoldsAndWhatIsOwed() {
        long member = userId("member1@library.local");
        long librarian = userId("librarian@library.local");
        long active = loan(member, librarian, "LIB-0001-1", "ACTIVE");
        long returnedLate = loan(member, librarian, "LIB-0002-1", "RETURNED");
        long returnedLater = loan(member, librarian, "LIB-0003-1", "RETURNED");
        long paidLoan = loan(member, librarian, "LIB-0004-1", "RETURNED");
        hold(member, 5, "PENDING");
        hold(member, 6, "READY");
        long partlyPaid = fine(returnedLate, member, "30000", "UNPAID");
        sql("INSERT INTO fine_payments (fine_id, amount, method, received_by, paid_at) VALUES (" + partlyPaid
                + ", 10000, 'CASH', " + librarian + ", UTC_TIMESTAMP(6))");
        fine(returnedLater, member, "5000", "UNPAID");
        fine(paidLoan, member, "20000", "PAID");
        assertThat(active).isPositive();

        UserDetailResponse detail = users.get(member, ADMIN);
        assertThat(detail.activeLoanCount()).isEqualTo(1);
        assertThat(detail.pendingReservationCount()).isEqualTo(1);
        assertThat(detail.outstandingFines()).isEqualByComparingTo("25000");

        UserDetailResponse nothing = users.get(userId("member2@library.local"), ADMIN);
        assertThat(nothing.activeLoanCount()).isZero();
        assertThat(nothing.outstandingFines()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // ---------------------------------------------------------------- R-05 settings

    @Test
    void theSixSettingsComeInOrderWithTheirRanges() {
        List<SettingResponse> list = settings.list();
        assertThat(list).extracting(SettingResponse::key).containsExactly("loan.period.days", "loan.max.active",
                "loan.max.renewals", "fine.per.day", "fine.block.threshold", "hold.pickup.days");
        SettingResponse fine = list.get(3);
        assertThat(fine.value()).isEqualTo("5000");
        assertThat(fine.type().name()).isEqualTo("DECIMAL");
        assertThat(fine.min()).isZero();
        assertThat(fine.max()).isEqualTo(1_000_000);
        assertThat(fine.updatedBy()).isNull();
        assertThat(settings.get("hold.pickup.days").value()).isEqualTo("3");
        assertThatThrownBy(() -> settings.get("loan.unknown")).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(404);
            assertThat(e.getCode()).isEqualTo("SETTING_NOT_FOUND");
        });
    }

    @Test
    void typedValuesAreParsedAndCached() {
        assertThat(settings.getInt(SettingKeys.LOAN_PERIOD_DAYS)).isEqualTo(14);
        assertThat(settings.getDecimal(SettingKeys.FINE_BLOCK_THRESHOLD)).isEqualByComparingTo("50000");

        sql("UPDATE settings SET setting_value = '21' WHERE setting_key = 'loan.period.days'");
        assertThat(settings.getInt(SettingKeys.LOAN_PERIOD_DAYS)).isEqualTo(14);
        assertThat(settings.get("loan.period.days").value()).isEqualTo("21");
    }

    // ---------------------------------------------------------------- helpers

    private static List<String> names(PageResponse<UserResponse> page) {
        return page.content().stream().map(UserResponse::fullName).toList();
    }

    private long userId(String email) {
        return ((Number) entityManager.createNativeQuery("SELECT id FROM users WHERE email = ?1")
                .setParameter(1, email).getSingleResult()).longValue();
    }

    private void copy(long bookId, int n, String status) {
        sql("UPDATE book_copies SET status = '" + status + "' WHERE barcode = 'LIB-" + String.format("%04d", bookId)
                + "-" + n + "'");
    }

    private long loan(long member, long librarian, String barcode, String status) {
        sql("INSERT INTO loans (copy_id, member_id, issued_by, checkout_at, due_date, returned_at, status, "
                + "created_at, updated_at) SELECT id, " + member + ", " + librarian + ", UTC_TIMESTAMP(6), "
                + "CURRENT_DATE, " + ("RETURNED".equals(status) ? "UTC_TIMESTAMP(6)" : "NULL") + ", '" + status
                + "', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) FROM book_copies WHERE barcode = '" + barcode + "'");
        return lastId();
    }

    private void hold(long member, long bookId, String status) {
        sql("INSERT INTO reservations (book_id, member_id, status, created_at, updated_at) VALUES (" + bookId + ", "
                + member + ", '" + status + "', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))");
    }

    private long fine(long loanId, long member, String amount, String status) {
        sql("INSERT INTO fines (loan_id, member_id, days_overdue, amount, status, created_at, updated_at) VALUES ("
                + loanId + ", " + member + ", 3, " + amount + ", '" + status + "', UTC_TIMESTAMP(6), "
                + "UTC_TIMESTAMP(6))");
        return lastId();
    }

    private long lastId() {
        return ((Number) entityManager.createNativeQuery("SELECT LAST_INSERT_ID()").getSingleResult()).longValue();
    }

    private void sql(String statement) {
        entityManager.flush();
        entityManager.createNativeQuery(statement).executeUpdate();
        entityManager.clear();
    }
}
