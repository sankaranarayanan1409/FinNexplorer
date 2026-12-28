package org.finnexplorer.saasreview.jobs;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JobAuthTest {

    private static final String AUDIENCE = "https://app.example";
    private static final String CALLER = "scheduler@example.iam.gserviceaccount.com";

    @Test
    void acceptsOnlyTheRightAudienceAndCaller() {
        assertTrue(valid(AUDIENCE, CALLER));
        assertFalse(valid("https://other.example", CALLER));
        assertFalse(valid(AUDIENCE, "someone@example.com"));
    }

    @Test
    void refusesEverythingWhenNotConfigured() {
        assertFalse(new JobAuth("", "").allows("Bearer anything"));
    }

    private boolean valid(String audience, String email) {
        Jwt token =
                Jwt.withTokenValue("t")
                        .header("alg", "RS256")
                        .issuer("https://accounts.google.com")
                        .audience(List.of(audience))
                        .claim("email", email)
                        .claim("email_verified", true)
                        .expiresAt(Instant.now().plusSeconds(60))
                        .build();
        return !JobAuth.validator(AUDIENCE, CALLER).validate(token).hasErrors();
    }
}
