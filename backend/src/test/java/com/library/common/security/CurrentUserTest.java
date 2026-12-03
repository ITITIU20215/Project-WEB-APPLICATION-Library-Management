package com.library.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.common.ApiException;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(CurrentUserTest.Empty.class)
class CurrentUserTest {

    @Configuration(proxyBeanMethods = false)
    static class Empty {
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @WithLibraryUser(id = 42, role = Role.LIBRARIAN)
    void readsTheUserSetByWithLibraryUser() {
        CurrentUser user = CurrentUser.require();

        assertThat(user.id()).isEqualTo(42L);
        assertThat(user.role()).isEqualTo(Role.LIBRARIAN);
        assertThat(user.isStaff()).isTrue();
        assertThat(user.isAdmin()).isFalse();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_LIBRARIAN");
    }

    @Test
    @WithLibraryUser
    void defaultsToMemberWithIdOne() {
        CurrentUser user = CurrentUser.current().orElseThrow();

        assertThat(user).isEqualTo(new CurrentUser(1L, Role.MEMBER));
        assertThat(user.isStaff()).isFalse();
    }

    @Test
    void adminIsStaffAndAdmin() {
        CurrentUser admin = new CurrentUser(3L, Role.ADMIN);

        assertThat(admin.isStaff()).isTrue();
        assertThat(admin.isAdmin()).isTrue();
    }

    @Test
    void isEmptyWithoutAuthentication() {
        assertThat(CurrentUser.current()).isEmpty();
        assertThatThrownBy(CurrentUser::require)
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(ex.getCode()).isEqualTo("UNAUTHORIZED");
                });
    }

    @Test
    void isEmptyForAnAnonymousUser() {
        List<GrantedAuthority> authorities = AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS");
        SecurityContextHolder.getContext()
                .setAuthentication(new AnonymousAuthenticationToken("key", "anonymousUser", authorities));

        assertThat(CurrentUser.current()).isEmpty();
    }

    @Test
    void rejectsAMissingIdOrRole() {
        assertThatThrownBy(() -> new CurrentUser(null, Role.MEMBER)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CurrentUser(1L, null)).isInstanceOf(NullPointerException.class);
    }
}
