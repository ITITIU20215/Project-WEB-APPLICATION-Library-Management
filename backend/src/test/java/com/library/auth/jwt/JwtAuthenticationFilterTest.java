package com.library.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.auth.controller.AuthController;
import com.library.auth.service.AuthService;
import com.library.common.security.CurrentUser;
import com.library.support.ImportSecurityConfig;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(AuthController.class)
@ImportSecurityConfig
@Import(JwtAuthenticationFilterTest.StaffOnlyController.class)
class JwtAuthenticationFilterTest {

    /** Nested test classes are not component-scanned, hence the {@code @Import}. */
    @RestController
    public static class StaffOnlyController {

        @GetMapping("/api/v1/test/staff-only")
        @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
        public String staffOnly() {
            return "ok";
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository users;

    @MockitoBean
    private AuthService authService;

    @Test
    void aValidTokenSignsTheUserInWithTheRoleFromTheDatabase() throws Exception {
        User user = stored(7L, Role.MEMBER, UserStatus.ACTIVE, false);
        String token = jwtService.issue(user);
        user.setRole(Role.LIBRARIAN); // promoted after the token was issued
        AtomicReference<CurrentUser> seen = new AtomicReference<>();
        when(authService.me(anyLong())).thenAnswer(invocation -> {
            seen.set(CurrentUser.require());
            return null;
        });

        withToken(get("/api/v1/auth/me"), token).andExpect(status().isOk());

        assertThat(seen.get()).isEqualTo(new CurrentUser(7L, Role.LIBRARIAN));
    }

    @Test
    void theBearerPrefixIsCaseInsensitive() throws Exception {
        String token = jwtService.issue(stored(7L, Role.MEMBER, UserStatus.ACTIVE, false));

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void aBadTokenIs401InvalidToken() throws Exception {
        withToken(get("/api/v1/auth/me"), "not.a.jwt")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"))
                .andExpect(jsonPath("$.message").value("Invalid or expired token"))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/me"));
        verifyNoInteractions(authService);
    }

    @Test
    void aTokenForADeletedUserIs401() throws Exception {
        User user = stored(8L, Role.MEMBER, UserStatus.ACTIVE, false);
        String token = jwtService.issue(user);
        when(users.findById(8L)).thenReturn(Optional.empty());

        withToken(get("/api/v1/auth/me"), token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void aDeactivatedUserIs403EvenWithAValidToken() throws Exception {
        String token = jwtService.issue(stored(9L, Role.MEMBER, UserStatus.DEACTIVATED, false));

        withToken(get("/api/v1/auth/me"), token)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DEACTIVATED"))
                .andExpect(jsonPath("$.message").value("Account is deactivated"));
        verifyNoInteractions(authService);
    }

    @Test
    void mustChangePasswordAllowsOnlyMeAndChangePassword() throws Exception {
        String token = jwtService.issue(stored(1L, Role.ADMIN, UserStatus.ACTIVE, true));

        withToken(get("/api/v1/auth/me"), token).andExpect(status().isOk());
        withToken(put("/api/v1/auth/me/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"Admin@123\", \"newPassword\": \"newPass123\"}"), token)
                .andExpect(status().isNoContent());
        withToken(put("/api/v1/auth/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\": \"Admin\"}"), token)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Password change required"));
        withToken(get("/api/v1/test/staff-only"), token)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void publicEndpointsIgnoreABadToken() throws Exception {
        withToken(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"a@x.com\", \"password\": \"secret123\"}"), "expired.or.garbage")
                .andExpect(status().isOk());
        verify(authService).login(any());
    }

    @Test
    void aNonBearerAuthorizationHeaderCountsAsNoToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Basic YTpi"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void preAuthorizeChecksTheRole() throws Exception {
        String member = jwtService.issue(stored(2L, Role.MEMBER, UserStatus.ACTIVE, false));
        String librarian = jwtService.issue(stored(3L, Role.LIBRARIAN, UserStatus.ACTIVE, false));

        withToken(get("/api/v1/test/staff-only"), member)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));
        withToken(get("/api/v1/test/staff-only"), librarian).andExpect(status().isOk());
    }

    private ResultActions withToken(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String token)
            throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private User stored(long id, Role role, UserStatus status, boolean mustChangePassword) {
        User user = JwtServiceTest.user(id, role);
        user.setStatus(status);
        user.setMustChangePassword(mustChangePassword);
        when(users.findById(id)).thenReturn(Optional.of(user));
        return user;
    }
}
