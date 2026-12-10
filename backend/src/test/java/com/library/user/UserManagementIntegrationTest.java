package com.library.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.library.audit.service.AuditService;
import com.library.common.ApiException;
import com.library.common.FieldErrorItem;
import com.library.common.ValidationException;
import com.library.common.security.CurrentUser;
import com.library.config.ClockConfig;
import com.library.config.JpaAuditingConfig;
import com.library.user.dto.CreateStaffRequest;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.query.UserStatsQuery;
import com.library.user.repository.UserRepository;
import com.library.user.service.UserManagementService;
import com.library.user.service.UserQueryService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F02 writes against a real MySQL with the V2 admin and the V14 users (one librarian, members 1-3, member3
 * deactivated). Each test rolls back. Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({UserManagementService.class, UserQueryService.class, UserStatsQuery.class, ClockConfig.class,
        JpaAuditingConfig.class, UserManagementIntegrationTest.Encoder.class})
@Testcontainers(disabledWithoutDocker = true)
class UserManagementIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @TestConfiguration
    static class Encoder {
        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder(4);
        }
    }

    @Autowired UserManagementService service;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;

    @MockitoBean AuditService audit;

    @Test
    void anAdminCreatesALibrarianWhoMustChangeThePassword() {
        UserResponse created = service.createStaff(
                new CreateStaffRequest(" Lib2@Library.LOCAL ", " Lê Thu Hà ", null, "LIBRARIAN", "Welcome123"));

        User saved = users.findById(created.id()).orElseThrow();
        assertThat(saved.getEmail()).isEqualTo("lib2@library.local");
        assertThat(saved.getFullName()).isEqualTo("Lê Thu Hà");
        assertThat(saved.getRole()).isEqualTo(Role.LIBRARIAN);
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.isMustChangePassword()).isTrue();
        assertThat(passwordEncoder.matches("Welcome123", saved.getPasswordHash())).isTrue();
        verify(audit).record("USER_CREATED", "USER", created.id(),
                Map.of("email", "lib2@library.local", "role", "LIBRARIAN"));
    }

    @Test
    void membersAndTakenEmailsAreRefused() {
        assertCode(() -> service.createStaff(staff("new@library.local", "MEMBER")), 400, "MEMBER_SELF_REGISTER");
        assertCode(() -> service.createStaff(staff("MEMBER1@library.local", "ADMIN")), 409, "EMAIL_EXISTS");
        verifyNoInteractions(audit);
    }

    @Test
    void aLibrarianDeactivatesAndReactivatesAMember() {
        long member = idOf("member1@library.local");
        CurrentUser librarian = viewer("librarian@library.local", Role.LIBRARIAN);

        assertThat(service.changeStatus(member, "DEACTIVATED", librarian).status()).isEqualTo(UserStatus.DEACTIVATED);
        verify(audit).record("USER_STATUS_CHANGED", "USER", member, Map.of("from", "ACTIVE", "to", "DEACTIVATED"));
        assertThat(users.findById(member).orElseThrow().getStatus()).isEqualTo(UserStatus.DEACTIVATED);

        assertThat(service.changeStatus(member, "DEACTIVATED", librarian).status()).isEqualTo(UserStatus.DEACTIVATED);
        assertThat(service.changeStatus(member, "ACTIVE", librarian).status()).isEqualTo(UserStatus.ACTIVE);
        verify(audit).record("USER_STATUS_CHANGED", "USER", member, Map.of("from", "DEACTIVATED", "to", "ACTIVE"));
    }

    @Test
    void aLibrarianCannotTouchStaffAndBadValuesAreFieldErrors() {
        CurrentUser librarian = viewer("librarian@library.local", Role.LIBRARIAN);
        long admin = idOf("admin@library.local");

        assertThatThrownBy(() -> service.changeStatus(admin, "DEACTIVATED", librarian))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.changeStatus(librarian.id(), "DEACTIVATED", librarian))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.changeStatus(idOf("member1@library.local"), "GONE", librarian))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFieldErrors())
                        .containsExactly(new FieldErrorItem("status", "must be ACTIVE or DEACTIVATED")));
        assertThatThrownBy(() -> service.changeRole(idOf("member1@library.local"), null, viewer(admin, Role.ADMIN)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFieldErrors())
                        .containsExactly(new FieldErrorItem("role", "must be MEMBER, LIBRARIAN or ADMIN")));
        assertCode(() -> service.changeStatus(999_999L, "ACTIVE", librarian), 404, "USER_NOT_FOUND");
        verifyNoInteractions(audit);
    }

    @Test
    void nobodyChangesTheirOwnAccount() {
        long admin = idOf("admin@library.local");
        CurrentUser me = viewer(admin, Role.ADMIN);

        assertCode(() -> service.changeRole(admin, "MEMBER", me), 403, "SELF_CHANGE");
        assertCode(() -> service.changeStatus(admin, "DEACTIVATED", me), 403, "SELF_CHANGE");
        assertThat(users.findById(admin).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void theLastActiveAdminStaysUntilAnotherOneExists() {
        long admin = idOf("admin@library.local");
        long librarian = idOf("librarian@library.local");
        // An admin account that is not in the table, as when another admin was removed a moment ago.
        CurrentUser other = new CurrentUser(999_999L, Role.ADMIN);

        assertCode(() -> service.changeStatus(admin, "DEACTIVATED", other), 409, "LAST_ADMIN");
        assertCode(() -> service.changeRole(admin, "LIBRARIAN", other), 409, "LAST_ADMIN");

        assertThat(service.changeRole(librarian, "ADMIN", viewer(admin, Role.ADMIN)).role()).isEqualTo(Role.ADMIN);
        verify(audit).record("USER_ROLE_CHANGED", "USER", librarian, Map.of("from", "LIBRARIAN", "to", "ADMIN"));
        assertThat(service.changeRole(admin, "LIBRARIAN", other).role()).isEqualTo(Role.LIBRARIAN);
        assertCode(() -> service.changeStatus(librarian, "DEACTIVATED", other), 409, "LAST_ADMIN");
    }

    @Test
    void aDeactivatedAdminCanBeDemotedWithoutTheCheck() {
        long admin = idOf("admin@library.local");
        long librarian = idOf("librarian@library.local");
        CurrentUser me = viewer(admin, Role.ADMIN);
        service.changeRole(librarian, "ADMIN", me);
        service.changeStatus(librarian, "DEACTIVATED", me);

        assertThat(service.changeRole(librarian, "MEMBER", me).role()).isEqualTo(Role.MEMBER);
        verify(audit).record("USER_ROLE_CHANGED", "USER", librarian, Map.of("from", "ADMIN", "to", "MEMBER"));
    }

    // ---------------------------------------------------------------- helpers

    private static CreateStaffRequest staff(String email, String role) {
        return new CreateStaffRequest(email, "Staff", null, role, "Welcome123");
    }

    private long idOf(String email) {
        return users.findByEmail(email).orElseThrow().getId();
    }

    private CurrentUser viewer(String email, Role role) {
        return viewer(idOf(email), role);
    }

    private static CurrentUser viewer(long id, Role role) {
        return new CurrentUser(id, role);
    }

    private static void assertCode(Runnable call, int status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(status);
            assertThat(e.getCode()).isEqualTo(code);
        });
    }
}
