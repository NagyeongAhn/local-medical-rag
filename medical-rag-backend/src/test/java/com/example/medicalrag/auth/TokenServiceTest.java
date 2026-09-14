package com.example.medicalrag.auth;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class TokenServiceTest {
    @Test void storesOnlyTokenHashAndChecksExpiration() {
        var jdbc = mock(JdbcTemplate.class);
        var tokens = new TokenService(jdbc);
        var user = UUID.randomUUID();
        var result = tokens.issue(user);
        assertEquals(43, result.accessToken().length());
        verify(jdbc).update("INSERT INTO auth_token(token_hash, user_id, expires_at) VALUES (?, ?, ?)",
                TokenService.hash(result.accessToken()), user, result.expiresAt());
        assertNotEquals(result.accessToken(), TokenService.hash(result.accessToken()));
        when(jdbc.queryForList("SELECT user_id FROM auth_token WHERE token_hash = ? AND expires_at > CURRENT_TIMESTAMP",
                UUID.class, TokenService.hash(result.accessToken()))).thenReturn(List.of(user));
        assertEquals(Optional.of(user), tokens.authenticate(result.accessToken()));
        assertTrue(tokens.authenticate("invalid").isEmpty());
        tokens.revoke(result.accessToken());
        verify(jdbc).update("DELETE FROM auth_token WHERE token_hash = ?", TokenService.hash(result.accessToken()));
    }
}
