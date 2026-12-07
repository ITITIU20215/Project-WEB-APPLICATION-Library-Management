package com.library.catalog.repository;

import com.library.catalog.entity.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByIdAsc();

    /** {@code [categoryId, bookCount]} for each category that has books. */
    @Query("select c.id, count(b) from Book b join b.categories c group by c.id")
    List<Object[]> countBooksPerCategory();
}
