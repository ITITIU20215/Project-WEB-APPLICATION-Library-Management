package com.library.auth.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.jwt.*}. The secret comes from the {@code JWT_SECRET} env var and must be at least 32
 * bytes (HS256). The app refuses to start without it.
 *
 * @param secret HMAC key for signing access tokens
 * @param expiration lifetime of an access token (default 60 minutes, no refresh token)
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, @DefaultValue("60m") Duration expiration) {

    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET (app.jwt.secret) must be at least " + MIN_SECRET_BYTES
                    + " bytes. Copy it from .env.example into .env.");
        }
        if (expiration == null || expiration.isZero() || expiration.isNegative()) {
            throw new IllegalStateException("app.jwt.expiration must be positive");
        }
    }

    SecretKey secretKey() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
