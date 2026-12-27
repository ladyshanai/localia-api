package com.localia.api.auth.service;

import com.localia.api.auth.dto.AuthResponse;
import com.localia.api.auth.exception.UserDisabledException;
import com.localia.api.auth.google.GoogleTokenVerifierService;
import com.localia.api.auth.google.GoogleUserInfo;
import com.localia.api.auth.jwt.JwtService;
import com.localia.api.team.service.TeamService;
import com.localia.api.user.dto.UserResponse;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {

    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final TeamService teamService;

    public AuthService(
            GoogleTokenVerifierService googleTokenVerifierService,
            UserRepository userRepository,
            JwtService jwtService,
            TeamService teamService
    ) {
        this.googleTokenVerifierService = googleTokenVerifierService;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.teamService = teamService;
    }

    @Transactional
    public AuthResponse loginWithGoogle(String credential) {
        GoogleUserInfo googleUser = googleTokenVerifierService.verify(credential);

        User user = userRepository
                .findByGoogleSub(googleUser.subject())
                .map(existingUser -> updateUser(existingUser, googleUser))
                .orElseGet(() -> createUser(googleUser));

        if (!user.isActive()) {
            throw new UserDisabledException();
        }

        teamService.acceptPendingInvitations(user);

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
        String email = googleUser.email().toLowerCase(Locale.ROOT);

        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new IllegalStateException(
                    "A user with this email already exists"
            );
        }

        User user = new User();
        user.setGoogleSub(googleUser.subject());
        user.setName(resolveName(googleUser));
        user.setEmail(email);
        user.setPictureUrl(googleUser.pictureUrl());
        user.setActive(true);

        return userRepository.save(user);
    }

    private User updateUser(User user, GoogleUserInfo googleUser) {
        user.setName(resolveName(googleUser));
        user.setEmail(googleUser.email().toLowerCase(Locale.ROOT));
        user.setPictureUrl(googleUser.pictureUrl());

        return user;
    }

    private String resolveName(GoogleUserInfo googleUser) {
        if (googleUser.name() == null || googleUser.name().isBlank()) {
            return googleUser.email();
        }

        return googleUser.name();
    }
}
