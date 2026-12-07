package com.library.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.dto.UserDetailResponse;
import com.library.user.dto.UserResponse;
import com.library.user.dto.UserStats;
import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import com.library.user.service.UserManagementService;
import com.library.user.service.UserQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** R-04: the user search and detail are for staff; the service narrows a Librarian to members. */
@WebMvcTest(UserController.class)
@ImportSecurityConfig
class UserControllerTest {

    private static final UserResponse MEMBER = new UserResponse(3L, "member1@library.local", "Nguyễn Văn An",
            "0901000002", Role.MEMBER, UserStatus.ACTIVE, false, Instant.parse("2026-12-01T00:00:00Z"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserQueryService queryService;

    @MockitoBean
    private UserManagementService managementService;

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianSearchesWithEveryFilter() throws Exception {
        when(queryService.search(any(), any(), any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(MEMBER), 0, 10, 1, 1));

        mockMvc.perform(get("/api/v1/users").param("q", "an").param("role", "MEMBER").param("status", "ACTIVE")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
        verify(queryService).search(eq("an"), eq(Role.MEMBER), eq(UserStatus.ACTIVE), eq(PageRequest.of(0, 10)),
                eq(new CurrentUser(2L, Role.LIBRARIAN)));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminOpensAUserWithTheCounts() throws Exception {
        when(queryService.get(3L, new CurrentUser(1L, Role.ADMIN))).thenReturn(UserDetailResponse.of(MEMBER,
                new UserStats(2, 1, new BigDecimal("25000.00"))));

        mockMvc.perform(get("/api/v1/users/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("member1@library.local"))
                .andExpect(jsonPath("$.activeLoanCount").value(2))
                .andExpect(jsonPath("$.pendingReservationCount").value(1))
                .andExpect(jsonPath("$.outstandingFines").value(25000));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aStaffAccountIs403ForALibrarian() throws Exception {
        when(queryService.get(any(), any())).thenThrow(new AccessDeniedException("Access denied"));

        mockMvc.perform(get("/api/v1/users/1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anUnknownRoleIsAValidationError() throws Exception {
        mockMvc.perform(get("/api/v1/users").param("role", "BOSS")).andExpect(status().isBadRequest());
        verifyNoInteractions(queryService);
    }

    @Test
    @WithLibraryUser(id = 3, role = Role.MEMBER)
    void aMemberIs403() throws Exception {
        mockMvc.perform(get("/api/v1/users")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users/3")).andExpect(status().isForbidden());
        verifyNoInteractions(queryService);
    }

    @Test
    void aGuestIs401() throws Exception {
        mockMvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
    }
}
