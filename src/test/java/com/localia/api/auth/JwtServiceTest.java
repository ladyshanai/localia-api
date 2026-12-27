package com.localia.api.auth;

import com.localia.api.auth.jwt.JwtService;
import com.localia.api.user.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private final JwtService service = new JwtService(SECRET, 86_400_000);
    private final User user = user();

    @Test
    void session_canBeRenewed_untilThirtyDaysAfterTheLogin() {
        String renewed = service.renewToken(user, service.generateToken(user)).orElseThrow();
        assertThat(service.extractUserId(renewed)).isEqualTo(7);
        // Renovar una sesión renovada tampoco falla.
        assertThat(service.renewToken(user, renewed)).isPresent();

        assertThat(service.renewToken(user, token(29))).isPresent();
        assertThat(service.renewToken(user, token(31))).isEmpty();
        // La fecha de ingreso se conserva: renovar no la reinicia.
        assertThat(loginOf(service.renewToken(user, token(29)).orElseThrow())).isEqualTo(loginOf(token(29)));
    }

    @Test
    void sessionFromBeforeThisChange_canBeRenewed() {
        String old = Jwts.builder().subject("7").issuedAt(new Date())
                .expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS))).signWith(key()).compact();
        assertThat(service.renewToken(user, old)).isPresent();
    }

    private String token(int daysSinceLogin) {
        return Jwts.builder().subject("7")
                .claim("auth_time", Instant.now().minus(daysSinceLogin, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS).getEpochSecond())
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                .signWith(key()).compact();
    }

    private long loginOf(String token) {
        return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload().get("auth_time", Long.class);
    }

    private javax.crypto.SecretKey key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
    }

    private static User user() {
        User user = new User();
        user.setEmail("ana@example.com");
        ReflectionTestUtils.setField(user, "id", 7L);
        return user;
    }
}
