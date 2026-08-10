package com.localia.api.auth.service;

import com.localia.api.auth.dto.AuthResponse;
import com.localia.api.auth.google.GoogleTokenService;
import com.localia.api.auth.google.GoogleUserInfo;
import com.localia.api.auth.jwt.JwtService;
import com.localia.api.user.dto.UserResponse;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final GoogleTokenService googleTokenService;
    private final UserRepository userRepository;
    private final JwtService jwtService;

    public AuthService(
            GoogleTokenService googleTokenService,
            UserRepository userRepository,
            JwtService jwtService
    ) {
        this.googleTokenService = googleTokenService;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse loginWithGoogle(String credential) {
        GoogleUserInfo googleUser = googleTokenService.verify(credential);

        User user = userRepository
                .findByGoogleSubject(googleUser.subject())
                .map(existingUser -> updateUser(existingUser, googleUser))
                .orElseGet(() -> createUser(googleUser));

        if (!user.isActive()) {
            throw new IllegalStateException("The user account is disabled");
        }

        String token = jwtService.generateToken(user);

        return new AuthResponse(
                token,
                new UserResponse(
                        user.getId(),
                        user.getName(),
                        user.getEmail(),
                        user.getPictureUrl()
                )
        );
    }

    private User createUser(GoogleUserInfo googleUser) {
        User user = new User();
        user.setGoogleSubject(googleUser.subject());
        user.setName(resolveName(googleUser));
        user.setEmail(googleUser.email().toLowerCase());
        user.setPictureUrl(googleUser.pictureUrl());
        user.setActive(true);

        return userRepository.save(user);
    }

    private User updateUser(User user, GoogleUserInfo googleUser) {
        user.setName(resolveName(googleUser));
        user.setEmail(googleUser.email().toLowerCase());
        user.setPictureUrl(googleUser.pictureUrl());

        return userRepository.save(user);
    }

    private String resolveName(GoogleUserInfo googleUser) {
        if (googleUser.name() == null || googleUser.name().isBlank()) {
            return googleUser.email();
        }

        return googleUser.name();
    }
}
