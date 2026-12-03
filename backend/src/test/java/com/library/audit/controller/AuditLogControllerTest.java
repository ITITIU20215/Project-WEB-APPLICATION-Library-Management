package com.library.audit.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.audit.dto.AuditLogFilter;
import com.library.audit.dto.AuditLogResponse;
import com.library.audit.service.AuditLogService;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(AuditLogController.class)
@ImportSecurityConfig
class AuditLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuditLogService auditLogService;

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void adminGetsThePageWithEveryFilter() throws Exception {
        AuditLogResponse waived = new AuditLogResponse(9L, "FINE_WAIVED", "FINE", 4L,
                objectMapper.readTree("{\"amount\": 35000, \"reason\": \"Sick\"}"),
                Instant.parse("2026-12-03T02:00:00Z"), new AuditLogResponse.Actor(1L, "Admin"));
        AuditLogResponse expired = new AuditLogResponse(8L, "HOLD_EXPIRED", "RESERVATION", 3L, null,
                Instant.parse("2026-12-02T17:00:00Z"), null);
        when(auditLogService.search(any(), any())).thenReturn(new PageResponse<>(List.of(waived, expired), 1, 2, 4, 2));

        mockMvc.perform(get("/api/v1/audit-logs").param("actorId", "1").param("action", "FINE_WAIVED")
                        .param("entityType", "FINE").param("entityId", "4").param("from", "2026-12-01")
                        .param("to", "2026-12-03").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("FINE_WAIVED"))
                .andExpect(jsonPath("$.content[0].details.amount").value(35000))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-03T02:00:00Z"))
                .andExpect(jsonPath("$.content[0].actor.fullName").value("Admin"))
                .andExpect(jsonPath("$.content[1].actor").isEmpty())
                .andExpect(jsonPath("$.content[1].details").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(4));
        verify(auditLogService).search(
                new AuditLogFilter(1L, "FINE_WAIVED", "FINE", 4L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3)),
                PageRequest.of(1, 2));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void pageSizeDefaultsTo20AndIsCappedAt100() throws Exception {
        when(auditLogService.search(any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/audit-logs")).andExpect(status().isOk());
        verify(auditLogService).search(new AuditLogFilter(null, null, null, null, null, null), PageRequest.of(0, 20));

        mockMvc.perform(get("/api/v1/audit-logs").param("size", "500")).andExpect(status().isOk());
        verify(auditLogService).search(any(), eq(PageRequest.of(0, 100)));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void librarianIs403() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs")).andExpect(status().isForbidden());
        verifyNoInteractions(auditLogService);
    }

    @Test
    @WithLibraryUser(id = 3, role = Role.MEMBER)
    void memberIs403() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs")).andExpect(status().isForbidden());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void anonymousIs401() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        verifyNoInteractions(auditLogService);
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void aBadDateOrIdIsAValidationError() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs").param("from", "03/12/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("from"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be a date (yyyy-MM-dd)"));
        mockMvc.perform(get("/api/v1/audit-logs").param("actorId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("actorId"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be a number"));
        verifyNoInteractions(auditLogService);
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anInvalidRangeFromTheServiceIs400WithItsCode() throws Exception {
        when(auditLogService.search(any(), any()))
                .thenThrow(ApiException.badRequest("INVALID_DATE_RANGE", "from must not be after to"));

        mockMvc.perform(get("/api/v1/audit-logs").param("from", "2026-12-03").param("to", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));
    }
}
