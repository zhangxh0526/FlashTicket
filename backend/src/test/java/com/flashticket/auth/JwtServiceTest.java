package com.flashticket.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");
    private static final String TEST_SECRET = "test-secret-for-jwt-service-32-chars-minimum";

    @Test
    void issuedTokenParsesUsernameAndRole() {
        JwtService service = new JwtService(
                TEST_SECRET,
                Duration.ofHours(1),
                Clock.fixed(BASE, ZoneOffset.UTC));
        User user = new User("alice", "hash", Role.ADMIN, true, BASE);

        String token = service.issueToken(user);
        JwtService.TokenClaims claims = service.parse(token);

        assertThat(token).isNotBlank();
        assertThat(claims.username()).isEqualTo("alice");
        assertThat(claims.role()).isEqualTo(Role.ADMIN);
        assertThat(claims.expiresAt()).isEqualTo(BASE.plus(Duration.ofHours(1)));
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService service = new JwtService(
                TEST_SECRET,
                Duration.ofHours(1),
                Clock.fixed(BASE, ZoneOffset.UTC));
        User user = new User("alice", "hash", Role.USER, true, BASE);
        String token = service.issueToken(user);
        String replacement = token.endsWith("x") ? "y" : "x";
        String tampered = token.substring(0, token.length() - 1) + replacement;

        assertThatThrownBy(() -> service.parse(tampered))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("invalid token");
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService issuer = new JwtService(
                TEST_SECRET,
                Duration.ofSeconds(1),
                Clock.fixed(BASE, ZoneOffset.UTC));
        String token = issuer.issueToken(new User("alice", "hash", Role.USER, true, BASE));
        JwtService parser = new JwtService(
                TEST_SECRET,
                Duration.ofSeconds(1),
                Clock.fixed(BASE.plusSeconds(2), ZoneOffset.UTC));

        assertThatThrownBy(() -> parser.parse(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("invalid token");
        assertThat(parser.validate(token)).isEmpty();
    }

    @Test
    void missingSecretIsRejected() {
        assertThatThrownBy(() -> new JwtService(null, Duration.ofHours(1), Clock.fixed(BASE, ZoneOffset.UTC)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("jwt secret is required");
    }

    @Test
    void shortSecretIsRejected() {
        assertThatThrownBy(() -> new JwtService("short-secret", Duration.ofHours(1), Clock.fixed(BASE, ZoneOffset.UTC)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("jwt secret must be at least 32 characters");
    }

    @Test
    void validateRejectsNullAndMalformedTokensWithoutThrowing() {
        JwtService service = new JwtService(
                TEST_SECRET,
                Duration.ofHours(1),
                Clock.fixed(BASE, ZoneOffset.UTC));

        assertThat(service.validate(null)).isEmpty();
        assertThat(service.validate("not-a-jwt")).isEmpty();
    }
}
