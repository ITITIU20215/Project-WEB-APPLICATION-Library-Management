package com.library.circulation.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.auth.jwt.JwtService;
import com.library.circulation.dto.LoanResponse;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.service.LoanService;
import com.library.fine.repository.FineRepository;
import com.library.common.PageResponse;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.repository.ReservationRepository;
import com.library.user.entity.User;
import java.util.Optional;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LoanController.class)
@ImportSecurityConfig
class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoanService loanService;

    @MockitoBean
    private FineRepository fineRepository;

    @MockitoBean
    private ReservationRepository reservationRepository;

    @MockitoBean
    private JwtService jwtService;

    private LoanResponse sampleLoan() {
        return new LoanResponse(
                1L,
                new LoanResponse.BookSummary(100L, "Clean Code"),
                new LoanResponse.CopySummary(50L, "BC-001"),
                new LoanResponse.MemberSummary(10L, "Member One", "member1@example.com"),
                2L,
                null,
                LocalDateTime.of(2026, 12, 6, 7, 0),
                LocalDate.of(2026, 12, 20),
                null,
                0,
                LoanStatus.ACTIVE,
                false,
                0,
                true);
    }

    @Test
    @WithLibraryUser(id = 2L, role = Role.LIBRARIAN)
    void returnSaysWhoTheCopyIsNowHeldFor() throws Exception {
        when(loanService.returnCopy(any(), eq(2L))).thenReturn(sampleLoan());
        User member = new User();
        member.setFullName("Nguyễn Văn An");
        Reservation hold = new Reservation();
        hold.setMember(member);
        hold.setStatus(ReservationStatus.READY);
        hold.setExpiresAt(LocalDate.of(2026, 12, 15));
        when(reservationRepository.findReadyWithMemberByCopyId(50L)).thenReturn(Optional.of(hold));

        mockMvc.perform(post("/api/v1/loans/return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"barcode\": \"BC-001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservation.member.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.reservation.expiresAt").value("2026-12-15"));
    }

    @Test
    @WithLibraryUser(id = 2L, role = Role.LIBRARIAN)
    void returnWithoutHoldHasNoReservation() throws Exception {
        when(loanService.returnCopy(any(), eq(2L))).thenReturn(sampleLoan());
        when(reservationRepository.findReadyWithMemberByCopyId(50L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/v1/loans/return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"barcode\": \"BC-001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservation").doesNotExist())
                .andExpect(jsonPath("$.loan.daysOverdue").value(0));
    }

    @Test
    @WithLibraryUser(id = 2L, role = Role.LIBRARIAN)
    void checkoutAllowedForLibrarian() throws Exception {
        when(loanService.checkout(any(), eq(2L))).thenReturn(sampleLoan());

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\": 10, \"barcode\": \"BC-001\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.copy.barcode").value("BC-001"));
    }

    @Test
    @WithLibraryUser(id = 10L, role = Role.MEMBER)
    void checkoutForbiddenForMember() throws Exception {
        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\": 10, \"barcode\": \"BC-001\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithLibraryUser(id = 10L, role = Role.MEMBER)
    void myLoansReturnsPagedResults() throws Exception {
        PageResponse<LoanResponse> page = PageResponse.from(new PageImpl<>(List.of(sampleLoan())));
        when(loanService.getMyLoans(eq(10L), eq(null), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/me/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].book.title").value("Clean Code"));
    }
}
