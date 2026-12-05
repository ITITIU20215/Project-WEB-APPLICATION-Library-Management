package com.library.review.dto;

import com.library.common.PageResponse;
import java.util.List;

/**
 * {@code GET /books/{bookId}/reviews}: the usual page fields plus the book's {@code averageRating} (0 when
 * it has no reviews), so the book page needs one call.
 */
public record ReviewPageResponse(
        List<ReviewResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        double averageRating) {

    public static ReviewPageResponse of(PageResponse<ReviewResponse> page, double averageRating) {
        return new ReviewPageResponse(page.content(), page.page(), page.size(), page.totalElements(),
                page.totalPages(), averageRating);
    }
}
