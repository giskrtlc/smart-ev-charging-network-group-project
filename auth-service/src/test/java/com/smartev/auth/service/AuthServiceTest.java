package com.smartev.auth.service;

import com.smartev.auth.domain.Role;
import com.smartev.auth.domain.User;
import com.smartev.auth.dto.AuthDtos.LoginRequest;
import com.smartev.auth.dto.AuthDtos.RegisterRequest;
import com.smartev.auth.repository.UserRepository;
import com.smartev.common.error.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository users;
    @Mock
    TokenService tokenService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, tokenService);
    }

    @Test
    void registerStoresOnlyTheBcryptHashAndNormalisesEmail() {
        when(users.saveAndFlush(any(User.class))).thenAnswer(i -> i.getArgument(0));

        service.register(new RegisterRequest("  Ada@Example.COM ", "secret-password", "Ada"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ada@example.com");
        assertThat(saved.getValue().getPasswordHash()).startsWith("$2").doesNotContain("secret-password");
        assertThat(encoder.matches("secret-password", saved.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("ada@example.com", "secret-password", "Ada")))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void loginFailsWithSameErrorForUnknownUserAndWrongPassword() {
        when(users.findByEmail("ada@example.com"))
                .thenReturn(Optional.of(new User("ada@example.com", encoder.encode("right-password"), "Ada", Role.USER)));
        when(users.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        for (String email : new String[]{"ada@example.com", "ghost@example.com"}) {
            assertThatThrownBy(() -> service.login(new LoginRequest(email, "wrong-password")))
                    .isInstanceOfSatisfying(ApiException.class,
                            ex -> assertThat(ex.getCode()).isEqualTo("BAD_CREDENTIALS"));
        }
    }
}
