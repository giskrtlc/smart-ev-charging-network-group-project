package com.smartev.auth.dto;

import com.smartev.auth.domain.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            // BCrypt only considers the first 72 bytes of a password.
            @NotBlank @Size(min = 8, max = 72, message = "Parola 8-72 karakter olmalı") String password,
            @NotBlank @Size(max = 100) String fullName) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(max = 72) String password) {
    }

    public record UserResponse(UUID id, String email, String fullName, String role) {

        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole().name());
        }
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
    }
}
