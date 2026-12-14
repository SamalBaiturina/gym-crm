package com.epam.gymcrm.infrastructure.workload;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Issues the service tokens that Gym CRM sends to the Trainer Workload service. A token is a JWT signed with
 * HS256 and the secret shared by the two services (not the secret of the users' tokens). It names Gym CRM as the
 * issuer and the subject, the workload service as the audience, and carries the scope {@code workload.write}:
 * Gym CRM may only report trainings. A token lives a few minutes, so a stolen one is soon useless.
 */
@Component
public class ServiceTokenIssuer {

    static final String ISSUER = "gym-crm";
    static final String SCOPE = "workload.write";

    private final JwtEncoder encoder;
    private final String audience;
    private final Duration expiration;
    private final Clock clock;

    @Autowired
    public ServiceTokenIssuer(WorkloadClientProperties properties) {
        this(properties, Clock.systemUTC());
    }

    /** With a given clock, so a test can check the times. */
    ServiceTokenIssuer(WorkloadClientProperties properties, Clock clock) {
        SecretKey key = new SecretKeySpec(properties.token().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.audience = properties.token().audience();
        this.expiration = properties.token().expiration();
        this.clock = clock;
    }

    /** A new token for one call. */
    public String issue() {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(ISSUER)
                .audience(List.of(audience))
                .claim("scope", SCOPE)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
