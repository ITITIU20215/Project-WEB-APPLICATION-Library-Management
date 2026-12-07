package com.library.catalog.service;

import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookSummary;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.entity.Book;
import com.library.catalog.repository.AuthorRepository;
import com.library.catalog.repository.BookRepository;
import com.library.catalog.repository.CategoryRepository;
import com.library.catalog.repository.PublisherRepository;
import com.library.common.ApiException;
import com.library.common.LikePatterns;
import com.library.common.PageResponse;
import com.library.common.Pageables;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F03 reads (R-02): the public book list and detail, authors, categories and publishers. */
@Service
@Transactional(readOnly = true)
public class CatalogReadService {

    /** Sorts {@code GET /books} accepts; without one the list is in id order, as in the mock. */
    static final List<String> BOOK_SORTS = List.of("id", "title", "publicationYear", "createdAt");

    /** {@code GET /authors} returns at most this many. */
    static final int AUTHOR_LIMIT = 50;

    private final BookRepository books;
    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final PublisherRepository publishers;
    private final BookSummaries summaries;

    public CatalogReadService(BookRepository books, AuthorRepository authors, CategoryRepository categories,
            PublisherRepository publishers, BookSummaries summaries) {
        this.books = books;
        this.authors = authors;
        this.categories = categories;
        this.publishers = publishers;
        this.summaries = summaries;
    }

    /** @throws ApiException {@code 400 INVALID_SORT} for a sort outside {@link #BOOK_SORTS} */
    public PageResponse<BookSummary> listBooks(Pageable pageable) {
        Page<Book> page = books.findAll(Pageables.withSort(pageable, BOOK_SORTS, Sort.by("id")));
        return PageResponse.from(new PageImpl<>(summaries.of(page.getContent()), page.getPageable(),
                page.getTotalElements()));
    }

    /** @throws ApiException {@code 404 BOOK_NOT_FOUND} */
    public BookDetail getBook(Long id) {
        return summaries.detailOf(books.require(id));
    }

    /** Up to 50 authors whose name contains {@code q} (case- and accent-insensitive), in id order. */
    public List<AuthorResponse> listAuthors(String q) {
        String pattern = LikePatterns.contains(q);
        PageRequest first = PageRequest.of(0, AUTHOR_LIMIT);
        return (pattern == null ? authors.findAllByOrderByIdAsc(first) : authors.findByNameLike(pattern, first))
                .stream().map(AuthorResponse::from).toList();
    }

    /** Every category in id order; with {@code withCounts}, each with its number of books. */
    public List<CategoryResponse> listCategories(boolean withCounts) {
        List<CategoryResponse> list = categories.findAllByOrderByIdAsc().stream()
                .map(CategoryResponse::from).toList();
        if (!withCounts) {
            return list;
        }
        Map<Long, Long> counts = new HashMap<>();
        categories.countBooksPerCategory().forEach(row -> counts.put((Long) row[0], (Long) row[1]));
        return list.stream().map(c -> c.withBookCount(counts.getOrDefault(c.id(), 0L))).toList();
    }

    public List<PublisherResponse> listPublishers() {
        return publishers.findAllByOrderByIdAsc().stream().map(PublisherResponse::from).toList();
    }
}
