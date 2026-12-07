package com.library.user.service;

import com.library.audit.service.AuditService;
import com.library.common.ApiException;
import com.library.common.ValidationException;
import com.library.common.security.CurrentUser;
import com.library.user.dto.CreateStaffRequest;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import java.util.Locale;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F02 writes: staff accounts, roles and account status. The checks run in the mock's order: the user
 * (404, or 403 for a Librarian and a staff account), the value, the caller's own account ({@code 403
 * SELF_CHANGE}), no change, the last active admin ({@code 409 LAST_ADMIN}). Users are never deleted (BR-6).
 */
@Service
@Transactional
public class UserManagementService {

    private final UserRepository users;
    private final UserQueryService queryService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public UserManagementService(UserRepository users, UserQueryService queryService,
            PasswordEncoder passwordEncoder, AuditService audit) {
        this.users = users;
        this.queryService = queryService;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    /**
     * BR-1: a Librarian or Admin account that must change its temporary password at the first login.
     *
     * @throws ApiException {@code 400 MEMBER_SELF_REGISTER}, {@code 409 EMAIL_EXISTS}
     */
    public UserResponse createStaff(CreateStaffRequest request) {
        Role role = Role.valueOf(request.role());
        if (role == Role.MEMBER) {
            throw ApiException.badRequest("MEMBER_SELF_REGISTER", "Members register themselves");
        }
        String email = request.email().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw emailExists();
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setMustChangePassword(true);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // The same email saved at the same moment: the unique index wins.
            throw emailExists();
        }
        audit.record("USER_CREATED", "USER", user.getId(), Map.of("email", email, "role", role.name()));
        return UserResponse.from(user);
    }

    /**
     * BR-2, BR-3, BR-4. A deactivated user cannot log in, and their next request with an old token is
     * {@code 403 ACCOUNT_DEACTIVATED}; their loans stay (BR-5).
     */
    public UserResponse changeStatus(Long id, String value, CurrentUser viewer) {
        User user = queryService.requireVisible(id, viewer);
        UserStatus status = parse(UserStatus.class, value, "status", "must be ACTIVE or DEACTIVATED");
        refuseSelf(user, viewer, "You cannot change your own status");
        if (user.getStatus() == status) {
            return UserResponse.from(user);
        }
        if (status == UserStatus.DEACTIVATED && user.getRole() == Role.ADMIN) {
            requireAnotherActiveAdmin(user, "The last active admin cannot be deactivated");
        }
        UserStatus from = user.getStatus();
        user.setStatus(status);
        users.flush();
        audit.record("USER_STATUS_CHANGED", "USER", user.getId(), Map.of("from", from.name(), "to", status.name()));
        return UserResponse.from(user);
    }

    /** BR-3, BR-4. Admin only (the controller checks it). */
    public UserResponse changeRole(Long id, String value, CurrentUser viewer) {
        User user = queryService.requireVisible(id, viewer);
        Role role = parse(Role.class, value, "role", "must be MEMBER, LIBRARIAN or ADMIN");
        refuseSelf(user, viewer, "You cannot change your own role");
        if (user.getRole() == role) {
            return UserResponse.from(user);
        }
        if (user.getRole() == Role.ADMIN && user.getStatus() == UserStatus.ACTIVE) {
            requireAnotherActiveAdmin(user, "The last active admin cannot be demoted");
        }
        Role from = user.getRole();
        user.setRole(role);
        users.flush();
        audit.record("USER_ROLE_CHANGED", "USER", user.getId(), Map.of("from", from.name(), "to", role.name()));
        return UserResponse.from(user);
    }

    private static void refuseSelf(User user, CurrentUser viewer, String message) {
        if (user.getId().equals(viewer.id())) {
            throw ApiException.forbidden("SELF_CHANGE", message);
        }
    }

    /** Locks the active admins, so that two admins cannot remove each other at the same moment. */
    private void requireAnotherActiveAdmin(User user, String message) {
        boolean another = users.lockByRoleAndStatus(Role.ADMIN, UserStatus.ACTIVE).stream()
                .anyMatch(admin -> !admin.getId().equals(user.getId()));
        if (!another) {
            throw ApiException.conflict("LAST_ADMIN", message);
        }
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String field, String message) {
        try {
            return Enum.valueOf(type, value == null ? "" : value);
        } catch (IllegalArgumentException ex) {
            throw ValidationException.of(field, message);
        }
    }

    private static ApiException emailExists() {
        return ApiException.conflict("EMAIL_EXISTS", "Email already registered");
    }
}
