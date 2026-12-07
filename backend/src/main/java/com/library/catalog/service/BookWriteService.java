package com.library.catalog.service;

import com.library.audit.service.AuditService;
import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookRequest;
import com.library.catalog.entity.Author;
import com.library.catalog.entity.Book;
import com.library.catalog.entity.Category;
import com.library.catalog.entity.Publisher;
import com.library.catalog.repository.AuthorRepository;
import com.library.catalog.repository.BookRepository;
import com.library.catalog.repository.CategoryRepository;
import com.library.catalog.repository.PublisherRepository;
import com.library.common.ApiException;
import com.library.common.FieldErrorItem;
import com.library.common.LibraryTime;
import com.library.common.ValidationException;
import com.library.common.validation.IsbnValidator;
import com.library.inventory.repository.BookCopyRepository;
import com.library.review.repository.WishlistItemRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F03 book writes (staff): create, edit and delete a book, with the mock's errors. */
@Service
@Transactional
public class BookWriteService {

    /** The earliest publication year accepted (F03 BR-6). */
    static final int MIN_YEAR = 1450;

    private final BookRepository books;
    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final PublisherRepository publishers;
    private final BookCopyRepository copies;
    private final WishlistItemRepository wishlist;
    private final BookSummaries summaries;
    private final AuditService audit;
    private final LibraryTime time;

    public BookWriteService(BookRepository books, AuthorRepository authors, CategoryRepository categories,
            PublisherRepository publishers, BookCopyRepository copies, WishlistItemRepository wishlist,
            BookSummaries summaries, AuditService audit, LibraryTime time) {
        this.books = books;
        this.authors = authors;
        this.categories = categories;
        this.publishers = publishers;
        this.copies = copies;
        this.wishlist = wishlist;
        this.summaries = summaries;
        this.audit = audit;
        this.time = time;
    }

    /**
     * @throws ValidationException a year out of range, or an author, category or publisher that does not exist
     * @throws ApiException {@code 409 ISBN_EXISTS}
     */
    public BookDetail create(BookRequest request) {
        Book book = new Book();
        apply(book, request);
        return summaries.detailOf(save(book));
    }

    /**
     * @throws ApiException {@code 404 BOOK_NOT_FOUND}, {@code 409 ISBN_EXISTS}
     * @throws ValidationException as for {@link #create}
     */
    public BookDetail update(Long id, BookRequest request) {
        Book book = books.require(id);
        apply(book, request);
        return summaries.detailOf(save(book));
    }

    /**
     * Deletes a book that has no copies (F03 BR-3), takes it off every wishlist and records
     * {@code BOOK_DELETED}.
     *
     * @throws ApiException {@code 404 BOOK_NOT_FOUND}, {@code 409 BOOK_HAS_COPIES}
     */
    public void delete(Long id) {
        Book book = books.require(id);
        if (copies.existsByBookId(book.getId())) {
            throw ApiException.conflict("BOOK_HAS_COPIES", "Remove or withdraw its copies first",
                    Map.of("id", book.getId()));
        }
        wishlist.deleteByBookId(book.getId());
        books.delete(book);
        books.flush();
        audit.record("BOOK_DELETED", "BOOK", book.getId(),
                Map.of("isbn", book.getIsbn(), "title", book.getTitle()));
    }

    /**
     * Copies the request onto the book, after the checks Bean Validation cannot do and the ISBN check. The
     * checks run before the book changes, so their queries do not flush a half-edited book.
     */
    private void apply(Book book, BookRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        Integer year = request.publicationYear();
        int thisYear = time.today().getYear();
        if (year != null && (year < MIN_YEAR || year > thisYear)) {
            errors.add(new FieldErrorItem("publicationYear",
                    "must be between " + MIN_YEAR + " and " + thisYear));
        }
        Set<Author> bookAuthors = resolve(request.authorIds(), authors::findAllById, Author::getId,
                "authorIds", "Author", errors);
        Set<Category> bookCategories = resolve(request.categoryIds(), categories::findAllById,
                Category::getId, "categoryIds", "Category", errors);
        Publisher publisher = null;
        if (request.publisherId() != null) {
            Optional<Publisher> found = publishers.findById(request.publisherId());
            if (found.isEmpty()) {
                errors.add(new FieldErrorItem("publisherId", "Publisher " + request.publisherId() + " not found"));
            }
            publisher = found.orElse(null);
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        String isbn = IsbnValidator.normalize(request.isbn());
        assertIsbnFree(isbn, book.getId());
        book.setIsbn(isbn);
        book.setTitle(request.title().trim());
        book.setSubtitle(BookRequest.trimToNull(request.subtitle()));
        book.setPublisher(publisher);
        book.setPublicationYear(year == null ? null : year.shortValue());
        book.setLanguage(BookRequest.trimToNull(request.language()));
        book.setPages(request.pages());
        book.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description());
        book.setCoverUrl(BookRequest.trimToNull(request.coverUrl()));
        book.getAuthors().clear();
        book.getAuthors().addAll(bookAuthors);
        book.getCategories().clear();
        book.getCategories().addAll(bookCategories);
    }

    /**
     * The entities for {@code ids}, in the order given and without repeats. The first id that does not
     * exist is reported on {@code field}, as the mock does ("Author 99 not found").
     */
    private static <T> Set<T> resolve(List<Long> ids, Function<Set<Long>, List<T>> load, Function<T, Long> idOf,
            String field, String label, List<FieldErrorItem> errors) {
        Set<Long> wanted = ids.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (wanted.isEmpty()) {
            errors.add(new FieldErrorItem(field, "must not be empty"));
            return Set.of();
        }
        Map<Long, T> found = load.apply(wanted).stream().collect(Collectors.toMap(idOf, Function.identity()));
        Optional<Long> missing = wanted.stream().filter(id -> !found.containsKey(id)).findFirst();
        if (missing.isPresent()) {
            errors.add(new FieldErrorItem(field, label + " " + missing.get() + " not found"));
            return Set.of();
        }
        return wanted.stream().map(found::get).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private void assertIsbnFree(String isbn, Long exceptId) {
        boolean taken = exceptId == null ? books.existsByIsbn(isbn) : books.existsByIsbnAndIdNot(isbn, exceptId);
        if (taken) {
            throw isbnExists(isbn);
        }
    }

    /** Saves and flushes, so a duplicate ISBN saved at the same moment is still a {@code 409 ISBN_EXISTS}. */
    private Book save(Book book) {
        try {
            return books.saveAndFlush(book);
        } catch (DataIntegrityViolationException e) {
            throw isbnExists(book.getIsbn());
        }
    }

    private static ApiException isbnExists(String isbn) {
        return ApiException.conflict("ISBN_EXISTS", "A book with this ISBN already exists", Map.of("isbn", isbn));
    }
}
