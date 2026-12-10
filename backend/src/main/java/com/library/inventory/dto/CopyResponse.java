package com.library.inventory.dto;

import com.library.catalog.entity.Book;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import java.time.LocalDate;

/** A copy as the F04 endpoints return it, with its book's id, title and ISBN (the mock's {@code toCopyResponse}). */
public record CopyResponse(Long id, String barcode, CopyStatus status, String location, LocalDate acquiredAt,
        BookRef book) {

    /** The copy's book: {@code { id, title, isbn }}. */
    public record BookRef(Long id, String title, String isbn) {
    }

    public static CopyResponse from(BookCopy copy) {
        Book book = copy.getBook();
        return new CopyResponse(copy.getId(), copy.getBarcode(), copy.getStatus(), copy.getLocation(),
                copy.getAcquiredAt(), new BookRef(book.getId(), book.getTitle(), book.getIsbn()));
    }
}
