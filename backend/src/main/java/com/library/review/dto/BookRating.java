package com.library.review.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A book's rating for {@code BookSummary} and {@code BookDetail}: the average rounded to one decimal (0 when
 * there are no reviews) and the number of reviews.
 */
public record BookRating(double averageRating, long reviewCount) {

    public static final BookRating NONE = new BookRating(0, 0);

    /** From the raw average and count of a query; rounds half up to one decimal, like the frontend mock. */
    public static BookRating of(Double average, long count) {
        if (average == null || count == 0) {
            return NONE;
        }
        double rounded = BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return new BookRating(rounded, count);
    }
}
