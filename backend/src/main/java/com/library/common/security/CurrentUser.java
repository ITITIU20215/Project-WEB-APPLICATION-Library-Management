package com.library.common.security;

import com.library.common.ApiException;
import com.library.user.entity.Role;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The signed-in user, as the principal of the security context: only id and role, so services never load
 * the user just to know who is calling. The JWT filter (F01) puts it there with {@link #toAuthentication()};
 * tests use {@code @WithLibraryUser}.
 *
 * <p>In a service: {@code CurrentUser me = CurrentUser.require();}. In a controller:
 * {@code @AuthenticationPrincipal CurrentUser me}.
 */
public record CurrentUser(Long id, Role role) {

    public CurrentUser {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(role, "role");
    }

    /** The signed-in user, or empty when nobody is (anonymous request, scheduled job). */
    public static Optional<CurrentUser> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /** The signed-in user; {@code 401 UNAUTHORIZED} when there is none. */
    public static CurrentUser require() {
        return current().orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Authentication required"));
    }

    /** Librarian or Admin. */
    public boolean isStaff() {
        return role == Role.LIBRARIAN || role == Role.ADMIN;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /** An authenticated token with this user as principal and authority {@code ROLE_<role>}. */
    public Authentication toAuthentication() {
        return UsernamePasswordAuthenticationToken.authenticated(this, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }
}
