package com.library.review.query;

import com.library.review.dto.BookRating;
import com.library.review.repository.ReviewRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code averageRating} and {@code reviewCount} for many books in one query (F12), for {@code BookSummary}
 * and {@code BookDetail}: call it once per page of books, never once per book.
 *
 * <pre>{@code
 * Map<Long, BookRating> ratings = bookRatingQuery.forBooks(bookIds);
 * BookRating r = ratings.get(book.getId()); // never null for a requested id
 * }</pre>
 */
@Component
@Transactional(readOnly = true)
public class BookRatingQuery {

    private final ReviewRepository reviews;

    public BookRatingQuery(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    /** Every requested id is in the map; a book without reviews gets {@link BookRating#NONE}. */
    public Map<Long, BookRating> forBooks(Collection<Long> bookIds) {
        Map<Long, BookRating> result = new HashMap<>();
        if (bookIds.isEmpty()) {
            return result;
        }
        bookIds.forEach(id -> result.put(id, BookRating.NONE));
        for (Object[] row : reviews.ratingsOf(bookIds)) {
            result.put((Long) row[0], BookRating.of((Double) row[1], (Long) row[2]));
        }
        return result;
    }

    public BookRating forBook(Long bookId) {
        return forBooks(List.of(bookId)).get(bookId);
    }
}
