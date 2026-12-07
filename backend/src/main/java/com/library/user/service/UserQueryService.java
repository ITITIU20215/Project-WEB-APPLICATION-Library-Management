package com.library.user.service;

import com.library.common.ApiException;
import com.library.common.LikePatterns;
import com.library.common.PageResponse;
import com.library.common.Pageables;
import com.library.common.security.CurrentUser;
import com.library.user.dto.UserDetailResponse;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.query.UserStatsQuery;
import com.library.user.repository.UserRepository;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F02 reads (R-04): the user search and the user detail. A Librarian works with members only: the search
 * returns only members whatever {@code role} asks for, and the detail of a staff account is {@code 403}.
 */
@Service
@Transactional(readOnly = true)
public class UserQueryService {

    /** Sorts {@code GET /users} accepts; the default is {@code fullName,asc}. */
    static final List<String> SORTS = List.of("id", "fullName", "email", "role", "status", "createdAt");

    private final UserRepository users;
    private final UserStatsQuery statsQuery;

    public UserQueryService(UserRepository users, UserStatsQuery statsQuery) {
        this.users = users;
        this.statsQuery = statsQuery;
    }

    /**
     * Users whose name, email or phone contains {@code q}, filtered by role and status.
     *
     * @throws ApiException {@code 400 INVALID_SORT} for a sort outside {@link #SORTS}
     */
    public PageResponse<UserResponse> search(String q, Role role, UserStatus status, Pageable pageable,
            CurrentUser viewer) {
        Role visibleRole = viewer.isAdmin() ? role : Role.MEMBER;
        Pageable page = Pageables.withSort(pageable, SORTS, Sort.by("fullName"));
        return PageResponse.from(users.search(LikePatterns.contains(q), visibleRole, status, page)
                .map(UserResponse::from));
    }

    /** @throws ApiException {@code 404 USER_NOT_FOUND}; {@code 403} when a Librarian asks for a staff account */
    public UserDetailResponse get(Long id, CurrentUser viewer) {
        User user = requireVisible(id, viewer);
        return UserDetailResponse.of(UserResponse.from(user), statsQuery.of(user.getId()));
    }

    /** The user, if the viewer may see it: Admins see everyone, Librarians only members. */
    public User requireVisible(Long id, CurrentUser viewer) {
        User user = users.findById(id).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND",
                "User not found", Map.of("id", id)));
        if (!viewer.isAdmin() && user.getRole() != Role.MEMBER) {
            // Same 403 as a role check, without a code, as in the mock.
            throw new AccessDeniedException("Access denied");
        }
        return user;
    }
}
