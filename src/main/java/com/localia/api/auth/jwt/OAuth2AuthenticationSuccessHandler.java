package com.localia.api.auth.jwt;

import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
public class OAuth2AuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Value("${app.frontend.oauth-success-url:http://localhost:4200}")
    private String frontendSuccessUrl;

    public OAuth2AuthenticationSuccessHandler(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {

        OAuth2User oauth2User =
                (OAuth2User) authentication.getPrincipal();

        String subject = oauth2User.getAttribute("sub");

        User user = userRepository
                .findByGoogleSubject(subject)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "No se encontró el usuario autenticado"
                        )
                );

        String token = jwtService.generateToken(user);

        String redirectUrl = UriComponentsBuilder
                .fromUriString(frontendSuccessUrl)
                .queryParam("token", token)
                .build()
                .encode()
                .toUriString();

        response.sendRedirect(redirectUrl);
    }
}