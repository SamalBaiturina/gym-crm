package com.epam.gymcrm.integration;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Calls the REST API of the Trainer Workload container over HTTP, the way a client of that service does: with a
 * service token signed with the shared secret, Gym CRM as issuer and the workload service as audience.
 */
public class WorkloadServiceClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String baseUrl;
    private final String secret;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    public WorkloadServiceClient(String baseUrl, String secret) {
        this.baseUrl = baseUrl;
        this.secret = secret;
    }

    /** {@code GET /api/v1/workloads/{username}} with a valid read token. */
    public HttpResponse<String> getWorkload(String username) {
        return get("/api/v1/workloads/" + username, "Bearer " + readToken());
    }

    /** {@code GET /api/v1/workloads/{username}/years/{year}/months/{month}} with a valid read token. */
    public HttpResponse<String> getMonth(String username, int year, int month) {
        return get("/api/v1/workloads/" + username + "/years/" + year + "/months/" + month, "Bearer " + readToken());
    }

    /** {@code GET /api/v1/workloads/{username}} without the Authorization header. */
    public HttpResponse<String> getWorkloadWithoutToken(String username) {
        return get("/api/v1/workloads/" + username, null);
    }

    private HttpResponse<String> get(String path, String authorization) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(TIMEOUT).GET();
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("The Trainer Workload service did not answer GET " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling GET " + path, e);
        }
    }

    private String readToken() {
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("gym-crm")
                .subject("gym-crm")
                .audience(List.of("trainer-workload-service"))
                .claim("scope", "workload.read")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
