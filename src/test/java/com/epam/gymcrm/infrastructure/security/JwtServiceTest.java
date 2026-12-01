package com.epam.gymcrm.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.hibernate.validator.internal.util.Contracts.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final JwtProperties PROPERTIES =
            new JwtProperties("test-secret-that-is-at-least-32-bytes", Duration.ofMinutes(30));

    private final JwtService jwtService = new JwtService(PROPERTIES);

    @Test
    void anIssuedTokenCarriesTheUsername() {
        String token = jwtService.issue("John.Smith");

        assertEquals("John.Smith", jwtService.parse(token).getSubject());
    }

    @Test
    void everyTokenIsDifferent() {
        assertNotEquals(jwtService.issue("John.Smith"), jwtService.issue("John.Smith"));
    }

    @Test
    void aTokenSignedWithAnotherSecretIsRejected() {
        JwtService stranger = new JwtService(
                new JwtProperties("another-secret-that-is-32-bytes-long", Duration.ofMinutes(30)));

        String token = stranger.issue("John.Smith");

        assertThrows(JwtException.class, () -> jwtService.parse(token).getSubject());
    }

    @Test
    void anExpiredTokenIsRejected() {
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        String token = new JwtService(PROPERTIES, twoHoursAgo).issue("John.Smith");

        assertThrows(JwtException.class, () -> jwtService.parse(token).getSubject());
    }

    @Test
    void aTokenWithAChangedPayloadIsRejected() {
        String[] john = jwtService.issue("John.Smith").split("\\.");
        String[] anna = jwtService.issue("Anna.Brown").split("\\.");
        // Anna's payload with John's signature: the signature no longer matches the content
        String forged = john[0] + "." + anna[1] + "." + john[2];

        assertThrows(JwtException.class, () -> jwtService.parse(forged).getSubject());
    }

    @Test
    void textThatIsNotATokenIsRejected() {
        assertThrows(JwtException.class, () -> jwtService.parse("not-a-token").getSubject());
    }

    @Test
    void aTokenHasAnIdAndLivesForTheConfiguredTime() {
        Jwt jwt = jwtService.parse(jwtService.issue("John.Smith"));

        assertNotNull(jwt.getId());
        assertEquals(Duration.ofMinutes(30), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
    }
}
