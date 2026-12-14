package com.spendwise.service;

import com.spendwise.dto.auth.AuthResponse;
import com.spendwise.dto.auth.LoginRequest;
import com.spendwise.dto.auth.RegisterRequest;
import com.spendwise.dto.auth.UserResponse;
import com.spendwise.entity.User;
import com.spendwise.exception.AuthException;
import com.spendwise.exception.BusinessException;
import com.spendwise.repository.UserRepository;
import com.spendwise.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository  userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService      jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new BusinessException("Email already registered");
        }
        User user = User.builder()
                .email(req.email())
                .passwordHash(passwordEncoder.encode(req.password()))
                .name(req.name())
                .build();
        user = userRepository.save(user);
        return toAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.email())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new AuthException("Invalid email or password"));
        return toAuthResponse(user);
    }

    // ── Mappers ───────────────────────────────────────────────

    private AuthResponse toAuthResponse(User user) {
        String token = jwtService.generateToken(user.getId());
        return new AuthResponse(token, "bearer", toUserResponse(user));
    }

    public static UserResponse toUserResponse(User user) {
        return new UserResponse(
                String.valueOf(user.getId()),
                user.getEmail(),
                user.getName(),
                user.getCreatedAt().toString()
        );
    }
}
