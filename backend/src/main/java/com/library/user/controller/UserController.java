package com.library.user.controller;

import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.user.dto.CreateStaffRequest;
import com.library.user.dto.RoleRequest;
import com.library.user.dto.UserDetailResponse;
import com.library.user.dto.UserResponse;
import com.library.user.dto.UserStatusRequest;
import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import com.library.user.service.UserManagementService;
import com.library.user.service.UserQueryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * F02 users, for staff. A Librarian sees and (de)activates members only (the services apply it); creating
 * staff and changing roles are for Admins.
 */
@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
public class UserController {

    private final UserQueryService queryService;
    private final UserManagementService managementService;

    public UserController(UserQueryService queryService, UserManagementService managementService) {
        this.queryService = queryService;
        this.managementService = managementService;
    }

    /** {@code ?q=&role=&status=&page=&size=&sort=}; sorted by full name unless {@code sort} says otherwise. */
    @GetMapping
    public PageResponse<UserResponse> search(@RequestParam(required = false) String q,
            @RequestParam(required = false) Role role, @RequestParam(required = false) UserStatus status,
            Pageable pageable, @AuthenticationPrincipal CurrentUser me) {
        return queryService.search(q, role, status, pageable, me);
    }

    @GetMapping("/{id}")
    public UserDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me) {
        return queryService.get(id, me);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return managementService.createStaff(request);
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse changeRole(@PathVariable Long id, @RequestBody RoleRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        return managementService.changeRole(id, request.role(), me);
    }

    @PatchMapping("/{id}/status")
    public UserResponse changeStatus(@PathVariable Long id, @RequestBody UserStatusRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        return managementService.changeStatus(id, request.status(), me);
    }
}
