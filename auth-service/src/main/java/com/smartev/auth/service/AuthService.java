package com.smartev.auth.service;

import com.smartev.auth.domain.Role;
import com.smartev.auth.domain.User;
import com.smartev.auth.dto.AuthDtos.LoginRequest;
import com.smartev.auth.dto.AuthDtos.RegisterRequest;
import com.smartev.auth.dto.AuthDtos.TokenResponse;
import com.smartev.auth.dto.AuthDtos.UserResponse;
import com.smartev.auth.repository.UserRepository;
import com.smartev.common.error.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    /** Compared against when the e-mail is unknown so response time does not reveal registered users. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    public TokenResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        try {
            User user = users.saveAndFlush(new User(email, passwordEncoder.encode(request.password()),
                    request.fullName().trim(), Role.USER));
            return tokenFor(user);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent registration with the same address: the unique constraint wins.
            throw emailTaken();
        }
    }

    public TokenResponse login(LoginRequest request) {
        User user = users.findByEmail(normalize(request.email())).orElse(null);
        String hash = user == null ? dummyHash : user.getPasswordHash();
        if (!passwordEncoder.matches(request.password(), hash) || user == null) {
            throw ApiException.unauthorized("BAD_CREDENTIALS", "E-posta veya parola hatalı.");
        }
        return tokenFor(user);
    }

    public UserResponse profile(UUID userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Kullanıcı bulunamadı."));
    }

    private TokenResponse tokenFor(User user) {
        return new TokenResponse(tokenService.issue(user), "Bearer", tokenService.ttlSeconds(),
                UserResponse.from(user));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailTaken() {
        return ApiException.conflict("EMAIL_ALREADY_REGISTERED", "Bu e-posta adresi zaten kayıtlı.");
    }
}
