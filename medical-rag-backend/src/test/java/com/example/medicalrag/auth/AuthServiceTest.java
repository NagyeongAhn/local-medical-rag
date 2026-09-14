package com.example.medicalrag.auth;
import org.junit.jupiter.api.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AuthServiceTest {
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final TokenService tokens = mock(TokenService.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AuthService service = new AuthService(users, encoder, tokens);
    @Test void registrationNormalizesEmailAndHashesPassword() {
        var result = service.register(new CredentialsRequest("User@Example.com", "password123"));
        var captor = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(users).saveAndFlush(captor.capture());
        assertEquals("user@example.com", result.email());
        assertNotEquals("password123", captor.getValue().getPasswordHash());
        assertTrue(encoder.matches("password123", captor.getValue().getPasswordHash()));
    }
    @Test void loginRejectsWrongPasswordAndIssuesTokenOnlyOnSuccess() {
        var user = new AppUser("user@example.com", encoder.encode("password123"));
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        assertThrows(AuthException.class, () -> service.login(new CredentialsRequest(user.getEmail(), "wrongpass")));
        verifyNoInteractions(tokens);
        service.login(new CredentialsRequest(user.getEmail(), "password123"));
        verify(tokens).issue(user.getId());
    }
    @Test void duplicateAndOverlongMultibytePasswordAreRejected() {
        when(users.saveAndFlush(any())).thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate"));
        assertEquals("EMAIL_ALREADY_EXISTS", assertThrows(AuthException.class,
                () -> service.register(new CredentialsRequest("a@example.com", "password123"))).code);
        assertEquals("INVALID_PASSWORD", assertThrows(AuthException.class,
                () -> service.register(new CredentialsRequest("a@example.com", "가".repeat(25)))).code);
    }
}
