package org.finnexplorer.saasreview.jobs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/** Lets in only the scheduler's service account, proved by a Google signed token. */
@Component
class JobAuth {

    private final boolean configured;
    private final NimbusJwtDecoder decoder;

    JobAuth(
            @Value("${app.jobs.audience}") String audience,
            @Value("${app.jobs.caller}") String caller) {
        this.configured = !audience.isBlank() && !caller.isBlank();
        // Google's keys are fetched on the first call, not at start up.
        this.decoder =
                NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                        .build();
        this.decoder.setJwtValidator(validator(audience, caller));
    }

    static OAuth2TokenValidator<Jwt> validator(String audience, String caller) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer("https://accounts.google.com"),
                new JwtClaimValidator<Object>(
                        "aud",
                        value -> value != null && value.toString().equals("[" + audience + "]")),
                new JwtClaimValidator<String>("email", caller::equals),
                new JwtClaimValidator<Boolean>("email_verified", Boolean.TRUE::equals));
    }

    boolean allows(String authorizationHeader) {
        if (!configured
                || authorizationHeader == null
                || !authorizationHeader.startsWith("Bearer ")) {
            return false;
        }
        try {
            decoder.decode(authorizationHeader.substring("Bearer ".length()));
            return true;
        } catch (JwtException e) {
            return false;
        }
    }
}
