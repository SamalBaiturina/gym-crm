package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.infrastructure.web.logging.TransactionIdFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

/**
 * CORS rules: which web pages may call the API from a browser and what they may send and read.
 * {@code http.cors()} in {@link SecurityConfig} finds the {@code corsConfigurationSource} bean by its name and puts
 * a CorsFilter at the start of the security chain, so the browser's preflight (OPTIONS) is answered without a token
 * and error responses carry the CORS headers too.
 */
@Configuration
@EnableConfigurationProperties(CorsProperties.class)
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, TransactionIdFilter.HEADER));
        // the response headers that the page's JavaScript may read besides the simple ones
        cors.setExposedHeaders(List.of(TransactionIdFilter.HEADER, HttpHeaders.RETRY_AFTER, HttpHeaders.WWW_AUTHENTICATE));
        // no cookies: the token travels in the Authorization header, which is allowed above
        cors.setAllowCredentials(false);
        // the browser may reuse a preflight answer for an hour
        cors.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
