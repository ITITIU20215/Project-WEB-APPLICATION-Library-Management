package com.library.user.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.ApiException;
import com.library.common.security.CurrentUser;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.dto.CreateStaffRequest;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import com.library.user.service.UserManagementService;
import com.library.user.service.UserQueryService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** F02 writes: creating staff and changing roles are for Admins; status is for staff. */
@WebMvcTest(UserController.class)
@ImportSecurityConfig
class UserWriteControllerTest {

    private static final UserResponse STAFF = new UserResponse(9L, "lib2@library.local", "Lê Thu Hà", null,
            Role.LIBRARIAN, UserStatus.ACTIVE, true, Instant.parse("2026-12-08T00:00:00Z"));
    private static final String NEW_STAFF = """
            {"email": " Lib2@Library.local ", "fullName": "Lê Thu Hà", "phone": " ", "role": "LIBRARIAN",
             "temporaryPassword": "Welcome123"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserQueryService queryService;

    @MockitoBean
    private UserManagementService managementService;

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminCreatesAStaffAccount() throws Exception {
        when(managementService.createStaff(any())).thenReturn(STAFF);

        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(NEW_STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("LIBRARIAN"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        verify(managementService).createStaff(
                new CreateStaffRequest("Lib2@Library.local", "Lê Thu Hà", null, "LIBRARIAN", "Welcome123"));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void badFieldsAreFieldErrors() throws Exception {
        String body = """
                {"email": "not-an-email", "fullName": " ", "phone": "12", "role": "BOSS",
                 "temporaryPassword": "short"}""";

        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("email", "fullName", "phone",
                        "role", "temporaryPassword")))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'role')].message").value("must be LIBRARIAN or ADMIN"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'temporaryPassword')].message")
                        .value("must be 8-72 characters with a letter and a digit"));
        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("email", "fullName", "role",
                        "temporaryPassword")));
        verifyNoInteractions(managementService);
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void aMemberOrATakenEmailIsRefusedWithItsCode() throws Exception {
        when(managementService.createStaff(any()))
                .thenThrow(ApiException.badRequest("MEMBER_SELF_REGISTER", "Members register themselves"))
                .thenThrow(ApiException.conflict("EMAIL_EXISTS", "Email already registered"));

        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(NEW_STAFF.replace("LIBRARIAN", "MEMBER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MEMBER_SELF_REGISTER"));
        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(NEW_STAFF))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminChangesARole() throws Exception {
        when(managementService.changeRole(9L, "ADMIN", new CurrentUser(1L, Role.ADMIN))).thenReturn(STAFF);

        mockMvc.perform(patch("/api/v1/users/9/role").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\": \"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(9));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void selfChangesAndTheLastAdminAreRefused() throws Exception {
        when(managementService.changeRole(eq(1L), any(), any()))
                .thenThrow(ApiException.forbidden("SELF_CHANGE", "You cannot change your own role"));
        when(managementService.changeStatus(eq(5L), any(), any()))
                .thenThrow(ApiException.conflict("LAST_ADMIN", "The last active admin cannot be deactivated"));

        mockMvc.perform(patch("/api/v1/users/1/role").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\": \"MEMBER\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELF_CHANGE"));
        mockMvc.perform(patch("/api/v1/users/5/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DEACTIVATED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_ADMIN"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianChangesAMembersStatusButNotRolesOrStaff() throws Exception {
        when(managementService.changeStatus(3L, "DEACTIVATED", new CurrentUser(2L, Role.LIBRARIAN)))
                .thenReturn(STAFF);

        mockMvc.perform(patch("/api/v1/users/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DEACTIVATED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/users/3/role").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\": \"LIBRARIAN\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(NEW_STAFF))
                .andExpect(status().isForbidden());
        verify(managementService).changeStatus(any(), any(), any());
    }

    @Test
    @WithLibraryUser(id = 3, role = Role.MEMBER)
    void aMemberIs403() throws Exception {
        mockMvc.perform(patch("/api/v1/users/4/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DEACTIVATED\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(managementService);
    }

    @Test
    void aGuestIs401() throws Exception {
        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(NEW_STAFF))
                .andExpect(status().isUnauthorized());
    }
}
