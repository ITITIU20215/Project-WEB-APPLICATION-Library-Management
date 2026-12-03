package com.library.auth.jwt;

import com.library.common.security.CurrentUser;
import com.library.config.SecurityErrorWriter;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Reads {@code Authorization: Bearer <token>}, reloads the user on every request and puts a
 * {@link CurrentUser} in the security context.
 *
 * <ul>
 *   <li>No bearer token: the request goes on anonymously; the entry point answers 401 if the
 *       endpoint is not public.</li>
 *   <li>Invalid or expired token, or the user no longer exists: 401 {@code INVALID_TOKEN}.</li>
 *   <li>Deactivated user: 403 {@code ACCOUNT_DEACTIVATED}.</li>
 *   <li>User must change their password: only {@code GET /api/v1/auth/me} and
 *       {@code PUT /api/v1/auth/me/password} are allowed; anything else is 403
 *       {@code PASSWORD_CHANGE_REQUIRED}.</li>
 * </ul>
 *
 * On a public endpoint these rejections are not sent: the request goes on anonymously, as for a
 * guest, so a stale token in the browser never breaks the catalog.
 *
 * <p>Not a Spring bean on purpose: Spring Boot would also register it as a plain servlet filter
 * and run it twice. {@code SecurityConfig} creates it.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private static final RequestMatcher ALLOWED_BEFORE_PASSWORD_CHANGE = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/me"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PUT, "/api/v1/auth/me/password"));

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final SecurityErrorWriter errorWriter;
    private final RequestMatcher publicEndpoints;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository,
            SecurityErrorWriter errorWriter, RequestMatcher publicEndpoints) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.errorWriter = errorWriter;
        this.publicEndpoints = publicEndpoints;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = bearerToken(request);
        if (token == null) {
            chain.doFilter(request, response);
            return;
        }

        Optional<User> user = jwtService.userId(token).flatMap(userRepository::findById);
        Rejection rejection = check(user, request);
        if (rejection == null) {
            User u = user.get();
            SecurityContext context = contextHolder.createEmptyContext();
            context.setAuthentication(new CurrentUser(u.getId(), u.getRole()).toAuthentication());
            contextHolder.setContext(context);
            chain.doFilter(request, response);
            return;
        }
        if (publicEndpoints.matches(request)) {
            chain.doFilter(request, response);
            return;
        }
        errorWriter.write(request, response, rejection.status(), rejection.code(), rejection.message());
    }

    private static Rejection check(Optional<User> user, HttpServletRequest request) {
        if (user.isEmpty()) {
            return Rejection.INVALID_TOKEN;
        }
        if (user.get().getStatus() == UserStatus.DEACTIVATED) {
            return Rejection.ACCOUNT_DEACTIVATED;
        }
        if (user.get().isMustChangePassword() && !ALLOWED_BEFORE_PASSWORD_CHANGE.matches(request)) {
            return Rejection.PASSWORD_CHANGE_REQUIRED;
        }
        return null;
    }

    /** The token after {@code Bearer }, or null when there is no bearer header. */
    private static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        return header.substring(BEARER_PREFIX.length()).trim();
    }

    private enum Rejection {
        INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "Invalid or expired token"),
        ACCOUNT_DEACTIVATED(HttpStatus.FORBIDDEN, "Account is deactivated"),
        PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "Password change required");

        private final HttpStatus status;
        private final String message;

        Rejection(HttpStatus status, String message) {
            this.status = status;
            this.message = message;
        }

        HttpStatus status() {
            return status;
        }

        String code() {
            return name();
        }

        String message() {
            return message;
        }
    }
}
