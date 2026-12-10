package com.library.inventory.repository;

import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

    Optional<BookCopy> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.barcode = :barcode")
    Optional<BookCopy> findByBarcodeForUpdate(@Param("barcode") String barcode);

    /** The book has a copy in any status (F03 BR-3: such a book cannot be deleted). */
    boolean existsByBookId(Long bookId);

    /** The copy with its book, for {@code GET /copies/barcode/{barcode}}. */
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.barcode = :barcode")
    Optional<BookCopy> findWithBookByBarcode(@Param("barcode") String barcode);

    /** A book's copies in id order, with the book. */
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.book.id = :bookId ORDER BY c.id")
    List<BookCopy> findAllWithBookByBookId(@Param("bookId") Long bookId);

    /** The copy with its book, locked until the transaction ends (status changes). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.id = :id")
    Optional<BookCopy> findByIdForUpdate(@Param("id") Long id);

    boolean existsByBookIdAndStatus(Long bookId, CopyStatus status);

    boolean existsByBookIdAndStatusNotIn(Long bookId, Collection<CopyStatus> statuses);

    /** Which of these barcodes are already used (F04 BR-1). */
    @Query("SELECT c.barcode FROM BookCopy c WHERE c.barcode IN :barcodes")
    List<String> findBarcodesIn(@Param("barcodes") Collection<String> barcodes);

    /** The copy was ever lent (F04 BR-6: it cannot be deleted). */
    @Query("SELECT CASE WHEN COUNT(l) > 0 THEN true ELSE false END FROM Loan l WHERE l.copy.id = :copyId")
    boolean hasLoans(@Param("copyId") Long copyId);

    /** A hold was ever assigned this copy (its row keeps the copy, so it cannot be deleted either). */
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM Reservation r WHERE r.copy.id = :copyId")
    boolean hasHolds(@Param("copyId") Long copyId);
}
