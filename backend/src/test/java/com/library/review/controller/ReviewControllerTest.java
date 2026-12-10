package com.library.review.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.catalog.dto.BookSummary;
import com.library.common.ApiException;
import com.library.common.security.CurrentUser;
import com.library.review.dto.ReviewPageResponse;
import com.library.review.dto.ReviewRequest;
import com.library.review.dto.ReviewResponse;
import com.library.review.service.ReviewService;
import com.library.review.service.WishlistService;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ReviewController.class, WishlistController.class})
@ImportSecurityConfig
class ReviewControllerTest {

    private static final ReviewResponse REVIEW = new ReviewResponse(7L, 3L, 4, "Hay",
            Instant.parse("2026-12-02T03:00:00Z"), Instant.parse("2026-12-02T03:00:00Z"),
            new ReviewResponse.Member(5L, "Nguyễn Văn An"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReviewService reviewService;

    @MockitoBean
    private WishlistService wishlistService;

    @Test
    void anyoneReadsTheReviewsWithTheAverage() throws Exception {
        when(reviewService.list(any(), any()))
                .thenReturn(new ReviewPageResponse(List.of(REVIEW), 0, 20, 1, 1, 4.0));

        mockMvc.perform(get("/api/v1/books/3/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(7))
                .andExpect(jsonPath("$.content[0].bookId").value(3))
                .andExpect(jsonPath("$.content[0].rating").value(4))
                .andExpect(jsonPath("$.content[0].comment").value("Hay"))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-02T03:00:00Z"))
                .andExpect(jsonPath("$.content[0].member.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.averageRating").value(4.0));
        verify(reviewService).list(3L, PageRequest.of(0, 20));
    }

    @Test
    @WithLibraryUser(id = 5, role = Role.MEMBER)
    void aMemberPostsAReview() throws Exception {
        when(reviewService.create(any(), any(), any())).thenReturn(REVIEW);

        mockMvc.perform(post("/api/v1/books/3/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 4, \"comment\": \"Hay\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));
        verify(reviewService).create(3L, new ReviewRequest(4, "Hay"), new CurrentUser(5L, Role.MEMBER));
    }

    @Test
    @WithLibraryUser(id = 5, role = Role.MEMBER)
    void aRatingOutside1To5OrALongCommentIs400() throws Exception {
        mockMvc.perform(post("/api/v1/books/3/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("rating"));
        mockMvc.perform(post("/api/v1/books/3/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("rating"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be between 1 and 5"));
        String longComment = "x".repeat(2001);
        mockMvc.perform(put("/api/v1/reviews/7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 3, \"comment\": \"" + longComment + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("comment"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("size must be at most 2000"));
        verifyNoInteractions(reviewService);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void staffCannotPostAReview() throws Exception {
        mockMvc.perform(post("/api/v1/books/3/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 4}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(reviewService);
    }

    @Test
    void anonymousCannotWrite() throws Exception {
        mockMvc.perform(post("/api/v1/books/3/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 4}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(delete("/api/v1/reviews/7")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/me/wishlist/3")).andExpect(status().isUnauthorized());
        verifyNoInteractions(reviewService, wishlistService);
    }

    @Test
    @WithLibraryUser(id = 5, role = Role.MEMBER)
    void serviceErrorsKeepTheirCode() throws Exception {
        when(reviewService.create(any(), any(), any())).thenThrow(
                ApiException.forbidden("REVIEW_NOT_BORROWED", "You can only review books you have borrowed"));
        mockMvc.perform(post("/api/v1/books/3/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 4}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_BORROWED"));

        when(reviewService.update(any(), any(), any())).thenThrow(
                ApiException.notFound("REVIEW_NOT_FOUND", "Review not found", Map.of("id", 9)));
        mockMvc.perform(put("/api/v1/reviews/9").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 4}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"))
                .andExpect(jsonPath("$.params.id").value(9));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void staffDeletesAReview() throws Exception {
        mockMvc.perform(delete("/api/v1/reviews/7")).andExpect(status().isNoContent());
        verify(reviewService).delete(7L, new CurrentUser(2L, Role.LIBRARIAN));
    }

    @Test
    @WithLibraryUser(id = 5, role = Role.MEMBER)
    void aMemberAddsAndRemovesWishlistBooks() throws Exception {
        mockMvc.perform(put("/api/v1/me/wishlist/3")).andExpect(status().isNoContent());
        verify(wishlistService).add(eq(3L), eq(new CurrentUser(5L, Role.MEMBER)));
        mockMvc.perform(delete("/api/v1/me/wishlist/3")).andExpect(status().isNoContent());
        verify(wishlistService).remove(3L, new CurrentUser(5L, Role.MEMBER));
    }

    @Test
    @WithLibraryUser(id = 5, role = Role.MEMBER)
    void aMemberListsTheWishlistAsBookSummaries() throws Exception {
        when(wishlistService.list(any())).thenReturn(List.of(new BookSummary(3L, "9780132350884",
                "Clean Code", List.of("Robert C. Martin"), null, 1L, "en", 2008, 1, 2, "A-01-3", 0, 4.5, 2)));

        mockMvc.perform(get("/api/v1/me/wishlist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].authors[0]").value("Robert C. Martin"))
                .andExpect(jsonPath("$[0].availableCopies").value(1))
                .andExpect(jsonPath("$[0].totalCopies").value(2))
                .andExpect(jsonPath("$[0].shelfLocation").value("A-01-3"))
                .andExpect(jsonPath("$[0].averageRating").value(4.5));
        verify(wishlistService).list(new CurrentUser(5L, Role.MEMBER));
    }

    @Test
    void anonymousHasNoWishlist() throws Exception {
        mockMvc.perform(get("/api/v1/me/wishlist")).andExpect(status().isUnauthorized());
        verifyNoInteractions(wishlistService);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void theWishlistIsForMembers() throws Exception {
        mockMvc.perform(get("/api/v1/me/wishlist")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/me/wishlist/3")).andExpect(status().isForbidden());
        verifyNoInteractions(wishlistService);
    }
}
