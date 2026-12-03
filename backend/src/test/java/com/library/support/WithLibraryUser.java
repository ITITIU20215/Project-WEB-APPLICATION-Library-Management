package com.library.support;

import com.library.user.entity.Role;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.test.context.support.WithSecurityContext;

/**
 * Runs a test as a signed-in library user: the security context holds a
 * {@link com.library.common.security.CurrentUser} with this id and role, and authority
 * {@code ROLE_<role>}. Use it instead of {@code @WithMockUser}, which has no user id.
 *
 * <pre>{@code
 * @Test
 * @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
 * void librarianCanCheckOut() { ... }
 * }</pre>
 *
 * Works on test methods and classes in Spring tests ({@code @WebMvcTest}, {@code @SpringBootTest},
 * {@code @SpringJUnitConfig}).
 */
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@WithSecurityContext(factory = WithLibraryUserSecurityContextFactory.class)
public @interface WithLibraryUser {

    long id() default 1L;

    Role role() default Role.MEMBER;
}
