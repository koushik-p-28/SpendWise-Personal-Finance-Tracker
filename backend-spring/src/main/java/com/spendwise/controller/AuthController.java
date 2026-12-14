package com.spendwise.controller;

import com.spendwise.dto.auth.AuthResponse;
import com.spendwise.dto.auth.LoginRequest;
import com.spendwise.dto.auth.RegisterRequest;
import com.spendwise.dto.auth.UserResponse;
import com.spendwise.entity.User;
import com.spendwise.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping({"/register", "/register/"})
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @PostMapping({"/login", "/login/"})
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @GetMapping({"/me", "/me/"})
    public UserResponse me(@AuthenticationPrincipal User user) {
        return AuthService.toUserResponse(user);
    }
}
