package com.mahila.service;

import com.mahila.dto.AuthResponse;
import com.mahila.dto.LoginRequest;
import com.mahila.dto.RegisterRequest;
import com.mahila.model.HealthProfile;
import com.mahila.model.User;
import com.mahila.repository.HealthProfileRepository;
import com.mahila.repository.UserRepository;
import com.mahila.security.JwtUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final HealthProfileRepository healthProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    public AuthService(UserRepository userRepository,
                       HealthProfileRepository healthProfileRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils) {
        this.userRepository = userRepository;
        this.healthProfileRepository = healthProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration details are required.");
        }
        String email = request.getEmail().trim();
        String name = request.getName().trim();
        if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered.");
        }

        User user = User.builder()
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .build();

        user = userRepository.save(user);

        HealthProfile profile = HealthProfile.builder()
                .user(user)
                .age(request.getAge() != null ? request.getAge() : 0)
                .preferredLanguage("en")
                .build();

        healthProfileRepository.save(profile);

        String token = jwtUtils.generateJwtToken(user.getEmail(), user.getId());

        return AuthResponse.builder()
                .token(token)
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .age(profile.getAge())
                .preferredLanguage(profile.getPreferredLanguage())
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Login details are required.");
        }
        User user = userRepository.findByEmail(request.getEmail().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }

        HealthProfile profile = healthProfileRepository.findByUserId(user.getId())
                .orElse(null);

        String token = jwtUtils.generateJwtToken(user.getEmail(), user.getId());

        return AuthResponse.builder()
                .token(token)
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .age(profile != null ? profile.getAge() : 0)
                .preferredLanguage(profile != null ? profile.getPreferredLanguage() : "en")
                .build();
    }
}
