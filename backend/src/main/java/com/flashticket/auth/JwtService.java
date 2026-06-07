package com.flashticket.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final int MIN_SECRET_LENGTH = 32;
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final byte[] secret;
    private final Duration ttl;
    private final Clock clock;

    @Autowired
    public JwtService(
            @Value("${flashticket.jwt.secret}") String secret,
            @Value("${flashticket.jwt.ttl:PT2H}") Duration ttl) {
        this(secret, ttl, Clock.systemUTC());
    }

    JwtService(String secret, Duration ttl, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("jwt secret is required");
        }
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalArgumentException("jwt secret must be at least 32 characters");
        }
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("jwt ttl must be positive");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttl = ttl;
        this.clock = clock;
    }

    public String issueToken(User user) {
        Instant expiresAt = clock.instant().plus(ttl);
        String header = encodeJson(Map.of("alg", "HS256", "typ", "JWT"));
        String payload = encodeJson(Map.of(
                "sub", user.getUsername(),
                "role", user.getRole().name(),
                "exp", expiresAt.getEpochSecond()));
        String content = header + "." + payload;

        return content + "." + sign(content);
    }

    public TokenClaims parse(String token) {
        try {
            if (token == null || token.isBlank()) {
                throw new IllegalArgumentException("invalid token");
            }
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
                throw new IllegalArgumentException("invalid token");
            }

            String content = parts[0] + "." + parts[1];
            if (!validSignature(content, parts[2])) {
                throw new IllegalArgumentException("invalid token");
            }

            Map<String, Object> header = decodeJson(parts[0]);
            if (!"HS256".equals(header.get("alg")) || !"JWT".equals(header.get("typ"))) {
                throw new IllegalArgumentException("invalid token");
            }

            Map<String, Object> payload = decodeJson(parts[1]);
            String username = requireString(payload, "sub");
            Role role = Role.valueOf(requireString(payload, "role"));
            Instant expiresAt = Instant.ofEpochSecond(requireNumber(payload, "exp").longValue());
            if (!expiresAt.isAfter(clock.instant())) {
                throw new IllegalArgumentException("invalid token");
            }

            return new TokenClaims(username, role, expiresAt);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("invalid token");
        }
    }

    public Optional<TokenClaims> validate(String token) {
        try {
            return Optional.of(parse(token));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    private String encodeJson(Map<String, Object> value) {
        try {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(objectMapper.writeValueAsBytes(value));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("failed to encode token", ex);
        }
    }

    private Map<String, Object> decodeJson(String value) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(value);
            return objectMapper.readValue(decoded, MAP_TYPE);
        } catch (IllegalArgumentException | IOException ex) {
            throw new IllegalArgumentException("invalid token");
        }
    }

    private boolean validSignature(String content, String actualSignature) {
        String expectedSignature = sign(content);
        return MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                actualSignature.getBytes(StandardCharsets.UTF_8));
    }

    private String sign(String content) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("failed to sign token", ex);
        }
    }

    private String requireString(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return stringValue;
        }
        throw new IllegalArgumentException("invalid token");
    }

    private Number requireNumber(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number numberValue) {
            return numberValue;
        }
        throw new IllegalArgumentException("invalid token");
    }

    public record TokenClaims(String username, Role role, Instant expiresAt) {
    }
}
