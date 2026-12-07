package com.library.inventory.controller;

import com.library.inventory.dto.CopyResponse;
import com.library.inventory.service.CopyReadService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F04 copies, for Librarians and Admins only. */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
public class CopyController {

    private final CopyReadService readService;

    public CopyController(CopyReadService readService) {
        this.readService = readService;
    }

    /** Staff only, although other {@code GET /books/**} requests are public. */
    @GetMapping("/books/{bookId}/copies")
    public List<CopyResponse> listByBook(@PathVariable Long bookId) {
        return readService.listByBook(bookId);
    }

    @GetMapping("/copies/barcode/{barcode}")
    public CopyResponse findByBarcode(@PathVariable String barcode) {
        return readService.findByBarcode(barcode);
    }
}
