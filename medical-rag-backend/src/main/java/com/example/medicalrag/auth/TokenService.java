package com.example.medicalrag.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.OffsetDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TokenService {
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    public record LoginResponse(String accessToken, String tokenType, OffsetDateTime expiresAt) {}

    public LoginResponse issue(UUID userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var expires = OffsetDateTime.now().plusHours(12);
        jdbc.update("DELETE FROM auth_token WHERE expires_at <= CURRENT_TIMESTAMP");
        jdbc.update("INSERT INTO auth_token(token_hash, user_id, expires_at) VALUES (?, ?, ?)",
                hash(token), userId, expires);
        return new LoginResponse(token, "Bearer", expires);
    }
    public Optional<UUID> authenticate(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return Optional.empty();
        return jdbc.queryForList("SELECT user_id FROM auth_token WHERE token_hash = ? AND expires_at > CURRENT_TIMESTAMP",
                UUID.class, hash(token)).stream().findFirst();
    }
    public void revoke(String token) {
        jdbc.update("DELETE FROM auth_token WHERE token_hash = ?", hash(token));
    }
    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
