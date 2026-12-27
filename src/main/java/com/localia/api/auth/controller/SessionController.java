package com.localia.api.auth.controller;

import com.localia.api.auth.jwt.JwtService;
import com.localia.api.user.entity.User;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Extiende una sesión que sigue vigente, para que la pantalla de pedidos no se corte en pleno servicio. */
@RestController
@RequestMapping("/api/session")
public class SessionController {

    public record SessionResponse(String token) {
    }

    private final JwtService jwtService;

    public SessionController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    /** Responde 401 si pasó demasiado tiempo desde el último ingreso con Google. */
    @PostMapping("/renew")
    public ResponseEntity<SessionResponse> renew(
            @AuthenticationPrincipal User user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {
        return jwtService.renewToken(user, authorization.substring("Bearer ".length()))
                .map(token -> ResponseEntity.ok(new SessionResponse(token)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }
}
