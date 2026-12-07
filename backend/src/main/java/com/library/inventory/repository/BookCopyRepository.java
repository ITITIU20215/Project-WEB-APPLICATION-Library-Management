package com.library.inventory.repository;

import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM BookCopy c JOIN FETCH c.book WHERE c.id = :id")
    Optional<BookCopy> findByIdForUpdate(@Param("id") Long id);

    boolean existsByBookIdAndStatus(Long bookId, CopyStatus status);

    boolean existsByBookIdAndStatusNotIn(Long bookId, Collection<CopyStatus> statuses);
}
