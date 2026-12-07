package com.library.review.repository;

import com.library.catalog.entity.Book;
import com.library.review.entity.WishlistItem;
import com.library.review.entity.WishlistItemId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, WishlistItemId> {

    /** The member's wishlist books, the most recently added first. */
    @Query("""
            select w.book from WishlistItem w
            where w.member.id = :memberId
            order by w.createdAt desc, w.book.id desc""")
    List<Book> booksOf(@Param("memberId") Long memberId);

    /** Takes a book off every wishlist, before the book is deleted (F03). */
    @Modifying
    @Query("delete from WishlistItem w where w.book.id = :bookId")
    int deleteByBookId(@Param("bookId") Long bookId);
}
