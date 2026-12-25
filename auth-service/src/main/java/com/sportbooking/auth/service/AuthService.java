package com.sportbooking.auth.service;

import com.sportbooking.auth.dto.LoginRequest;
import com.sportbooking.auth.dto.LoginResponse;
import com.sportbooking.auth.dto.RegisterRequest;
import com.sportbooking.auth.entity.User;
import com.sportbooking.auth.entity.enums.Gender;
import com.sportbooking.auth.entity.enums.Role;
import com.sportbooking.auth.exception.ApiException;
import com.sportbooking.auth.repository.UserRepository;
import com.sportbooking.auth.security.JwtService;
import java.nio.charset.StandardCharsets;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final String EMAIL_TAKEN = "Email đã tồn tại";
    private static final String MISSING_FIELDS = "Vui lòng nhập đầy đủ thông tin";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public void register(RegisterRequest request) {
        Gender gender = Gender.fromValue(request.gender())
                .orElseThrow(() -> ApiException.badRequest("Vui lòng chọn giới tính hợp lệ"));

        if (isBlank(request.name()) || isBlank(request.email()) || isBlank(request.password())) {
            throw ApiException.badRequest(MISSING_FIELDS);
        }
        if (request.name().length() > 100 || request.email().length() > 100
                || request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw ApiException.badRequest("Thông tin đăng ký quá dài");
        }
        if (users.findByEmail(request.email()).isPresent()) {
            throw ApiException.badRequest(EMAIL_TAKEN);
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setGender(gender);
        user.setRole(Role.CUSTOMER);

        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Another request registered the same email in between
            throw ApiException.badRequest(EMAIL_TAKEN);
        }
    }

    public LoginResponse login(LoginRequest request) {
        if (isBlank(request.email()) || isBlank(request.password())) {
            throw ApiException.badRequest(MISSING_FIELDS);
        }
        User user = users.findByEmail(request.email())
                .orElseThrow(() -> ApiException.badRequest("Email không tồn tại"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.badRequest("Sai mật khẩu");
        }

        return new LoginResponse("Đăng nhập thành công", jwtService.createToken(user),
                new LoginResponse.UserSummary(user.getId(), user.getName(), user.getRole()));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
