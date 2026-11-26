package com.collabsync.backend.service;

import com.collabsync.backend.domain.model.User;
import com.collabsync.backend.dto.AuthDtos.AuthResponse;
import com.collabsync.backend.dto.AuthDtos.LoginRequest;
import com.collabsync.backend.dto.AuthDtos.SignupRequest;
import com.collabsync.backend.dto.UserDtos.UserResponse;
import com.collabsync.backend.exception.AuthenticationFailedException;
import com.collabsync.backend.exception.ConflictException;
import com.collabsync.backend.repository.UserRepository;
import com.collabsync.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("Email is already registered");
        }
        if (userRepository.existsByUsernameIgnoreCase(request.username())) {
            throw new ConflictException("Username is taken");
        }
        User user = userRepository.save(new User(request.username(), request.email().toLowerCase(),
                request.fullName().trim(), passwordEncoder.encode(request.password())));
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        // Same message for unknown email and wrong password, so the endpoint cannot be used
        // to discover which emails have accounts.
        User user = userRepository.findByEmailIgnoreCase(request.email())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new AuthenticationFailedException("Invalid email or password"));
        return tokenFor(user);
    }

    private AuthResponse tokenFor(User user) {
        return new AuthResponse(jwtService.issue(user), jwtService.expirationMs(), UserResponse.from(user));
    }
}
