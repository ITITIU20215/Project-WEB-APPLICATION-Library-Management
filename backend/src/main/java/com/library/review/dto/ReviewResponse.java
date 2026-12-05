package com.library.review.dto;

import com.library.review.entity.Review;
import com.library.user.entity.User;
import java.time.Instant;
import java.time.ZoneOffset;

/** One review, as the frontend mock sends it ({@code toReviewResponse}). */
public record ReviewResponse(
        Long id,
        Long bookId,
        int rating,
        String comment,
        Instant createdAt,
        Instant updatedAt,
        Member member) {

    public record Member(Long id, String fullName) {}

    public static ReviewResponse from(Review review) {
        User member = review.getMember();
        return new ReviewResponse(
                review.getId(),
                review.getBook().getId(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt().toInstant(ZoneOffset.UTC),
                review.getUpdatedAt().toInstant(ZoneOffset.UTC),
                new Member(member.getId(), member.getFullName()));
    }
}
