package com.localia.api.auth.jwt;

import com.localia.api.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    /** Cuándo entró con Google. Se conserva al renovar la sesión. */
    private static final String LOGIN_CLAIM = "auth_time";
    private static final Duration MAX_SESSION = Duration.ofDays(30);

    private final SecretKey signingKey;
    private final long expiration;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long expiration
    ) {
        this.signingKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(secret)
        );
        this.expiration = expiration;
    }

    public String generateToken(User user) {
        return generateToken(user, new Date());
    }

    /** Vacío si hay que volver a ingresar con Google. */
    public Optional<String> renewToken(User user, String token) {
        Claims claims = extractClaims(token);
        // Las sesiones abiertas antes de este cambio no tienen la fecha de ingreso.
        Date login = Optional.ofNullable(claims.get(LOGIN_CLAIM, Long.class))
                .map(seconds -> new Date(seconds * 1000))
                .orElseGet(claims::getIssuedAt);

        return login.toInstant().plus(MAX_SESSION).isBefore(new Date().toInstant())
                ? Optional.empty()
                : Optional.of(generateToken(user, login));
    }

    private String generateToken(User user, Date login) {
        Date now = new Date();
        Date expirationDate =
                new Date(now.getTime() + expiration);

        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim(LOGIN_CLAIM, login.getTime() / 1000)
                .issuedAt(now)
                .expiration(expirationDate)
                .signWith(signingKey)
                .compact();
    }

    public Long extractUserId(String token) {
        String subject = extractClaims(token).getSubject();
        return Long.valueOf(subject);
    }

    public boolean isTokenValid(String token) {
        try {
            extractClaims(token);
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    private Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}