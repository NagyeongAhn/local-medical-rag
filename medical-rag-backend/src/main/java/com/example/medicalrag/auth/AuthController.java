package com.example.medicalrag.auth;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService service;
    private final TokenService tokens;
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public AuthService.UserResponse register(@Valid @RequestBody CredentialsRequest request) {
        return service.register(request);
    }
    @PostMapping("/login")
    public TokenService.LoginResponse login(@Valid @RequestBody CredentialsRequest request) {
        return service.login(request);
    }
    @GetMapping("/me")
    public AuthService.UserResponse me() { return service.me(); }
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader("Authorization") String authorization) {
        tokens.revoke(authorization.substring(7));
    }
}
