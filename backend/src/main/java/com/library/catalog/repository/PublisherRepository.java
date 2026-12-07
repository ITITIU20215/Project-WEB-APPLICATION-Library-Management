package com.library.catalog.repository;

import com.library.catalog.entity.Publisher;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublisherRepository extends JpaRepository<Publisher, Long> {

    List<Publisher> findAllByOrderByIdAsc();
}
