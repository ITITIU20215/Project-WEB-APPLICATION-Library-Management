package com.library.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.repository.LoanRepository;
import com.library.common.ApiException;
import com.library.common.security.CurrentUser;
import com.library.config.JpaAuditingConfig;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.repository.BookCopyRepository;
import com.library.review.dto.BookRating;
import com.library.review.dto.ReviewPageResponse;
import com.library.review.dto.ReviewRequest;
import com.library.review.dto.ReviewResponse;
import com.library.review.entity.Review;
import com.library.review.entity.WishlistItemId;
import com.library.review.query.BookRatingQuery;
import com.library.review.repository.ReviewRepository;
import com.library.review.repository.WishlistItemRepository;
import com.library.review.service.ReviewService;
import com.library.review.service.WishlistService;
import com.library.search.dto.BookSummary;
import com.library.search.query.SearchSummaryQuery;
import com.library.search.service.BookSummaries;
import com.library.user.entity.User;
import com.library.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F12 against a real MySQL with the V4/V14 seed (sample books and copies, member1–3, staff). Each test
 * runs in a transaction that is rolled back. Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ReviewService.class, WishlistService.class, BookRatingQuery.class, SearchSummaryQuery.class,
        BookSummaries.class, JpaAuditingConfig.class, ReviewIntegrationTest.MovableTime.class})
