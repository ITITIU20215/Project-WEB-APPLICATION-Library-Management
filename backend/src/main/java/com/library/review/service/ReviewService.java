package com.library.review.service;

import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.review.dto.ReviewPageResponse;
import com.library.review.dto.ReviewRequest;
import com.library.review.dto.ReviewResponse;
import com.library.review.entity.Review;
import com.library.review.query.BookRatingQuery;
import com.library.review.repository.ReviewRepository;
import com.library.user.repository.UserRepository;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F12 reviews. A member reviews a book once, and only after returning a loan of it; the owner edits it;
 * the owner or any staff member deletes it.
 */
@Service
@Transactional
public class ReviewService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ReviewRepository reviews;
    private final BookRepository books;
    private final UserRepository users;
    private final BookRatingQuery ratings;

    public ReviewService(ReviewRepository reviews, BookRepository books, UserRepository users,
            BookRatingQuery ratings) {
        this.reviews = reviews;
        this.books = books;
        this.users = users;
        this.ratings = ratings;
    }

    /** A book's reviews, newest first (the request's own sort is ignored), with its average rating. */
    @Transactional(readOnly = true)
    public ReviewPageResponse list(Long bookId, Pageable pageable) {
        requireBook(bookId);
        Pageable page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
        PageResponse<ReviewResponse> content =
                PageResponse.from(reviews.findByBookId(bookId, page).map(ReviewResponse::from));
        return ReviewPageResponse.of(content, ratings.forBook(bookId).averageRating());
    }

    public ReviewResponse create(Long bookId, ReviewRequest request, CurrentUser me) {
        Book book = requireBook(bookId);
        if (!reviews.hasReturnedLoan(me.id(), bookId)) {
            throw ApiException.forbidden("REVIEW_NOT_BORROWED", "You can only review books you have borrowed");
        }
        if (reviews.existsByBookIdAndMemberId(bookId, me.id())) {
            throw alreadyReviewed();
        }
        Review review = new Review();
        review.setBook(book);
        review.setMember(users.getReferenceById(me.id()));
        review.setRating(request.rating());
        review.setComment(request.commentOrNull());
        try {
            review = reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            // Two requests at once: the unique key (book_id, member_id) caught the second.
            throw alreadyReviewed();
        }
        return ReviewResponse.from(review);
    }

    /** Only the author edits a review, staff included. */
    public ReviewResponse update(Long id, ReviewRequest request, CurrentUser me) {
        Review review = requireReview(id);
        if (!review.getMember().getId().equals(me.id())) {
            throw forbidden();
        }
        review.setRating(request.rating());
        review.setComment(request.commentOrNull());
        return ReviewResponse.from(reviews.saveAndFlush(review));
    }

    /** The author, or any Librarian or Admin (moderation). */
    public void delete(Long id, CurrentUser me) {
        Review review = requireReview(id);
        if (!me.isStaff() && !review.getMember().getId().equals(me.id())) {
            throw forbidden();
        }
        reviews.delete(review);
    }

    private Book requireBook(Long id) {
        return books.findById(id).orElseThrow(
                () -> ApiException.notFound("BOOK_NOT_FOUND", "Book not found", Map.of("id", id)));
    }

    private Review requireReview(Long id) {
        return reviews.findById(id).orElseThrow(
                () -> ApiException.notFound("REVIEW_NOT_FOUND", "Review not found", Map.of("id", id)));
    }

    private static ApiException alreadyReviewed() {
        return ApiException.conflict("REVIEW_EXISTS", "You have already reviewed this book");
    }

    private static ApiException forbidden() {
        return ApiException.forbidden("REVIEW_FORBIDDEN", "You can only edit or delete your own reviews");
    }
}
