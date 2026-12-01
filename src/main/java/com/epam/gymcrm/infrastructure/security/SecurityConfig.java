package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.LoginAttemptService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Spring Security setup of the REST API: stateless authentication with JWT.
 * <ul>
 *   <li>CORS: the browser's preflight is answered before authentication, see {@link CorsConfig}.</li>
 *   <li>Public: registration of trainees and trainers, login, and the Actuator health, info and prometheus
 *       endpoints.</li>
 *   <li>{@code POST /logout}: handled by the Spring Security logout filter before the access rules; it revokes
 *       the token of the request, see {@link JwtLogoutHandler}.</li>
 *   <li>{@code /trainees/{username}/...} and {@code /trainers/{username}/...}: only the owner of the username and
 *       only with an active account, except the activation endpoint, which a deactivated owner may call.</li>
 *   <li>Everything else: any logged-in user with an active account.</li>
 * </ul>
 * There is no session and no CSRF protection: the token travels in the Authorization header, which a browser
 * never adds by itself, so a forged cross-site request cannot carry it.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    /** The {username} path variable must be the caller's own username. */
    private static final String OWNER = "#username == authentication.name";
    private static final String ACTIVE_OWNER = OWNER + " and hasAuthority('" + AccountUserDetails.ACTIVE + "')";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
                                                   AccountUserDetailsService userDetailsService,
                                                   RevokedTokenStore revokedTokens,
                                                   JwtLogoutHandler logoutHandler,
                                                   JsonSecurityErrorHandler errorHandler) throws Exception {
        return http
                // CORS rules from the corsConfigurationSource bean of CorsConfig
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // only POST: without CSRF Spring would log out on a GET too, and a GET must not change anything
                .logout(logout -> logout
                        .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/logout"))
                        .addLogoutHandler(logoutHandler)
                        .logoutSuccessHandler(logoutHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/trainees", "/trainers", "/login").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/trainees/{username}/active", "/trainers/{username}/active")
                        .access(new WebExpressionAuthorizationManager(OWNER))
                        .requestMatchers("/trainees/{username}/**", "/trainers/{username}/**")
                        .access(new WebExpressionAuthorizationManager(ACTIVE_OWNER))
                        .anyRequest().hasAuthority(AccountUserDetails.ACTIVE))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                // before the logout filter, so that the logout knows the caller and his token
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userDetailsService, revokedTokens),
                        LogoutFilter.class)
                .build();
    }

    /** Publishes the result of every password check, see {@link AuthenticationEventListener}. */
    @Bean
    public AuthenticationEventPublisher authenticationEventPublisher(ApplicationEventPublisher publisher) {
        return new DefaultAuthenticationEventPublisher(publisher);
    }

    /**
     * Checks a username and password: loads the account through {@link AccountUserDetailsService} and compares
     * the password with the stored BCrypt hash. Used by the login and by the password change. A username blocked
     * after too many failed attempts is refused before the check, see {@link LoginBlockingAuthenticationManager}.
     */
    @Bean
    public AuthenticationManager authenticationManager(AccountUserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder,
                                                       AuthenticationEventPublisher eventPublisher,
                                                       LoginAttemptService loginAttemptService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        ProviderManager manager = new ProviderManager(provider);
        manager.setAuthenticationEventPublisher(eventPublisher);
        return new LoginBlockingAuthenticationManager(manager, loginAttemptService);
    }
}
