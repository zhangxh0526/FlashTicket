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

    @Test
    void issuedTokenParsesUsernameAndRole() {
        JwtService service = new JwtService(
                "test-secret-for-jwt-service",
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
                "test-secret-for-jwt-service",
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
}
