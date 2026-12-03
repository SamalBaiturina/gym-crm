package com.epam.gymcrm.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * CORS settings from {@code gymcrm.cors.*}: the origins (scheme, host and port) of the web pages that may call the
 * API from a browser. A comma-separated value of CORS_ALLOWED_ORIGINS becomes a list. No origins means that no
 * other web page may call the API.
 */
@ConfigurationProperties("gymcrm.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
