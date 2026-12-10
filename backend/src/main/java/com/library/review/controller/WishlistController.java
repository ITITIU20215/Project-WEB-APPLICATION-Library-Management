package com.library.review.controller;

import com.library.catalog.dto.BookSummary;
import com.library.common.security.CurrentUser;
import com.library.review.service.WishlistService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** F12 wishlist of the signed-in member. */
@RestController
@RequestMapping("/api/v1/me/wishlist")
@PreAuthorize("hasRole('MEMBER')")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public List<BookSummary> list(@AuthenticationPrincipal CurrentUser me) {
        return wishlistService.list(me);
    }

    @PutMapping("/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@PathVariable Long bookId, @AuthenticationPrincipal CurrentUser me) {
        wishlistService.add(bookId, me);
    }

    @DeleteMapping("/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long bookId, @AuthenticationPrincipal CurrentUser me) {
        wishlistService.remove(bookId, me);
    }
}
