package com.library.catalog.repository;

import com.library.catalog.entity.Author;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthorRepository extends JpaRepository<Author, Long> {

    /**
     * Authors whose name contains {@code pattern} (a LIKE pattern; the column collation ignores case and
     * accents), in id order.
     */
    @Query("select a from Author a where a.name like :pattern escape '!' order by a.id")
    List<Author> findByNameLike(@Param("pattern") String pattern, Pageable pageable);

    List<Author> findAllByOrderByIdAsc(Pageable pageable);
}
