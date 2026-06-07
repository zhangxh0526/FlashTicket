package com.flashticket.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.auth.dto.LoginRequest;
import com.flashticket.auth.dto.RegisterRequest;
import com.flashticket.auth.dto.TokenResponse;
import com.flashticket.common.TimeProvider;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.mockito.ArgumentCaptor;

class AuthServiceTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordService passwordService = new PasswordService();
    private final JwtService jwtService = new JwtService(
            "test-secret-for-auth-service-32-chars-minimum",
            Duration.ofHours(1),
            Clock.fixed(BASE, ZoneOffset.UTC));
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final AuthService authService = new AuthService(
            userRepository,
            passwordService,
            jwtService,
            timeProvider);

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(new User("alice", "hash", Role.USER, true, BASE)));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice", "password123")))
                .isInstanceOf(DuplicateUsernameException.class)
                .hasMessage("username already exists");
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerConvertsSaveRaceToDuplicateUsername() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());
        when(timeProvider.now()).thenReturn(BASE);
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice", "password123")))
                .isInstanceOf(DuplicateUsernameException.class)
                .hasMessage("username already exists");
    }

    @Test
    void registerSavesEnabledUserAndReturnsUserToken() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());
        when(timeProvider.now()).thenReturn(BASE);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TokenResponse response = authService.register(new RegisterRequest("alice", "password123"));

        assertThat(response.role()).isEqualTo("USER");
        assertThat(response.token()).isNotBlank();
        JwtService.TokenClaims claims = jwtService.parse(response.token());
        assertThat(claims.username()).isEqualTo("alice");
        assertThat(claims.role()).isEqualTo(Role.USER);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertThat(saved.getUsername()).isEqualTo("alice");
        assertThat(saved.getPasswordHash()).isNotEqualTo("password123");
        assertThat(passwordService.matches("password123", saved.getPasswordHash())).isTrue();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.isEnabled()).isTrue();
        assertThat(saved.getCreatedAt()).isEqualTo(BASE);
    }

    @Test
    void loginRejectsMissingUser() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "password123")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("invalid username or password");
    }

    @Test
    void loginRejectsDisabledUser() {
        String hash = passwordService.hash("password123");
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(new User("alice", hash, Role.USER, false, BASE)));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "password123")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("invalid username or password");
    }

    @Test
    void loginRejectsInvalidPassword() {
        String hash = passwordService.hash("password123");
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(new User("alice", hash, Role.USER, true, BASE)));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong-password")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("invalid username or password");
    }

    @Test
    void loginReturnsUserTokenForValidCredentials() {
        String hash = passwordService.hash("password123");
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(new User("alice", hash, Role.USER, true, BASE)));

        TokenResponse response = authService.login(new LoginRequest("alice", "password123"));

        assertThat(response.role()).isEqualTo("USER");
        assertThat(response.token()).isNotBlank();
        JwtService.TokenClaims claims = jwtService.parse(response.token());
        assertThat(claims.username()).isEqualTo("alice");
        assertThat(claims.role()).isEqualTo(Role.USER);
    }
}
