package com.library.inventory.service;

import com.library.catalog.repository.BookRepository;
import com.library.common.ApiException;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.repository.BookCopyRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F04 reads (R-03): a book's copies and the barcode lookup used at the desk. */
@Service
@Transactional(readOnly = true)
public class CopyReadService {

    private final BookCopyRepository copies;
    private final BookRepository books;

    public CopyReadService(BookCopyRepository copies, BookRepository books) {
        this.copies = copies;
        this.books = books;
    }

    /** Every copy of the book, withdrawn ones too, in id order. @throws ApiException {@code 404 BOOK_NOT_FOUND} */
    public List<CopyResponse> listByBook(Long bookId) {
        books.require(bookId);
        return copies.findAllWithBookByBookId(bookId).stream().map(CopyResponse::from).toList();
    }

    /**
     * The copy with this barcode; scanners add spaces and the code is stored upper-case, so it is trimmed and
     * upper-cased first.
     *
     * @throws ApiException {@code 404 COPY_NOT_FOUND} with the normalised barcode
     */
    public CopyResponse findByBarcode(String barcode) {
        String code = normalizeBarcode(barcode);
        return copies.findWithBookByBarcode(code).map(CopyResponse::from)
                .orElseThrow(() -> ApiException.notFound("COPY_NOT_FOUND", "Copy not found",
                        Map.of("barcode", code)));
    }

    /** Trimmed and upper-cased, as barcodes are stored. */
    public static String normalizeBarcode(String barcode) {
        return barcode == null ? "" : barcode.trim().toUpperCase(Locale.ROOT);
    }
}
