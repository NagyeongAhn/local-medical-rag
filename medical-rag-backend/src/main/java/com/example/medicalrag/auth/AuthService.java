package com.example.medicalrag.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    public record UserResponse(UUID id, String email) {}

    public UserResponse register(CredentialsRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new AuthException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
        var user = new AppUser(normalizeEmail(request.email()), passwords.encode(request.password()));
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new AuthException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "이미 등록된 이메일입니다.");
        }
        return new UserResponse(user.getId(), user.getEmail());
    }
    public TokenService.LoginResponse login(CredentialsRequest request) {
        var user = users.findByEmail(normalizeEmail(request.email()));
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72
                || user.isEmpty() || !passwords.matches(request.password(), user.get().getPasswordHash()))
            throw new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "이메일 또는 비밀번호가 올바르지 않습니다.");
        return tokens.issue(user.get().getId());
    }
    public UserResponse me() {
        var user = users.findById(CurrentUser.id()).orElseThrow(() ->
                new AuthException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요합니다."));
        return new UserResponse(user.getId(), user.getEmail());
    }
    private static String normalizeEmail(String email) { return email.strip().toLowerCase(Locale.ROOT); }
}
