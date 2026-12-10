package com.library.inventory.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.ApiException;
import com.library.inventory.dto.AddCopiesRequest;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.dto.UpdateCopyRequest;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** F04 writes: staff only, with the mock's validation messages and error codes. */
@WebMvcTest(CopyController.class)
@ImportSecurityConfig
class CopyWriteControllerTest {

    private static final CopyResponse COPY = new CopyResponse(61L, "LIB-0001-4", CopyStatus.AVAILABLE, "A-01-2",
            LocalDate.of(2026, 12, 8), new CopyResponse.BookRef(1L, "Clean Code", "9780132350884"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CopyReadService readService;

    @MockitoBean
    private CopyWriteService writeService;

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianAddsCopies() throws Exception {
        when(writeService.add(eq(1L), any())).thenReturn(List.of(COPY));

        mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"copies\": [{\"barcode\": \" lib-0001-4 \", \"location\": \"A-01-2\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].barcode").value("LIB-0001-4"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
        verify(writeService).add(1L, new AddCopiesRequest(
                List.of(new AddCopiesRequest.Item(" lib-0001-4 ", "A-01-2", null))));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void eachBadCopyIsAFieldErrorOnItsRow() throws Exception {
        String body = """
                {"copies": [{"barcode": "LIB-0001-4"}, {"barcode": "ab"}, {"barcode": "LIB 9", "location": "%s"}]}"""
                .formatted("x".repeat(51));

        mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("copies[1].barcode",
                        "copies[2].barcode", "copies[2].location")))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'copies[1].barcode')].message")
                        .value("3-50 characters: letters, digits or -"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'copies[2].location')].message")
                        .value("size must be at most 50"));
        verifyNoInteractions(writeService);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aBatchMustHaveOneToFiftyCopies() throws Exception {
        String many = "{\"copies\": [" + "{\"barcode\": \"LIB-X\"},".repeat(50) + "{\"barcode\": \"LIB-Y\"}]}";
        for (String body : List.of("{\"copies\": []}", "{}", many)) {
            mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("copies"))
                    .andExpect(jsonPath("$.fieldErrors[0].message").value("must have 1 to 50 items"));
        }
        verifyNoInteractions(writeService);
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void barcodeConflictsKeepTheirCode() throws Exception {
        when(writeService.add(eq(1L), any()))
                .thenThrow(ApiException.badRequest("DUPLICATE_BARCODE", "Barcode LIB-9 appears twice in the request",
                        Map.of("barcode", "LIB-9")))
                .thenThrow(ApiException.conflict("BARCODE_EXISTS", "Barcode LIB-0001-1 already exists",
                        Map.of("barcode", "LIB-0001-1")));
        String body = "{\"copies\": [{\"barcode\": \"LIB-9\"}]}";

        mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DUPLICATE_BARCODE"))
                .andExpect(jsonPath("$.params.barcode").value("LIB-9"));
        mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BARCODE_EXISTS"))
                .andExpect(jsonPath("$.params.barcode").value("LIB-0001-1"));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminEditsTheLocation() throws Exception {
        when(writeService.update(eq(61L), any())).thenReturn(COPY);

        mockMvc.perform(put("/api/v1/copies/61").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\": \"A-01-2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location").value("A-01-2"));
        verify(writeService).update(61L, new UpdateCopyRequest("A-01-2", null));

        mockMvc.perform(put("/api/v1/copies/61").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\": \"" + "x".repeat(51) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("location"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void statusChangesGoThroughTheService() throws Exception {
        when(writeService.changeStatus(61L, "DAMAGED")).thenReturn(COPY);
        mockMvc.perform(patch("/api/v1/copies/61/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DAMAGED\"}"))
                .andExpect(status().isOk());

        when(writeService.changeStatus(61L, "ON_LOAN")).thenThrow(ApiException.conflict("COPY_STATUS_NOT_ALLOWED",
                "A copy cannot go from AVAILABLE to ON_LOAN by hand", Map.of("from", "AVAILABLE", "to", "ON_LOAN")));
        mockMvc.perform(patch("/api/v1/copies/61/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ON_LOAN\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_STATUS_NOT_ALLOWED"))
                .andExpect(jsonPath("$.params.from").value("AVAILABLE"))
                .andExpect(jsonPath("$.params.to").value("ON_LOAN"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void deletingACopyAnswers204Or409() throws Exception {
        mockMvc.perform(delete("/api/v1/copies/61")).andExpect(status().isNoContent());
        verify(writeService).delete(61L);

        doThrow(ApiException.conflict("COPY_HAS_LOANS", "This copy has loans and cannot be deleted",
                Map.of("barcode", "LIB-0001-1"))).when(writeService).delete(1L);
        mockMvc.perform(delete("/api/v1/copies/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_HAS_LOANS"))
                .andExpect(jsonPath("$.params.barcode").value("LIB-0001-1"));
    }

    @Test
    @WithLibraryUser(id = 3, role = Role.MEMBER)
    void aMemberCannotChangeCopies() throws Exception {
        mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"copies\": [{\"barcode\": \"LIB-9\"}]}")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/copies/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/copies/1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"LOST\"}")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/copies/1")).andExpect(status().isForbidden());
        verifyNoInteractions(writeService);
    }

    @Test
    void aGuestMustSignIn() throws Exception {
        mockMvc.perform(post("/api/v1/books/1/copies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"copies\": [{\"barcode\": \"LIB-9\"}]}")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/copies/1")).andExpect(status().isUnauthorized());
        verifyNoInteractions(writeService);
    }
}
