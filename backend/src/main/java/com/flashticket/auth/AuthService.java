package com.flashticket.auth;

import com.flashticket.auth.dto.LoginRequest;
import com.flashticket.auth.dto.RegisterRequest;
import com.flashticket.auth.dto.TokenResponse;
import com.flashticket.common.TimeProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordService passwordService;
    private final JwtService jwtService;
    private final TimeProvider timeProvider;

    public AuthService(
            UserRepository userRepository,
            PasswordService passwordService,
            JwtService jwtService,
            TimeProvider timeProvider) {
        this.userRepository = userRepository;
        this.passwordService = passwordService;
        this.jwtService = jwtService;
        this.timeProvider = timeProvider;
    }

    public TokenResponse register(RegisterRequest request) {
        if (userRepository.findByUsername(request.username()).isPresent()) {
            throw new DuplicateUsernameException("username already exists");
        }

        User user = new User(
                request.username(),
                passwordService.hash(request.password()),
                Role.USER,
                true,
                timeProvider.now());
        User saved;
        try {
            saved = userRepository.save(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateUsernameException("username already exists");
        }

        return tokenResponse(saved);
    }

    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .filter(User::isEnabled)
                .filter(candidate -> passwordService.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new AuthenticationFailedException("invalid username or password"));

        return tokenResponse(user);
    }

    private TokenResponse tokenResponse(User user) {
        return new TokenResponse(jwtService.issueToken(user), user.getRole().name());
    }
}
