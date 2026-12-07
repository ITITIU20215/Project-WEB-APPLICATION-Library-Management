package com.library.catalog.repository;

import com.library.catalog.entity.Book;
import com.library.common.ApiException;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<Book, Long> {

    Optional<Book> findByIsbn(String isbn);

    boolean existsByIsbn(String isbn);

    /** The book with this id; {@code 404 BOOK_NOT_FOUND} with the id when there is none (as the mock). */
    default Book require(Long id) {
        return findById(id).orElseThrow(() -> ApiException.notFound("BOOK_NOT_FOUND", "Book not found",
                Map.of("id", id)));
    }
}
