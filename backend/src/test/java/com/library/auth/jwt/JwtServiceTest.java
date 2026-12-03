package com.library.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.user.entity.Role;
import com.library.user.entity.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdefghij";
    private static final Instant NOW = Instant.parse("2026-12-03T08:00:00Z");

    private final JwtConfig config = new JwtConfig();

    @Test
    void tokenCarriesTheUserIdRoleAndA60MinuteExpiry() {
        JwtProperties properties = properties(SECRET);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        JwtService service = service(SECRET, clock);

        String token = service.issue(user(7L, Role.LIBRARIAN));

        assertThat(service.userId(token)).contains(7L);
        assertThat(service.expiresInSeconds()).isEqualTo(3600);
        Jwt jwt = config.jwtDecoder(properties, clock).decode(token);
        assertThat(jwt.getClaimAsString(JwtService.ROLE_CLAIM)).isEqualTo("LIBRARIAN");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(60)));
    }

    @Test
    void tokenIsRejectedOnceItHasExpired() {
        String token = service(SECRET, Clock.fixed(NOW, ZoneOffset.UTC)).issue(user(7L, Role.MEMBER));

        assertThat(service(SECRET, Clock.fixed(NOW.plus(Duration.ofMinutes(59)), ZoneOffset.UTC)).userId(token))
                .contains(7L);
        assertThat(service(SECRET, Clock.fixed(NOW.plus(Duration.ofMinutes(61)), ZoneOffset.UTC)).userId(token))
                .isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        String token = service("another-secret-0123456789abcdefghijkl", clock).issue(user(7L, Role.ADMIN));

        assertThat(service(SECRET, clock).userId(token)).isEmpty();
    }

    @Test
    void tamperedOrMalformedTokensAreRejected() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        JwtService service = service(SECRET, clock);
        String token = service.issue(user(7L, Role.MEMBER));
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThat(service.userId(tampered)).isEmpty();
        assertThat(service.userId("not.a.jwt")).isEmpty();
        assertThat(service.userId("")).isEmpty();
        assertThat(service.userId(null)).isEmpty();
    }

    @Test
    void propertiesRequireA32ByteSecretAndAPositiveExpiry() {
        assertThatThrownBy(() -> new JwtProperties(null, Duration.ofMinutes(60)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> new JwtProperties("x".repeat(31), Duration.ofMinutes(60)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties(SECRET, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class);
        assertThat(new JwtProperties("x".repeat(32), Duration.ofMinutes(1)).secret()).hasSize(32);
    }

    private JwtService service(String secret, Clock clock) {
        JwtProperties properties = properties(secret);
        return new JwtService(config.jwtEncoder(properties), config.jwtDecoder(properties, clock), properties, clock);
    }

    private static JwtProperties properties(String secret) {
        return new JwtProperties(secret, Duration.ofMinutes(60));
    }

    static User user(long id, Role role) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setRole(role);
        return user;
    }
}
