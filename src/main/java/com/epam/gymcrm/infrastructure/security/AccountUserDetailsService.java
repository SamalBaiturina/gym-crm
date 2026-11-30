package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.AuthenticationService;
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
     * @throws UsernameNotFoundException if there is no such account. At login Spring Security turns it into
     *         the same "bad credentials" answer as a wrong password, so the response does not reveal which
     *         usernames exist.
     */
    @Override
    public AccountUserDetails loadUserByUsername(String username) {
        return authenticationService.findAccount(username)
                .map(AccountUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("No account with username " + username));
    }
}
