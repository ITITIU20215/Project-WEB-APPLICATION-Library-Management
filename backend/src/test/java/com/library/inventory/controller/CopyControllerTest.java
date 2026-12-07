package com.library.inventory.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.ApiException;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.service.CopyReadService;
import com.library.inventory.service.CopyWriteService;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** R-03: copies are for staff, although other {@code GET /books/**} requests are public. */
@WebMvcTest(CopyController.class)
@ImportSecurityConfig
class CopyControllerTest {

    private static final CopyResponse COPY = new CopyResponse(7L, "LIB-0001-2", CopyStatus.AVAILABLE, "A-01-2",
            LocalDate.of(2025, 1, 15), new CopyResponse.BookRef(1L, "Clean Code", "9780132350884"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CopyReadService readService;

    @MockitoBean
    private CopyWriteService writeService;

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianListsABooksCopies() throws Exception {
        when(readService.listByBook(1L)).thenReturn(List.of(COPY));

        mockMvc.perform(get("/api/v1/books/1/copies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].barcode").value("LIB-0001-2"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].acquiredAt").value("2025-01-15"))
                .andExpect(jsonPath("$[0].book.isbn").value("9780132350884"));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminLooksUpABarcode() throws Exception {
        when(readService.findByBarcode("lib-0001-2")).thenReturn(COPY);

        mockMvc.perform(get("/api/v1/copies/barcode/lib-0001-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.book.title").value("Clean Code"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void anUnknownBarcodeIs404WithTheCode() throws Exception {
        when(readService.findByBarcode("X")).thenThrow(ApiException.notFound("COPY_NOT_FOUND", "Copy not found",
                Map.of("barcode", "X")));

        mockMvc.perform(get("/api/v1/copies/barcode/X"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COPY_NOT_FOUND"))
                .andExpect(jsonPath("$.params.barcode").value("X"));
    }

    @Test
    @WithLibraryUser(id = 3, role = Role.MEMBER)
    void aMemberIs403() throws Exception {
        mockMvc.perform(get("/api/v1/books/1/copies")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/copies/barcode/LIB-0001-2")).andExpect(status().isForbidden());
        verifyNoInteractions(readService);
    }

    @Test
    void aGuestIs401() throws Exception {
        mockMvc.perform(get("/api/v1/books/1/copies")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/copies/barcode/LIB-0001-2")).andExpect(status().isUnauthorized());
        verifyNoInteractions(readService);
    }
}
