package com.library.search.query;

import com.library.catalog.entity.Author;
import com.library.catalog.entity.Book;
import com.library.catalog.entity.Category;
import com.library.circulation.entity.Loan;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookSort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * The catalog search query (F05) over {@code books}, their authors, categories, copies and loans.
 *
 * <p>Text matching relies on the tables' {@code utf8mb4_0900_ai_ci} collation, so it ignores case and
 * accents ("nguyen" finds "Nguyễn"). {@code %}, {@code _} and the escape character in the keyword are
 * matched literally.
 */
@Repository
public class BookSearchQuery {

    private static final char ESCAPE = '!';

    private final EntityManager entityManager;

    public BookSearchQuery(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** One page of matching books in {@code sort} order; the pageable's own sort is ignored. */
    public Page<Book> search(BookSearchCriteria criteria, BookSort sort, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        Specification<Book> spec = matching(criteria);

        CriteriaQuery<Book> query = cb.createQuery(Book.class);
        Root<Book> book = query.from(Book.class);
        query.select(book)
                .where(spec.toPredicate(book, query, cb))
                .orderBy(order(sort, criteria, book, query, cb));
        List<Book> content = entityManager.createQuery(query)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();

        CriteriaQuery<Long> count = cb.createQuery(Long.class);
        Root<Book> counted = count.from(Book.class);
        count.select(cb.count(counted)).where(spec.toPredicate(counted, count, cb));
        return PageableExecutionUtils.getPage(content, pageable,
                () -> entityManager.createQuery(count).getSingleResult());
    }

    /** Every filter that {@code criteria} sets, combined with AND. */
    static Specification<Book> matching(BookSearchCriteria criteria) {
        return (book, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (criteria.hasKeyword()) {
                where.add(matchesKeyword(criteria.q(), book, query, cb));
            }
            if (criteria.categoryId() != null) {
                Subquery<Long> inCategory = query.subquery(Long.class);
                Join<Book, Category> category = inCategory.correlate(book).join("categories");
                inCategory.select(category.get("id")).where(cb.equal(category.get("id"), criteria.categoryId()));
                where.add(cb.exists(inCategory));
            }
            if (criteria.authorId() != null) {
                Subquery<Long> byAuthor = query.subquery(Long.class);
                Join<Book, Author> author = byAuthor.correlate(book).join("authors");
                byAuthor.select(author.get("id")).where(cb.equal(author.get("id"), criteria.authorId()));
                where.add(cb.exists(byAuthor));
            }
            if (criteria.language() != null) {
                where.add(cb.equal(book.get("language"), criteria.language()));
            }
            if (criteria.available()) {
                Subquery<Long> availableCopy = query.subquery(Long.class);
                Root<BookCopy> copy = availableCopy.from(BookCopy.class);
                availableCopy.select(copy.get("id")).where(
                        cb.equal(copy.get("book"), book),
                        cb.equal(copy.get("status"), CopyStatus.AVAILABLE));
                where.add(cb.exists(availableCopy));
            }
            // publication_year is a SMALLINT: clamp, so a huge year cannot wrap around when bound.
            if (criteria.yearFrom() != null) {
                where.add(cb.greaterThanOrEqualTo(book.get("publicationYear"), toShort(criteria.yearFrom())));
            }
            if (criteria.yearTo() != null) {
                where.add(cb.lessThanOrEqualTo(book.get("publicationYear"), toShort(criteria.yearTo())));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private static Predicate matchesKeyword(String q, Root<Book> book, CriteriaQuery<?> query,
            CriteriaBuilder cb) {
        String contains = "%" + escapeLike(q) + "%";
        Subquery<Long> byAuthorName = query.subquery(Long.class);
        Join<Book, Author> author = byAuthorName.correlate(book).join("authors");
        byAuthorName.select(author.get("id")).where(cb.like(author.get("name"), contains, ESCAPE));
        return cb.or(
                cb.equal(book.get("isbn"), normalizeIsbn(q)),
                cb.like(book.get("title"), contains, ESCAPE),
                cb.like(book.get("subtitle"), contains, ESCAPE),
                cb.exists(byAuthorName));
    }

    private static List<Order> order(BookSort sort, BookSearchCriteria criteria, Root<Book> book,
            CriteriaQuery<?> query, CriteriaBuilder cb) {
        Order idAsc = cb.asc(book.get("id"));
        return switch (sort) {
            case RELEVANCE -> criteria.hasKeyword()
                    ? List.of(cb.desc(relevance(criteria.q(), book, cb)), idAsc)
                    : List.of(idAsc);
            case TITLE -> List.of(cb.asc(book.get("title")), idAsc);
            // MySQL puts NULL last in a descending sort.
            case PUBLICATION_YEAR -> List.of(cb.desc(book.get("publicationYear")), idAsc);
            case POPULARITY -> List.of(cb.desc(loanCount(book, query, cb)), idAsc);
            case CREATED_AT -> List.of(cb.desc(book.get("createdAt")), cb.desc(book.get("id")));
        };
    }

    /** 4 ISBN, 3 title starts with the keyword, 2 title or subtitle contains it, 1 author only. */
    private static Expression<Integer> relevance(String q, Root<Book> book, CriteriaBuilder cb) {
        String escaped = escapeLike(q);
        return cb.<Integer>selectCase()
                .when(cb.equal(book.get("isbn"), normalizeIsbn(q)), 4)
                .when(cb.like(book.get("title"), escaped + "%", ESCAPE), 3)
                .when(cb.or(
                        cb.like(book.get("title"), "%" + escaped + "%", ESCAPE),
                        cb.like(book.get("subtitle"), "%" + escaped + "%", ESCAPE)), 2)
                .otherwise(1);
    }

    private static Expression<Long> loanCount(Root<Book> book, CriteriaQuery<?> query, CriteriaBuilder cb) {
        Subquery<Long> loans = query.subquery(Long.class);
        Root<Loan> loan = loans.from(Loan.class);
        loans.select(cb.count(loan)).where(cb.equal(loan.get("copy").get("book"), book));
        return loans;
    }

    /** ISBNs are stored without hyphens; people type them with hyphens or spaces. */
    static String normalizeIsbn(String q) {
        return q.replaceAll("[-\\s]", "");
    }

    static String escapeLike(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c == ESCAPE || c == '%' || c == '_') {
                out.append(ESCAPE);
            }
            out.append(c);
        }
        return out.toString();
    }

    private static short toShort(int year) {
        return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, year));
    }
}
