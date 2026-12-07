package com.library.catalog.service;

import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookStats;
import com.library.catalog.dto.BookSummary;
import com.library.catalog.dto.NamedRef;
import com.library.catalog.entity.Author;
import com.library.catalog.entity.Book;
import com.library.catalog.entity.Category;
import com.library.catalog.query.BookStatsQuery;
import com.library.review.dto.BookRating;
import com.library.review.query.BookRatingQuery;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns books into {@link BookSummary} rows or a {@link BookDetail}, with their copy counts, shelf, queue
 * and rating, in a fixed number of queries whatever the list size. Used by the book list and detail (F03),
 * the search (F05) and the wishlist (F12).
 */
@Component
@Transactional(readOnly = true)
public class BookSummaries {

    private final BookStatsQuery statsQuery;
    private final BookRatingQuery ratingQuery;

    public BookSummaries(BookStatsQuery statsQuery, BookRatingQuery ratingQuery) {
        this.statsQuery = statsQuery;
        this.ratingQuery = ratingQuery;
    }

    /** One summary per book, in the same order. */
    public List<BookSummary> of(List<Book> books) {
        List<Long> ids = books.stream().map(Book::getId).toList();
        Map<Long, BookStats> stats = statsQuery.statsOf(ids);
        Map<Long, List<String>> authors = statsQuery.authorNamesOf(ids);
        Map<Long, Long> categories = statsQuery.firstCategoryOf(ids);
        Map<Long, BookRating> ratings = ratingQuery.forBooks(ids);
        return books.stream().map(book -> {
            Long id = book.getId();
            BookStats s = stats.getOrDefault(id, BookStats.NONE);
            BookRating r = ratings.getOrDefault(id, BookRating.NONE);
            return new BookSummary(id, book.getIsbn(), book.getTitle(), authors.getOrDefault(id, List.of()),
                    book.getCoverUrl(), categories.get(id), book.getLanguage(), year(book), s.availableCopies(),
                    s.totalCopies(), s.shelfLocation(), s.waitingCount(), r.averageRating(), r.reviewCount());
        }).toList();
    }

    /** The detail page's view of one book; authors and categories in id order. */
    public BookDetail detailOf(Book book) {
        Long id = book.getId();
        BookStats s = statsQuery.statsOf(List.of(id)).getOrDefault(id, BookStats.NONE);
        BookRating r = ratingQuery.forBooks(List.of(id)).getOrDefault(id, BookRating.NONE);
        List<NamedRef> authors = book.getAuthors().stream()
                .sorted(Comparator.comparing(Author::getId))
                .map(a -> new NamedRef(a.getId(), a.getName()))
                .toList();
        List<NamedRef> categories = book.getCategories().stream()
                .sorted(Comparator.comparing(Category::getId))
                .map(c -> new NamedRef(c.getId(), c.getName()))
                .toList();
        NamedRef publisher = book.getPublisher() == null ? null
                : new NamedRef(book.getPublisher().getId(), book.getPublisher().getName());
        return new BookDetail(id, book.getIsbn(), book.getTitle(), book.getSubtitle(), year(book),
                book.getLanguage(), book.getPages(), book.getDescription(), book.getCoverUrl(),
                book.getCreatedAt() == null ? null : book.getCreatedAt().toInstant(ZoneOffset.UTC),
                book.getUpdatedAt() == null ? null : book.getUpdatedAt().toInstant(ZoneOffset.UTC),
                categories.isEmpty() ? null : categories.get(0).id(), authors, categories, publisher,
                s.availableCopies(), s.totalCopies(), s.shelfLocation(), s.waitingCount(), r.averageRating(),
                r.reviewCount());
    }

    private static Integer year(Book book) {
        Short year = book.getPublicationYear();
        return year == null ? null : year.intValue();
    }
}
