package com.library.catalog.repository;

import com.library.catalog.entity.Publisher;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublisherRepository extends JpaRepository<Publisher, Long> {

    List<Publisher> findAllByOrderByIdAsc();

    /**
     * A publisher with this name exists. The column collation ignores case and accents, as the unique key
     * {@code uk_publishers_name} does.
     */
    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);
}
