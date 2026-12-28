package org.finnexplorer.saasreview.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtUtilTest {

    private static final String SECRET = secretOf('a');
    private static final long ONE_HOUR_MS = 3_600_000;

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, ONE_HOUR_MS);
    private final UserPrincipal user =
            UserPrincipal.fromToken(UUID.randomUUID(), "user@example.com");

    @Test
    void tokenCarriesUserIdAndEmail() {
        Claims claims = jwtUtil.parseValidClaims(jwtUtil.generateToken(user)).orElseThrow();

        assertEquals(user.getId().toString(), claims.getSubject());
        assertEquals("user@example.com", claims.get("email", String.class));
    }

    @Test
    void rejectsExpiredToken() {
        String expired = new JwtUtil(SECRET, -ONE_HOUR_MS).generateToken(user);

        assertTrue(jwtUtil.parseValidClaims(expired).isEmpty());
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        String forged = new JwtUtil(secretOf('b'), ONE_HOUR_MS).generateToken(user);

        assertTrue(jwtUtil.parseValidClaims(forged).isEmpty());
    }

    @Test
    void rejectsTextThatIsNotAToken() {
        assertTrue(jwtUtil.parseValidClaims("not-a-token").isEmpty());
    }

    @Test
    void rejectsCompressedTokenEvenWhenCorrectlySigned() {
        String compressed =
                Jwts.builder()
                        .subject(user.getId().toString())
                        .expiration(new Date(System.currentTimeMillis() + ONE_HOUR_MS))
                        .compressWith(Jwts.ZIP.DEF)
                        .signWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET)))
                        .compact();

        assertTrue(jwtUtil.parseValidClaims(compressed).isEmpty());
    }

    private static String secretOf(char letter) {
        return Base64.getEncoder().encodeToString(String.valueOf(letter).repeat(32).getBytes());
    }
}
