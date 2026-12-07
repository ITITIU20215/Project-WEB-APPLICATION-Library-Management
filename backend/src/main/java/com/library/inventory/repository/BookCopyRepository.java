package com.library.inventory.repository;

import com.library.inventory.entity.BookCopy;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

    Optional<BookCopy> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);

    /** The book has a copy in any status (F03 BR-3: such a book cannot be deleted). */
    boolean existsByBookId(Long bookId);

    /** The copy with its book, for {@code GET /copies/barcode/{barcode}}. */
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.barcode = :barcode")
    Optional<BookCopy> findWithBookByBarcode(@Param("barcode") String barcode);

    /** A book's copies in id order, with the book. */
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.book.id = :bookId ORDER BY c.id")
    List<BookCopy> findAllWithBookByBookId(@Param("bookId") Long bookId);
}
