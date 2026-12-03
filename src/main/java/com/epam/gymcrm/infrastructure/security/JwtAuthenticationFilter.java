package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.domain.model.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Reads the {@code Authorization: Bearer <token>} header, checks the token, rejects a token revoked by a logout
 * and loads the account. If all is fine, it puts the caller into the security context: the principal is an
 * {@link AuthenticatedUser}, the credentials are the verified {@link Jwt} (the logout needs its id), and the
 * authorities come from the account, so a deactivated or deleted account takes effect at once.
 * It never rejects a request itself: without a valid token the request stays anonymous, and the rules of
 * {@link SecurityConfig} answer 401 where a login is needed.
 * <p>
 * Not a Spring bean on purpose: Spring Boot registers every Filter bean in the servlet container, and this
 * filter must run only inside the Spring Security chain.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AccountUserDetailsService userDetailsService;
    private final RevokedTokenStore revokedTokens;

    public JwtAuthenticationFilter(JwtService jwtService, AccountUserDetailsService userDetailsService,
                                   RevokedTokenStore revokedTokens) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.revokedTokens = revokedTokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            authenticate(header.substring(PREFIX.length()).trim());
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        try {
            Jwt jwt = jwtService.parse(token);
            if (revokedTokens.isRevoked(jwt.getId())) {
                log.warn("Bearer token rejected: it was revoked by a logout, username={}", jwt.getSubject());
                return;
            }
            // the role from the token says which table to look in: one query per request
            AccountUserDetails account = userDetailsService.loadAccount(jwt.getSubject(), jwtService.role(jwt));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    account.toAuthenticatedUser(), jwt, account.getAuthorities()));
            SecurityContextHolder.setContext(context);
        } catch (JwtException | UsernameNotFoundException e) {
            // the token itself is never logged
            log.warn("Bearer token rejected: {}", e.getMessage());
        }
    }
}
