package com.library.inventory.controller;

import com.library.inventory.dto.AddCopiesRequest;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.dto.CopyStatusRequest;
import com.library.inventory.dto.UpdateCopyRequest;
import com.library.inventory.service.CopyReadService;
import com.library.inventory.service.CopyWriteService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** F04 copies, for Librarians and Admins only. */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
public class CopyController {

    private final CopyReadService readService;
    private final CopyWriteService writeService;

    public CopyController(CopyReadService readService, CopyWriteService writeService) {
        this.readService = readService;
        this.writeService = writeService;
    }

    /** Staff only, although other {@code GET /books/**} requests are public. */
    @GetMapping("/books/{bookId}/copies")
    public List<CopyResponse> listByBook(@PathVariable Long bookId) {
        return readService.listByBook(bookId);
    }

    @PostMapping("/books/{bookId}/copies")
    @ResponseStatus(HttpStatus.CREATED)
    public List<CopyResponse> add(@PathVariable Long bookId, @Valid @RequestBody AddCopiesRequest request) {
        return writeService.add(bookId, request);
    }

    @GetMapping("/copies/barcode/{barcode}")
    public CopyResponse findByBarcode(@PathVariable String barcode) {
        return readService.findByBarcode(barcode);
    }

    @PutMapping("/copies/{id}")
    public CopyResponse update(@PathVariable Long id, @Valid @RequestBody UpdateCopyRequest request) {
        return writeService.update(id, request);
    }

    @PatchMapping("/copies/{id}/status")
    public CopyResponse changeStatus(@PathVariable Long id, @RequestBody CopyStatusRequest request) {
        return writeService.changeStatus(id, request.status());
    }

    @DeleteMapping("/copies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        writeService.delete(id);
    }
}
