package com.library.user.controller;

import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.user.dto.UserDetailResponse;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import com.library.user.service.UserQueryService;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F02 users, for staff. A Librarian sees members only (the service applies it). */
@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
public class UserController {

    private final UserQueryService queryService;

    public UserController(UserQueryService queryService) {
        this.queryService = queryService;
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
}
