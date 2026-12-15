package com.epam.gymcrm.component;

import com.epam.gymcrm.domain.model.Role;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Broken user tokens that Gym CRM must reject. They carry the same claims as a real token (issuer, username, role,
 * id), so the only thing wrong with each one is the problem named in the scenario.
 */
final class UserTokens {

    private static final String ISSUER = "gym-crm";
    private static final String OTHER_SECRET = "another-secret-that-is-long-enough-0123456789";

    private UserTokens() {
    }

    /** A token that expired 5 minutes ago, signed with the right secret. */
    static String expired(String secret, String username, Role role) {
        Instant expiresAt = Instant.now().minusSeconds(300);
        return sign(secret, username, role, expiresAt);
    }

    /** A token that is valid in every way except its signature: another key signed it. */
    static String signedWithAnotherKey(String username, Role role) {
        return sign(OTHER_SECRET, username, role, Instant.now().plusSeconds(300));
    }

    private static String sign(String secret, String username, Role role, Instant expiresAt) {
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(username)
                .claim("role", role.name())
                .id(UUID.randomUUID().toString())
                .issuedAt(expiresAt.minusSeconds(1800))
                .expiresAt(expiresAt)
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
