package com.library.review.controller;

import com.library.common.security.CurrentUser;
import com.library.review.dto.ReviewPageResponse;
import com.library.review.dto.ReviewRequest;
import com.library.review.dto.ReviewResponse;
import com.library.review.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** F12 reviews. Reading is public (see PublicEndpoints); writing needs a signed-in user. */
@RestController
@RequestMapping("/api/v1")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/books/{bookId}/reviews")
    public ReviewPageResponse list(@PathVariable Long bookId, Pageable pageable) {
        return reviewService.list(bookId, pageable);
    }

    @PostMapping("/books/{bookId}/reviews")
    @PreAuthorize("hasRole('MEMBER')")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(@PathVariable Long bookId, @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        return reviewService.create(bookId, request, me);
    }

    @PutMapping("/reviews/{id}")
    public ReviewResponse update(@PathVariable Long id, @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        return reviewService.update(id, request, me);
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me) {
        reviewService.delete(id, me);
    }
}
