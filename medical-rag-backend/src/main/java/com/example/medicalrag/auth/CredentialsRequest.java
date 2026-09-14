package com.example.medicalrag.auth;
import jakarta.validation.constraints.*;
public record CredentialsRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String password) {}
