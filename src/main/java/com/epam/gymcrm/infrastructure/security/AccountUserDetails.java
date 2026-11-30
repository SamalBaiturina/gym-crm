package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.UserAccount;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * An account as Spring Security sees it. The authorities are the role (ROLE_TRAINEE or ROLE_TRAINER) and,
 * for an active account, {@value #ACTIVE}. A deactivated user can still log in, otherwise he could never
 * activate himself; the rules in {@link SecurityConfig} let him reach only the activation endpoint.
 */
public record AccountUserDetails(UserAccount account) implements UserDetails {

    /** The authority of an active account; most endpoints require it. */
    public static final String ACTIVE = "ACCOUNT_ACTIVE";

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + account.role().name()));
        if (account.active()) {
            authorities.add(new SimpleGrantedAuthority(ACTIVE));
        }
        return authorities;
    }

    /** The stored BCrypt hash; Spring Security compares the given password with it. */
    @Override
    public String getPassword() {
        return account.passwordHash();
    }

    @Override
    public String getUsername() {
        return account.username();
    }

    /** The caller as the controllers and services see him. */
    public AuthenticatedUser toAuthenticatedUser() {
        return account.toAuthenticatedUser();
    }
}
