package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.AuthenticationService;
import com.epam.gymcrm.domain.model.Role;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/** Loads accounts for Spring Security through the application's {@link AuthenticationService}. */
@Component
public class AccountUserDetailsService implements UserDetailsService {

    private final AuthenticationService authenticationService;

    public AccountUserDetailsService(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    /**
     * Used at login, when only the username is known: the trainees are searched first, then the trainers.
     *
     * @throws UsernameNotFoundException if there is no such account. At login Spring Security turns it into
     *         the same "bad credentials" answer as a wrong password, so the response does not reveal which
     *         usernames exist.
     */
    @Override
    public AccountUserDetails loadUserByUsername(String username) {
        return authenticationService.findAccount(username)
                .map(AccountUserDetails::new)
                .orElseThrow(() -> notFound(username));
    }

    /**
     * Used on every request with a token, which carries the role: one query to the table of that role.
     *
     * @throws UsernameNotFoundException if the account no longer exists
     */
    public AccountUserDetails loadAccount(String username, Role role) {
        return authenticationService.findAccount(username, role)
                .map(AccountUserDetails::new)
                .orElseThrow(() -> notFound(username));
    }

    private static UsernameNotFoundException notFound(String username) {
        return new UsernameNotFoundException("No account with username " + username);
    }
}
