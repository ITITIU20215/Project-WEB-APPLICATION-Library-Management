package com.library.report.controller;

import com.library.common.PageResponse;
import com.library.report.dto.ActiveMembersResponse;
import com.library.report.dto.CirculationResponse;
import com.library.report.dto.DashboardResponse;
import com.library.report.dto.OverdueRow;
import com.library.report.dto.TopBookRow;
import com.library.report.service.ReportPeriodQuery;
import com.library.report.service.ReportService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F10: read-only reports. Librarians get the dashboard and the overdue list; the rest is for Admins. */
@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public DashboardResponse dashboard() {
        return reportService.dashboard();
    }

    @GetMapping("/overdue")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<OverdueRow> overdue(Pageable pageable) {
        return reportService.overdue(pageable);
    }

    @GetMapping("/circulation")
    @PreAuthorize("hasRole('ADMIN')")
    public CirculationResponse circulation(@RequestParam(required = false) String month) {
        return reportService.circulation(month);
    }

    @GetMapping("/top-books")
    @PreAuthorize("hasRole('ADMIN')")
    public List<TopBookRow> topBooks(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer limit) {
        return reportService.topBooks(new ReportPeriodQuery(month, from, to), limit);
    }

    @GetMapping("/active-members")
    @PreAuthorize("hasRole('ADMIN')")
    public ActiveMembersResponse activeMembers(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            Pageable pageable) {
        return reportService.activeMembers(new ReportPeriodQuery(month, from, to), pageable);
    }
}
