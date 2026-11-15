package com.mahila.service;

import com.mahila.dto.AuthResponse;
import com.mahila.dto.LoginRequest;
import com.mahila.dto.RegisterRequest;
import com.mahila.model.HealthProfile;
import com.mahila.model.User;
import com.mahila.repository.HealthProfileRepository;
import com.mahila.repository.UserRepository;
import com.mahila.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private HealthProfileRepository healthProfileRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtils jwtUtils;
    @InjectMocks private AuthService authService;

    @BeforeEach
    void configurePasswordAndTokenMocks() {
        lenient().when(passwordEncoder.encode("safe-pass-123")).thenReturn("bcrypt-hash");
        lenient().when(jwtUtils.generateJwtToken("new@example.com", 42L)).thenReturn("signed-jwt");
    }

    @Test
    void registerCreatesHashedUserAndReturnsToken() {
        RegisterRequest request = new RegisterRequest();
        request.setName("New User");
        request.setEmail("new@example.com");
        request.setPassword("safe-pass-123");
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(42L);
            return user;
        });
        when(healthProfileRepository.save(any(HealthProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthResponse response = authService.register(request);

        assertEquals("signed-jwt", response.getToken());
        assertEquals(42L, response.getUserId());
        assertEquals("new@example.com", response.getEmail());
        verify(passwordEncoder).encode("safe-pass-123");
        verify(userRepository).save(argThat(user -> "bcrypt-hash".equals(user.getPasswordHash())));
        verify(healthProfileRepository).save(any(HealthProfile.class));
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() {
        RegisterRequest request = new RegisterRequest();
        request.setName("New User");
        request.setEmail("new@example.com");
        request.setPassword("safe-pass-123");
        when(userRepository.existsByEmail("new@example.com")).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> authService.register(request));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginReturnsTokenForMatchingPassword() {
        User user = User.builder().id(42L).name("New User").email("new@example.com")
                .passwordHash("bcrypt-hash").build();
        LoginRequest request = new LoginRequest();
        request.setEmail("new@example.com");
        request.setPassword("safe-pass-123");
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("safe-pass-123", "bcrypt-hash")).thenReturn(true);

        AuthResponse response = authService.login(request);

        assertEquals("signed-jwt", response.getToken());
        assertEquals(42L, response.getUserId());
    }

    @Test
    void loginRejectsMissingUserAndWrongPasswordWithUnauthorized() {
        LoginRequest request = new LoginRequest();
        request.setEmail("new@example.com");
        request.setPassword("safe-pass-123");
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> authService.login(request));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void registerRejectsPasswordsTooLongForBcrypt() {
        RegisterRequest request = new RegisterRequest();
        request.setName("New User");
        request.setEmail("new@example.com");
        request.setPassword("x".repeat(73));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> authService.register(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(userRepository);
    }

    @Test
    void registerDtoRejectsMissingFieldsAndMalformedEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setName(" ");
        request.setEmail("not-an-email");
        request.setPassword("");

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            var invalidFields = validator.validate(request).stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(java.util.stream.Collectors.toSet());
            assertTrue(invalidFields.contains("name"));
            assertTrue(invalidFields.contains("email"));
            assertTrue(invalidFields.contains("password"));
        }
    }
}
