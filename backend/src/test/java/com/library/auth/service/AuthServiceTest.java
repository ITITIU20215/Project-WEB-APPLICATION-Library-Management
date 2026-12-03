package com.library.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.auth.dto.ChangePasswordRequest;
import com.library.auth.dto.LoginRequest;
import com.library.auth.dto.LoginResponse;
import com.library.auth.dto.RegisterRequest;
import com.library.auth.dto.UpdateMeRequest;
import com.library.auth.jwt.JwtService;
import com.library.common.ApiException;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, jwtService);
        when(users.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void registerCreatesAnActiveMemberWithALowerCaseEmailAndABcryptHash() {
        UserResponse response = service.register(
                new RegisterRequest("An.Nguyen@Example.COM", "secret123", "  An Nguyen ", "0901 234 567"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        User user = saved.getValue();
        assertThat(user.getEmail()).isEqualTo("an.nguyen@example.com");
        assertThat(user.getFullName()).isEqualTo("An Nguyen");
        assertThat(user.getPhone()).isEqualTo("0901 234 567");
        assertThat(user.getRole()).isEqualTo(Role.MEMBER);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(user.getPasswordHash()).startsWith("$2").isNotEqualTo("secret123");
        assertThat(encoder.matches("secret123", user.getPasswordHash())).isTrue();
        assertThat(response.email()).isEqualTo("an.nguyen@example.com");
        assertThat(response.role()).isEqualTo(Role.MEMBER);
    }

    @Test
    void registerRejectsAnEmailThatExistsInAnyCase() {
        when(users.existsByEmail("a@x.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("A@X.com", "secret123", "A", null)))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getCode()).isEqualTo("EMAIL_EXISTS");
                });
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void registerTurnsAUniqueIndexViolationInto409() {
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("uk_users_email"));

        assertThatThrownBy(() -> service.register(new RegisterRequest("a@x.com", "secret123", "A", null)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo("EMAIL_EXISTS"));
    }

    @Test
    void loginReturnsABearerTokenAndTheUser() {
        User user = user(3L, "member@x.com", "secret123", UserStatus.ACTIVE);
        when(users.findByEmail("member@x.com")).thenReturn(Optional.of(user));
        when(jwtService.issue(user)).thenReturn("token-3");
        when(jwtService.expiresInSeconds()).thenReturn(3600L);

        LoginResponse response = service.login(new LoginRequest("Member@X.com", "secret123"));

        assertThat(response.accessToken()).isEqualTo("token-3");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600L);
        assertThat(response.user().id()).isEqualTo(3L);
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSame401() {
        when(users.findByEmail("member@x.com"))
                .thenReturn(Optional.of(user(3L, "member@x.com", "secret123", UserStatus.ACTIVE)));

        assertInvalidCredentials(new LoginRequest("member@x.com", "wrong1234"));
        assertInvalidCredentials(new LoginRequest("nobody@x.com", "secret123"));
        assertInvalidCredentials(new LoginRequest("member@x.com", "a1" + "x".repeat(80)));
    }

    @Test
    void deactivatedUserCannotLogIn() {
        when(users.findByEmail("gone@x.com"))
                .thenReturn(Optional.of(user(4L, "gone@x.com", "secret123", UserStatus.DEACTIVATED)));

        assertThatThrownBy(() -> service.login(new LoginRequest("gone@x.com", "secret123")))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getCode()).isEqualTo("ACCOUNT_DEACTIVATED");
                });
        // A wrong password does not reveal that the account exists.
        assertInvalidCredentials(new LoginRequest("gone@x.com", "wrong1234"));
    }

    @Test
    void changePasswordChecksTheCurrentPassword() {
        User user = user(5L, "admin@x.com", "Admin@123", UserStatus.ACTIVE);
        user.setMustChangePassword(true);
        String oldHash = user.getPasswordHash();
        when(users.findById(5L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.changePassword(5L, new ChangePasswordRequest("nope1234", "newPass123")))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getCode()).isEqualTo("WRONG_PASSWORD");
                });
        assertThat(user.getPasswordHash()).isEqualTo(oldHash);
        assertThat(user.isMustChangePassword()).isTrue();
    }

    @Test
    void changePasswordStoresTheNewHashAndClearsMustChangePassword() {
        User user = user(5L, "admin@x.com", "Admin@123", UserStatus.ACTIVE);
        user.setMustChangePassword(true);
        when(users.findById(5L)).thenReturn(Optional.of(user));

        service.changePassword(5L, new ChangePasswordRequest("Admin@123", "newPass123"));

        assertThat(encoder.matches("newPass123", user.getPasswordHash())).isTrue();
        assertThat(user.isMustChangePassword()).isFalse();
    }

    @Test
    void updateMeTrimsTheNameAndClearsThePhone() {
        User user = user(6L, "m@x.com", "secret123", UserStatus.ACTIVE);
        user.setPhone("0901234567");
        when(users.findById(6L)).thenReturn(Optional.of(user));

        UserResponse response = service.updateMe(6L, new UpdateMeRequest("  New Name ", null));

        assertThat(response.fullName()).isEqualTo("New Name");
        assertThat(response.phone()).isNull();
    }

    @Test
    void meForAUserThatNoLongerExistsIs401() {
        when(users.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.me(99L)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private void assertInvalidCredentials(LoginRequest request) {
        assertThatThrownBy(() -> service.login(request)).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(ex.getCode()).isEqualTo("INVALID_CREDENTIALS");
            assertThat(ex.getMessage()).isEqualTo("Invalid email or password");
        });
    }

    private User user(long id, String email, String password, UserStatus status) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(password));
        user.setFullName("Test User");
        user.setRole(Role.MEMBER);
        user.setStatus(status);
        return user;
    }
}
