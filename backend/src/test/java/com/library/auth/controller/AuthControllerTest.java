package com.library.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.auth.dto.ChangePasswordRequest;
import com.library.auth.dto.LoginRequest;
import com.library.auth.dto.LoginResponse;
import com.library.auth.dto.RegisterRequest;
import com.library.auth.service.AuthService;
import com.library.common.ApiException;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import java.time.Instant;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@ImportSecurityConfig
class AuthControllerTest {

    private static final UserResponse MEMBER = new UserResponse(5L, "a@x.com", "An", null, Role.MEMBER,
            UserStatus.ACTIVE, false, Instant.parse("2026-12-03T08:00:00Z"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void registerReturns201WithTheUser() throws Exception {
        when(authService.register(any())).thenReturn(MEMBER);

        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "  a@x.com ", "password": "secret123", "fullName": "An", "phone": ""}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andExpect(jsonPath("$.createdAt").value("2026-12-03T08:00:00Z"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        verify(authService).register(new RegisterRequest("a@x.com", "secret123", "An", null));
    }

    @Test
    void registerValidatesEveryField() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "not-an-email", "password": "short", "fullName": " ", "phone": "abc"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        Matchers.containsInAnyOrder("email", "password", "fullName", "phone")));
        verifyNoInteractions(authService);
    }

    @Test
    void loginIsPublicAndReturnsTheToken() throws Exception {
        when(authService.login(new LoginRequest("a@x.com", "secret123")))
                .thenReturn(new LoginResponse("jwt-token", "Bearer", 3600, MEMBER));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "a@x.com", "password": "secret123"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.user.email").value("a@x.com"));
    }

    @Test
    void failedLoginIs401WithACode() throws Exception {
        when(authService.login(any())).thenThrow(
                new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "a@x.com", "password": "wrong1234"}
                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void meWithoutATokenIs401InTheStandardBody() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/me"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
        verifyNoInteractions(authService);
    }

    @Test
    @WithLibraryUser(id = 5)
    void meReturnsTheSignedInUser() throws Exception {
        when(authService.me(5L)).thenReturn(MEMBER);

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("a@x.com"));
    }

    @Test
    @WithLibraryUser(id = 5)
    void updateMeValidatesThePhone() throws Exception {
        mockMvc.perform(put("/api/v1/auth/me").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "An", "phone": "12"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("phone"));
    }

    @Test
    @WithLibraryUser(id = 5)
    void changePasswordReturns204() throws Exception {
        mockMvc.perform(put("/api/v1/auth/me/password").contentType(MediaType.APPLICATION_JSON).content("""
                        {"currentPassword": "secret123", "newPassword": "newPass123"}
                        """))
                .andExpect(status().isNoContent());
        verify(authService).changePassword(5L, new ChangePasswordRequest("secret123", "newPass123"));
    }

    @Test
    @WithLibraryUser(id = 5)
    void wrongCurrentPasswordIs403() throws Exception {
        doThrow(ApiException.forbidden("WRONG_PASSWORD", "Current password is incorrect"))
                .when(authService).changePassword(eq(5L), any());

        mockMvc.perform(put("/api/v1/auth/me/password").contentType(MediaType.APPLICATION_JSON).content("""
                        {"currentPassword": "nope1234", "newPassword": "newPass123"}
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
    }
}
