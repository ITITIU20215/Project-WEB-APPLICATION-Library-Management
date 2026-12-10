package com.library.review.service;

import com.library.catalog.dto.BookSummary;
import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.catalog.service.BookSummaries;
import com.library.common.ApiException;
import com.library.common.security.CurrentUser;
import com.library.review.entity.WishlistItem;
import com.library.review.entity.WishlistItemId;
import com.library.review.repository.WishlistItemRepository;
import com.library.user.repository.UserRepository;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F12 wishlist: add and remove are idempotent, so the heart button can send them without checking first.
 * {@code GET /me/wishlist} returns {@code BookSummary} and comes with the catalog read DTOs (F03).
 */
@Service
@Transactional
public class WishlistService {

    private final WishlistItemRepository items;
    private final BookRepository books;
    private final UserRepository users;

    public WishlistService(WishlistItemRepository items, BookRepository books, UserRepository users) {
        this.items = items;
        this.books = books;
        this.users = users;
    }

    /** Adds the book; nothing happens if it is already there. Unknown book: 404. */
    public void add(Long bookId, CurrentUser me) {
        Book book = books.findById(bookId).orElseThrow(
                () -> ApiException.notFound("BOOK_NOT_FOUND", "Book not found", Map.of("id", bookId)));
        if (!items.existsById(new WishlistItemId(me.id(), bookId))) {
            items.save(new WishlistItem(users.getReferenceById(me.id()), book));
        }
    }

    /** Removes the book; nothing happens if it is not there (or does not exist). */
    public void remove(Long bookId, CurrentUser me) {
        items.findById(new WishlistItemId(me.id(), bookId)).ifPresent(items::delete);
    }
}
