package com.library.report.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.report.dto.ActiveMembersResponse;
import com.library.report.dto.CirculationResponse;
import com.library.report.dto.DashboardResponse;
import com.library.report.dto.OverdueRow;
import com.library.report.dto.ReportBook;
import com.library.report.dto.TopBookRow;
import com.library.report.service.ReportPeriodQuery;
import com.library.report.service.ReportService;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
@ImportSecurityConfig
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportService reportService;

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianGetsTheDashboard() throws Exception {
        when(reportService.dashboard()).thenReturn(new DashboardResponse(LocalDate.of(2026, 11, 20), 3, 1, 5, 2,
                1, 2, new BigDecimal("20000.00"), 24, 60));

        mockMvc.perform(get("/api/v1/reports/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-20"))
                .andExpect(jsonPath("$.checkoutsToday").value(3))
                .andExpect(jsonPath("$.overdueLoans").value(2))
                .andExpect(jsonPath("$.unpaidFines").value(20000))
                .andExpect(jsonPath("$.totalCopies").value(60));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianGetsTheOverdueListPagedWithoutTheSort() throws Exception {
        OverdueRow row = new OverdueRow(7L, new OverdueRow.Member(5L, "Nguyễn Văn An", "member1@library.local",
                "0901000002"), new ReportBook(2L, "Dế Mèn"), "LIB-0002-1", LocalDate.of(2026, 11, 15), 5,
                new BigDecimal("25000"));
        when(reportService.overdue(any())).thenReturn(new PageResponse<>(List.of(row), 1, 1, 2, 2));

        mockMvc.perform(get("/api/v1/reports/overdue").param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].loanId").value(7))
                .andExpect(jsonPath("$.content[0].member.phone").value("0901000002"))
                .andExpect(jsonPath("$.content[0].book.title").value("Dế Mèn"))
                .andExpect(jsonPath("$.content[0].daysOverdue").value(5))
                .andExpect(jsonPath("$.content[0].estimatedFine").value(25000))
                .andExpect(jsonPath("$.totalElements").value(2));
        verify(reportService).overdue(PageRequest.of(1, 1));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminGetsTheCirculationOfAMonth() throws Exception {
        when(reportService.circulation("2026-11")).thenReturn(new CirculationResponse("2026-11",
                List.of(new CirculationResponse.Day(LocalDate.of(2026, 11, 1), 2, 0)),
                new CirculationResponse.Totals(5, 1, 3, 2, new BigDecimal("30000.00"), new BigDecimal("14000.00"))));

        mockMvc.perform(get("/api/v1/reports/circulation").param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-11"))
                .andExpect(jsonPath("$.days[0].date").value("2026-11-01"))
                .andExpect(jsonPath("$.days[0].checkouts").value(2))
                .andExpect(jsonPath("$.totals.borrowers").value(2))
                .andExpect(jsonPath("$.totals.finesCollected").value(14000));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminGetsTopBooksAndActiveMembersForARange() throws Exception {
        ReportPeriodQuery range = new ReportPeriodQuery(null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        when(reportService.topBooks(range, 2)).thenReturn(List.of(new TopBookRow(1, new ReportBook(1L, "A"), 3)));
        when(reportService.activeMembers(range, PageRequest.of(0, 20))).thenReturn(new ActiveMembersResponse(1,
                new PageResponse<>(List.of(new ActiveMembersResponse.Row(
                        new ActiveMembersResponse.Member(5L, "An", "member1@library.local"), 3)), 0, 20, 1, 1)));

        mockMvc.perform(get("/api/v1/reports/top-books").param("from", "2026-11-01").param("to", "2026-11-30")
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rank").value(1))
                .andExpect(jsonPath("$[0].book.title").value("A"))
                .andExpect(jsonPath("$[0].loanCount").value(3));
        mockMvc.perform(get("/api/v1/reports/active-members").param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.members.content[0].member.email").value("member1@library.local"))
                .andExpect(jsonPath("$.members.content[0].loanCount").value(3));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void periodErrorsComeBackAs400() throws Exception {
        when(reportService.topBooks(new ReportPeriodQuery("2026-11", LocalDate.of(2026, 11, 1), null), null))
                .thenThrow(ApiException.badRequest("INVALID_PERIOD", "Give either month or from and to, not both"));
        when(reportService.activeMembers(any(), any())).thenThrow(ApiException.badRequest("PERIOD_TOO_LONG",
                "The period is longer than 366 days", Map.of("maxDays", 366)));

        mockMvc.perform(get("/api/v1/reports/top-books").param("month", "2026-11").param("from", "2026-11-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        mockMvc.perform(get("/api/v1/reports/active-members").param("from", "2025-01-01").param("to", "2026-11-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PERIOD_TOO_LONG"))
                .andExpect(jsonPath("$.params.maxDays").value(366));
        mockMvc.perform(get("/api/v1/reports/top-books").param("from", "yesterday").param("to", "2026-11-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("from"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be a date (yyyy-MM-dd)"));
        mockMvc.perform(get("/api/v1/reports/top-books").param("limit", "ten"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("limit"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be a number"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianCannotSeeTheAdminReports() throws Exception {
        mockMvc.perform(get("/api/v1/reports/circulation")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/top-books")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/active-members")).andExpect(status().isForbidden());
        verifyNoInteractions(reportService);
    }

    @Test
    @WithLibraryUser(id = 5, role = Role.MEMBER)
    void aMemberSeesNoReport() throws Exception {
        mockMvc.perform(get("/api/v1/reports/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/overdue")).andExpect(status().isForbidden());
        verifyNoInteractions(reportService);
    }

    @Test
    void aGuestMustSignIn() throws Exception {
        mockMvc.perform(get("/api/v1/reports/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/reports/circulation")).andExpect(status().isUnauthorized());
        verifyNoInteractions(reportService);
    }
}
