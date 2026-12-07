package com.library.catalog.query;

import com.library.catalog.dto.BookStats;
import com.library.inventory.entity.CopyStatus;
import com.library.reservation.entity.ReservationStatus;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

/**
 * What a list of books shows besides the book itself (R-01): copy counts, shelf, queue, author names and
 * category. A fixed number of queries per list, never one per book. Used through
 * {@link com.library.catalog.service.BookSummaries} by the book list and detail (F03), the search (F05) and
 * the wishlist (F12).
 *
 * <p>Rules, as in the frontend mock: {@code WITHDRAWN} copies do not count; available = {@code AVAILABLE}
 * copies; the shelf is that of an available copy, else of any copy still in the collection; the waiting
 * count is {@code PENDING} holds.
 */
@Repository
public class BookStatsQuery {

    private final EntityManager entityManager;

    public BookStatsQuery(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Every requested id is in the map; a book without copies or holds gets {@link BookStats#NONE}. */
    public Map<Long, BookStats> statsOf(Collection<Long> bookIds) {
        Map<Long, BookStats> result = new HashMap<>();
        if (bookIds.isEmpty()) {
            return result;
        }
        Map<Long, Copies> copies = new HashMap<>();
        List<Object[]> rows = entityManager.createQuery("""
                select c.book.id, c.status, c.location
                from BookCopy c
                where c.book.id in :ids and c.status <> :withdrawn
                order by c.id""", Object[].class)
                .setParameter("ids", bookIds)
                .setParameter("withdrawn", CopyStatus.WITHDRAWN)
                .getResultList();
        for (Object[] row : rows) {
            copies.computeIfAbsent((Long) row[0], id -> new Copies()).add((CopyStatus) row[1], (String) row[2]);
        }
        Map<Long, Long> waiting = new HashMap<>();
        entityManager.createQuery("""
                select r.book.id, count(r)
                from Reservation r
                where r.book.id in :ids and r.status = :pending
                group by r.book.id""", Object[].class)
                .setParameter("ids", bookIds)
                .setParameter("pending", ReservationStatus.PENDING)
                .getResultList()
                .forEach(row -> waiting.put((Long) row[0], (Long) row[1]));
        for (Long id : bookIds) {
            Copies c = copies.getOrDefault(id, new Copies());
            result.put(id, new BookStats(c.available, c.total, c.shelf(), waiting.getOrDefault(id, 0L)));
        }
        return result;
    }

    /** Author names per book, in author id order; a book without authors is missing from the map. */
    public Map<Long, List<String>> authorNamesOf(Collection<Long> bookIds) {
        Map<Long, List<String>> result = new HashMap<>();
        if (bookIds.isEmpty()) {
            return result;
        }
        entityManager.createQuery("""
                select b.id, a.name
                from Book b join b.authors a
                where b.id in :ids
                order by a.id""", Object[].class)
                .setParameter("ids", bookIds)
                .getResultList()
                .forEach(row -> result.computeIfAbsent((Long) row[0], id -> new ArrayList<>()).add((String) row[1]));
        return result;
    }

    /** The lowest category id per book; a book without categories is missing from the map. */
    public Map<Long, Long> firstCategoryOf(Collection<Long> bookIds) {
        Map<Long, Long> result = new HashMap<>();
        if (bookIds.isEmpty()) {
            return result;
        }
        entityManager.createQuery("""
                select b.id, min(c.id)
                from Book b join b.categories c
                where b.id in :ids
                group by b.id""", Object[].class)
                .setParameter("ids", bookIds)
                .getResultList()
                .forEach(row -> result.put((Long) row[0], (Long) row[1]));
        return result;
    }

    /** Copies of one book in id order, for the counts and the shelf. */
    private static final class Copies {
        long available;
        long total;
        String availableShelf;
        String anyShelf;

        void add(CopyStatus status, String location) {
            total++;
            boolean hasShelf = location != null && !location.isBlank();
            if (status == CopyStatus.AVAILABLE) {
                available++;
                if (hasShelf && availableShelf == null) {
                    availableShelf = location;
                }
            }
            if (hasShelf && anyShelf == null) {
                anyShelf = location;
            }
        }

        String shelf() {
            return availableShelf != null ? availableShelf : anyShelf;
        }
    }
}
