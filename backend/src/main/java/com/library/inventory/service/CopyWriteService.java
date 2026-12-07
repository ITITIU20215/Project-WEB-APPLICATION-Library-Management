package com.library.inventory.service;

import static com.library.inventory.service.CopyReadService.normalizeBarcode;

import com.library.audit.service.AuditService;
import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.common.ValidationException;
import com.library.inventory.dto.AddCopiesRequest;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.dto.UpdateCopyRequest;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F04 copy writes (staff): add a batch, edit, change the status by hand, delete. Errors as in the mock. */
@Service
@Transactional
public class CopyWriteService {

    /**
     * F04 BR-3: the only status changes made by hand. {@code ON_LOAN} and {@code ON_HOLD} are set by checkout
     * and holds; {@code LOST} and {@code WITHDRAWN} are final.
     */
    static final Map<CopyStatus, Set<CopyStatus>> MANUAL = Map.of(
            CopyStatus.AVAILABLE, EnumSet.of(CopyStatus.DAMAGED, CopyStatus.WITHDRAWN, CopyStatus.LOST),
            CopyStatus.DAMAGED, EnumSet.of(CopyStatus.AVAILABLE),
            CopyStatus.ON_LOAN, EnumSet.of(CopyStatus.LOST));

    private static final String STATUS_NAMES = Arrays.stream(CopyStatus.values()).map(Enum::name)
            .collect(Collectors.joining(", "));

    private final BookCopyRepository copies;
    private final BookRepository books;
    private final AuditService audit;
    private final LibraryTime time;

    public CopyWriteService(BookCopyRepository copies, BookRepository books, AuditService audit, LibraryTime time) {
        this.copies = copies;
        this.books = books;
        this.audit = audit;
        this.time = time;
    }

    /**
     * Adds the copies as {@code AVAILABLE} (BR-2), all or none. Barcodes are stored trimmed and upper-case.
     *
     * @throws ApiException {@code 404 BOOK_NOT_FOUND}, {@code 400 DUPLICATE_BARCODE} (twice in the request),
     *         {@code 409 BARCODE_EXISTS} (the first one already used)
     */
    public List<CopyResponse> add(Long bookId, AddCopiesRequest request) {
        Book book = books.require(bookId);
        List<String> barcodes = request.copies().stream().map(item -> normalizeBarcode(item.barcode())).toList();
        Set<String> seen = new HashSet<>();
        for (String barcode : barcodes) {
            if (!seen.add(barcode)) {
                throw ApiException.badRequest("DUPLICATE_BARCODE",
                        "Barcode " + barcode + " appears twice in the request", Map.of("barcode", barcode));
            }
        }
        Set<String> taken = copies.findBarcodesIn(barcodes).stream().map(CopyReadService::normalizeBarcode)
                .collect(Collectors.toSet());
        barcodes.stream().filter(taken::contains).findFirst().ifPresent(barcode -> {
            throw barcodeExists(barcode);
        });

        LocalDate today = time.today();
        List<BookCopy> created = request.copies().stream().map(item -> {
            BookCopy copy = new BookCopy();
            copy.setBook(book);
            copy.setBarcode(normalizeBarcode(item.barcode()));
            copy.setLocation(trimToNull(item.location()));
            copy.setAcquiredAt(item.acquiredAt() != null ? item.acquiredAt() : today);
            return copy;
        }).toList();
        try {
            copies.saveAllAndFlush(created);
        } catch (DataIntegrityViolationException e) {
            // Another librarian saved one of these barcodes in the meantime.
            throw barcodeExists(String.join(", ", barcodes));
        }
        return created.stream().map(CopyResponse::from).toList();
    }

    /**
     * Sets the location (blank clears it) and, when given, the date acquired.
     *
     * @throws ApiException {@code 404 COPY_NOT_FOUND}
     */
    public CopyResponse update(Long id, UpdateCopyRequest request) {
        BookCopy copy = require(id);
        copy.setLocation(trimToNull(request.location()));
        if (request.acquiredAt() != null) {
            copy.setAcquiredAt(request.acquiredAt());
        }
        return CopyResponse.from(copy);
    }

    /**
     * Changes the status by hand (BR-3) and records {@code COPY_STATUS_CHANGED}. The same status again changes
     * nothing. Marking an {@code ON_LOAN} copy {@code LOST} leaves its loan as it is (BR-4).
     *
     * @throws ApiException {@code 404 COPY_NOT_FOUND}, {@code 409 COPY_STATUS_NOT_ALLOWED}
     * @throws ValidationException an unknown status
     */
    public CopyResponse changeStatus(Long id, String status) {
        BookCopy copy = copies.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
        CopyStatus to = parseStatus(status);
        CopyStatus from = copy.getStatus();
        if (from == to) {
            return CopyResponse.from(copy);
        }
        if (!MANUAL.getOrDefault(from, Set.of()).contains(to)) {
            throw ApiException.conflict("COPY_STATUS_NOT_ALLOWED",
                    "A copy cannot go from " + from + " to " + to + " by hand",
                    Map.of("from", from.name(), "to", to.name()));
        }
        copy.setStatus(to);
        copies.flush();
        audit.record("COPY_STATUS_CHANGED", "COPY", copy.getId(),
                Map.of("barcode", copy.getBarcode(), "from", from.name(), "to", to.name()));
        return CopyResponse.from(copy);
    }

    /**
     * Deletes a copy that was never lent or held (BR-6), to fix a typo.
     *
     * @throws ApiException {@code 404 COPY_NOT_FOUND}, {@code 409 COPY_HAS_LOANS}
     */
    public void delete(Long id) {
        BookCopy copy = require(id);
        if (copies.hasLoans(copy.getId()) || copies.hasHolds(copy.getId())) {
            throw hasLoans(copy);
        }
        try {
            copies.delete(copy);
            copies.flush();
        } catch (DataIntegrityViolationException e) {
            // Lent or held at the same moment.
            throw hasLoans(copy);
        }
    }

    private BookCopy require(Long id) {
        return copies.findById(id).orElseThrow(() -> notFound(id));
    }

    private static CopyStatus parseStatus(String status) {
        try {
            return CopyStatus.valueOf(status == null ? "" : status);
        } catch (IllegalArgumentException e) {
            throw ValidationException.of("status", "must be one of " + STATUS_NAMES);
        }
    }

    private static ApiException notFound(Long id) {
        return ApiException.notFound("COPY_NOT_FOUND", "Copy not found", Map.of("id", id));
    }

    private static ApiException barcodeExists(String barcode) {
        return ApiException.conflict("BARCODE_EXISTS", "Barcode " + barcode + " already exists",
                Map.of("barcode", barcode));
    }

    private static ApiException hasLoans(BookCopy copy) {
        return ApiException.conflict("COPY_HAS_LOANS", "This copy has loans and cannot be deleted",
                Map.of("barcode", copy.getBarcode()));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
