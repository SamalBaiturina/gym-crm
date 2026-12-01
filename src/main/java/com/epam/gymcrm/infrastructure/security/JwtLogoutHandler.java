package com.epam.gymcrm.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Logout with JWT, called by the Spring Security {@code LogoutFilter} on {@code POST /logout}. A token cannot be
 * taken back from the client, so the logout puts its id (jti) into {@link RevokedTokenStore}, and
 * {@link JwtAuthenticationFilter} rejects it from then on. Only the token of this request is revoked: other tokens
 * of the same user (another device) keep working. Answers 204, or 401 when the request has no valid token.
 */
@Component
public class JwtLogoutHandler implements LogoutHandler, LogoutSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(JwtLogoutHandler.class);

    private final RevokedTokenStore revokedTokens;
    private final JsonSecurityErrorHandler errorHandler;

    public JwtLogoutHandler(RevokedTokenStore revokedTokens, JsonSecurityErrorHandler errorHandler) {
        this.revokedTokens = revokedTokens;
        this.errorHandler = errorHandler;
    }

    /** Revokes the token that authenticated this request. */
    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        if (authentication != null && authentication.getCredentials() instanceof Jwt jwt) {
            revokedTokens.revoke(jwt.getId(), jwt.getExpiresAt());
            log.info("Logged out username={}", authentication.getName());
        }
    }

    /** 204 after a logout; 401 in the usual JSON when there was no valid token to log out with. */
    @Override
    public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response,
                                Authentication authentication) throws IOException {
        if (authentication == null) {
            errorHandler.commence(request, response, new InsufficientAuthenticationException("No valid token"));
            return;
        }
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }
}
