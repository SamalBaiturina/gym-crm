package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.domain.model.Role;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Issues and checks the JSON Web Tokens of the API. A token is signed with HMAC-SHA256 (HS256) and the secret
 * from {@link JwtProperties}; it carries the username (sub), the role, a unique id (jti), the issuer (iss) and the
 * issue and expiry times. The role tells the server which table holds the account, so a request needs one query.
 * Nothing secret goes into a token: its payload is only Base64-encoded, anyone can read it.
 */
@Component
public class JwtService {

    static final String ISSUER = "gym-crm";
    static final String ROLE_CLAIM = "role";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration expiration;
    private final Clock clock;

    @Autowired
    public JwtService(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    /** With a given clock, so a test can issue a token that has already expired. */
    JwtService(JwtProperties properties, Clock clock) {
        SecretKey key = new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        // decode() checks the signature; the validators check the expiry time and the issuer
        nimbusDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        this.decoder = nimbusDecoder;
        this.expiration = properties.expiration();
        this.clock = clock;
    }

    /** Issues a new token for the user. Every call gives a different token (a new jti). */
    public String issue(String username, Role role) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(username)
                .claim(ROLE_CLAIM, role.name())
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /**
     * Checks the token and returns it with its claims: the username ({@code getSubject()}), the id ({@code getId()})
     * and the expiry time ({@code getExpiresAt()}).
     *
     * @throws JwtException if the token is malformed, signed with another key, expired or from another issuer
     */
    public Jwt parse(String token) {
        return decoder.decode(token);
    }

    /**
     * The role of a checked token.
     *
     * @throws BadJwtException if the token has no role or an unknown one, for example a token issued before
     *         the role claim was added
     */
    public Role role(Jwt jwt) {
        String claim = jwt.getClaimAsString(ROLE_CLAIM);
        for (Role role : Role.values()) {
            if (role.name().equals(claim)) {
                return role;
            }
        }
        throw new BadJwtException("The token has no valid role");
    }
}
