package com.epam.gymcrm.infrastructure.workload;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Decodes the issued tokens the way the Trainer Workload service does: with the shared secret. */
class ServiceTokenIssuerTest {

    private static final String SECRET = "a-secret-that-is-long-enough-for-hs256-0123";

    private final ServiceTokenIssuer issuer = new ServiceTokenIssuer(new WorkloadClientProperties(
            "http://trainer-workload-service",
            new WorkloadClientProperties.Token(SECRET, "trainer-workload-service", Duration.ofMinutes(5))));

    private static NimbusJwtDecoder decoder(String secret) {
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Test
    void tokenNamesGymCrmTheWorkloadServiceAndTheWriteScope() {
        Jwt jwt = decoder(SECRET).decode(issuer.issue());

        // iss is a plain name, not a URL, so it is read as a string (getIssuer() would try to make a URL of it)
        assertThat(jwt.getClaimAsString(JwtClaimNames.ISS)).isEqualTo("gym-crm");
        assertThat(jwt.getSubject()).isEqualTo("gym-crm");
        assertThat(jwt.getAudience()).containsExactly("trainer-workload-service");
        assertThat(jwt.getClaimAsString("scope")).isEqualTo("workload.write");
    }

    @Test
    void tokenLivesTheConfiguredTime() {
        Jwt jwt = decoder(SECRET).decode(issuer.issue());

        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void everyTokenIsDifferent() {
        assertThat(issuer.issue()).isNotEqualTo(issuer.issue());
    }

    @Test
    void tokenCannotBeCheckedWithAnotherSecret() {
        String token = issuer.issue();

        assertThatThrownBy(() -> decoder("another-secret-that-is-long-enough-0123456789").decode(token))
                .isInstanceOf(JwtException.class);
    }
}