@Testcontainers(disabledWithoutDocker = true)
class ReviewIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    /** A clock the test moves, so each row gets a known {@code created_at}. */
    static class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T02:00:00Z");

        void set(String instant) {
            now = Instant.parse(instant);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class MovableTime {
        @Bean
        MovableClock clock() {
            return new MovableClock();
        }
    }

    @Autowired ReviewService reviewService;
    @Autowired WishlistService wishlistService;
    @Autowired BookRatingQuery ratingQuery;
    @Autowired ReviewRepository reviews;
    @Autowired WishlistItemRepository wishlist;
    @Autowired BookRepository books;
    @Autowired BookCopyRepository copies;
    @Autowired LoanRepository loans;
    @Autowired UserRepository users;
    @Autowired MovableClock clock;

    private User member1;
    private User member2;
    private User member3;
    private User librarian;
    private Book bookA;
    private Book bookB;
    private Book bookC;

    @BeforeEach
    void setUp() {
        member1 = user("member1@library.local");
        member2 = user("member2@library.local");
        member3 = user("member3@library.local");
        librarian = user("librarian@library.local");
        List<Book> withCopies = books.findAll(Sort.by("id")).stream()
                .filter(book -> copyOf(book) != null)
                .toList();
        bookA = withCopies.get(0);
        bookB = withCopies.get(1);
        bookC = withCopies.get(2);
    }

    @Test
    void aMemberWhoReturnedTheBookReviewsItOnce() {
        loan(member1, bookA, LoanStatus.RETURNED);
        clock.set("2026-12-02T03:00:00Z");

        ReviewResponse review = reviewService.create(bookA.getId(), new ReviewRequest(4, "Rất hay"), as(member1));

        assertThat(review.id()).isNotNull();
        assertThat(review.bookId()).isEqualTo(bookA.getId());
        assertThat(review.rating()).isEqualTo(4);
        assertThat(review.comment()).isEqualTo("Rất hay");
        assertThat(review.member()).isEqualTo(new ReviewResponse.Member(member1.getId(), member1.getFullName()));
        assertThat(review.createdAt()).isEqualTo(Instant.parse("2026-12-02T03:00:00Z"));
        assertError(() -> reviewService.create(bookA.getId(), new ReviewRequest(5, null), as(member1)),
                HttpStatus.CONFLICT, "REVIEW_EXISTS");
    }

    @Test
    void reviewingNeedsAReturnedLoanOfThatBook() {
        assertError(() -> reviewService.create(bookA.getId(), new ReviewRequest(4, null), as(member1)),
                HttpStatus.FORBIDDEN, "REVIEW_NOT_BORROWED");
        // Still on loan: not yet.
        loan(member1, bookA, LoanStatus.ACTIVE);
        assertError(() -> reviewService.create(bookA.getId(), new ReviewRequest(4, null), as(member1)),
                HttpStatus.FORBIDDEN, "REVIEW_NOT_BORROWED");
        // Another book returned, or another member's return, does not count.
        loan(member1, bookB, LoanStatus.RETURNED);
        loan(member2, bookA, LoanStatus.RETURNED);
        assertError(() -> reviewService.create(bookA.getId(), new ReviewRequest(4, null), as(member1)),
                HttpStatus.FORBIDDEN, "REVIEW_NOT_BORROWED");
        assertThat(reviewService.create(bookA.getId(), new ReviewRequest(4, null), as(member2)).rating())
                .isEqualTo(4);
    }

    @Test
    void anUnknownBookIs404AndABlankCommentIsStoredAsNull() {
        assertError(() -> reviewService.create(999_999L, new ReviewRequest(4, null), as(member1)),
                HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND");
        assertError(() -> reviewService.list(999_999L, PageRequest.of(0, 20)), HttpStatus.NOT_FOUND,
                "BOOK_NOT_FOUND");
        loan(member1, bookA, LoanStatus.RETURNED);
        ReviewResponse review = reviewService.create(bookA.getId(), new ReviewRequest(3, "   "), as(member1));
        assertThat(review.comment()).isNull();
    }

    @Test
    void onlyTheAuthorEditsAReview() {
        Review review = review(member1, bookA, 3, "2026-12-01T02:00:00Z");
        ReviewRequest change = new ReviewRequest(5, "Đọc lần hai thấy hay hơn");

        assertError(() -> reviewService.update(review.getId(), change, as(member2)), HttpStatus.FORBIDDEN,
                "REVIEW_FORBIDDEN");
        assertError(() -> reviewService.update(review.getId(), change, as(librarian)), HttpStatus.FORBIDDEN,
                "REVIEW_FORBIDDEN");
        assertError(() -> reviewService.update(999_999L, change, as(member1)), HttpStatus.NOT_FOUND,
                "REVIEW_NOT_FOUND");

        clock.set("2026-12-05T04:00:00Z");
        ReviewResponse updated = reviewService.update(review.getId(), change, as(member1));
        assertThat(updated.rating()).isEqualTo(5);
        assertThat(updated.comment()).isEqualTo("Đọc lần hai thấy hay hơn");
        assertThat(updated.createdAt()).isEqualTo(Instant.parse("2026-12-01T02:00:00Z"));
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2026-12-05T04:00:00Z"));
    }

    @Test
    void theAuthorOrAnyStaffMemberDeletesAReview() {
        Review mine = review(member1, bookA, 3, "2026-12-01T02:00:00Z");
        Review other = review(member2, bookA, 1, "2026-12-01T03:00:00Z");

        assertError(() -> reviewService.delete(mine.getId(), as(member2)), HttpStatus.FORBIDDEN,
                "REVIEW_FORBIDDEN");
        reviewService.delete(mine.getId(), as(member1));
        reviewService.delete(other.getId(), as(librarian));
        assertThat(reviews.findAll()).isEmpty();
        assertError(() -> reviewService.delete(mine.getId(), as(member1)), HttpStatus.NOT_FOUND,
                "REVIEW_NOT_FOUND");
    }

    @Test
    void theListIsNewestFirstWithTheAverageRating() {
        review(member1, bookA, 4, "2026-12-01T02:00:00Z");
        review(member2, bookA, 5, "2026-12-03T02:00:00Z");
        review(member3, bookA, 2, "2026-12-02T02:00:00Z");
        review(member1, bookB, 1, "2026-12-04T02:00:00Z");

        ReviewPageResponse first = reviewService.list(bookA.getId(), PageRequest.of(0, 2, Sort.by("rating")));

        assertThat(first.content()).extracting(ReviewResponse::rating).containsExactly(5, 2);
        assertThat(first.totalElements()).isEqualTo(3);
        assertThat(first.totalPages()).isEqualTo(2);
        assertThat(first.averageRating()).isEqualTo(3.7);
        assertThat(reviewService.list(bookC.getId(), PageRequest.of(0, 20)).averageRating()).isZero();
    }

    @Test
    void ratingsForManyBooksComeFromOneQueryAndCoverEveryId() {
        review(member1, bookA, 4, "2026-12-01T02:00:00Z");
        review(member2, bookA, 5, "2026-12-01T03:00:00Z");
        review(member1, bookB, 3, "2026-12-01T04:00:00Z");
        review(member2, bookB, 4, "2026-12-01T05:00:00Z");
        review(member3, bookB, 4, "2026-12-01T06:00:00Z");

        Map<Long, BookRating> ratings = ratingQuery.forBooks(List.of(bookA.getId(), bookB.getId(), bookC.getId()));

        assertThat(ratings).containsEntry(bookA.getId(), new BookRating(4.5, 2))
                .containsEntry(bookB.getId(), new BookRating(3.7, 3))
                .containsEntry(bookC.getId(), BookRating.NONE);
        assertThat(ratingQuery.forBooks(List.of())).isEmpty();
        assertThat(ratingQuery.forBook(bookA.getId())).isEqualTo(new BookRating(4.5, 2));
    }

    @Test
    void wishlistAddAndRemoveAreIdempotent() {
        WishlistItemId id = new WishlistItemId(member1.getId(), bookA.getId());

        wishlistService.add(bookA.getId(), as(member1));
        wishlistService.add(bookA.getId(), as(member1));
        assertThat(wishlist.findAll()).hasSize(1);
        assertThat(wishlist.existsById(id)).isTrue();

        wishlistService.remove(bookA.getId(), as(member1));
        wishlistService.remove(bookA.getId(), as(member1));
        wishlistService.remove(999_999L, as(member1));
        assertThat(wishlist.existsById(id)).isFalse();

        assertError(() -> wishlistService.add(999_999L, as(member1)), HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND");
    }

    @Test
    void theWishlistListsTheMembersBooksNewestFirstAsSearchResults() {
        clock.set("2026-12-01T02:00:00Z");
        wishlistService.add(bookA.getId(), as(member1));
        wishlistService.add(bookA.getId(), as(member2));
        clock.set("2026-12-02T02:00:00Z");
        wishlistService.add(bookB.getId(), as(member1));
        wishlistService.add(bookC.getId(), as(member1));
        review(member2, bookA, 4, "2026-12-03T02:00:00Z");

        List<BookSummary> mine = wishlistService.list(as(member1));

        // Same time: the higher book id first, so the order never changes between calls.
        assertThat(mine).extracting(BookSummary::id)
                .containsExactly(bookC.getId(), bookB.getId(), bookA.getId());
        BookSummary a = mine.get(2);
        assertThat(a.title()).isEqualTo(bookA.getTitle());
        assertThat(a.totalCopies()).isPositive();
        assertThat(a.averageRating()).isEqualTo(4.0);
        assertThat(a.reviewCount()).isEqualTo(1);
        assertThat(wishlistService.list(as(member2))).extracting(BookSummary::id).containsExactly(bookA.getId());
        assertThat(wishlistService.list(as(member3))).isEmpty();
    }

    private User user(String email) {
        return users.findByEmail(email).orElseThrow();
    }

    private BookCopy copyOf(Book book) {
        return copies.findAll().stream()
                .filter(copy -> copy.getBook().getId().equals(book.getId()))
                .findFirst()
                .orElse(null);
    }

    private static CurrentUser as(User user) {
        return new CurrentUser(user.getId(), user.getRole());
    }

    private void loan(User member, Book book, LoanStatus status) {
        Loan loan = new Loan();
        loan.setCopy(copyOf(book));
        loan.setMember(member);
        loan.setIssuedBy(librarian);
        loan.setCheckoutAt(LocalDateTime.of(2026, 11, 1, 3, 0));
        loan.setDueDate(LocalDate.of(2026, 11, 15));
        loan.setStatus(status);
        if (status == LoanStatus.RETURNED) {
            loan.setReturnedAt(LocalDateTime.of(2026, 11, 10, 3, 0));
            loan.setReturnedTo(librarian);
        }
        loans.saveAndFlush(loan);
    }

    private Review review(User member, Book book, int rating, String at) {
        clock.set(at);
        Review review = new Review();
        review.setMember(member);
        review.setBook(book);
        review.setRating(rating);
        return reviews.saveAndFlush(review);
    }

    private static void assertError(Runnable call, HttpStatus status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus()).isEqualTo(status);
            assertThat(e.getCode()).isEqualTo(code);
        });
    }
}
