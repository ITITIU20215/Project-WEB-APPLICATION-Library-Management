package com.library.support;

import com.library.auth.jwt.JwtConfig;
import com.library.auth.jwt.JwtService;
import com.library.config.ClockConfig;
import com.library.config.SecurityConfig;
import com.library.config.SecurityErrorWriter;
import com.library.user.repository.UserRepository;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Adds the real security setup (JWT filter, public endpoints, 401/403 bodies, method security) to a
 * {@code @WebMvcTest}. {@link UserRepository} is a Mockito mock; autowire it to stub users.
 *
 * <pre>{@code
 * @WebMvcTest(LoanController.class)
 * @ImportSecurityConfig
 * class LoanControllerTest {
 *     @Test
 *     @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
 *     void librarianChecksOut() { ... }
 * }
 * }</pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import({ SecurityConfig.class, SecurityErrorWriter.class, JwtConfig.class, JwtService.class, ClockConfig.class })
@MockitoBean(types = UserRepository.class)
public @interface ImportSecurityConfig {
}
