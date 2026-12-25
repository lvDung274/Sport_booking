package com.sportbooking.auth.controller;

import com.sportbooking.auth.dto.LoginRequest;
import com.sportbooking.auth.dto.LoginResponse;
import com.sportbooking.auth.dto.MessageResponse;
import com.sportbooking.auth.dto.RegisterRequest;
import com.sportbooking.auth.service.AuthService;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public MessageResponse register(@RequestBody RegisterRequest request) {
        authService.register(request);
        return new MessageResponse("Đăng ký thành công");
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "id", jwt.<Number>getClaim("id"),
                "role", jwt.getClaimAsString("role"),
                "iat", jwt.getIssuedAt().getEpochSecond(),
                "exp", jwt.getExpiresAt().getEpochSecond());
    }

    @GetMapping("/admin")
    public MessageResponse admin() {
        return new MessageResponse("Hello Admin");
    }
}
