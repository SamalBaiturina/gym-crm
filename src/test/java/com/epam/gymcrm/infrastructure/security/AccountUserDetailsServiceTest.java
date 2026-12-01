package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.service.AuthenticationService;
import com.epam.gymcrm.application.service.UserAccount;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountUserDetailsServiceTest {

    @Mock
    private AuthenticationService authenticationService;
    @InjectMocks
    private AccountUserDetailsService service;

    private static Set<String> authorities(AccountUserDetails details) {
        return details.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }

    @Test
    void anActiveAccountHasItsRoleAndTheActiveAuthority() {
        when(authenticationService.findAccount("John.Smith"))
                .thenReturn(Optional.of(new UserAccount("John.Smith", "hash", Role.TRAINEE, true)));

        AccountUserDetails details = service.loadUserByUsername("John.Smith");

        assertEquals("John.Smith", details.getUsername());
        assertEquals("hash", details.getPassword());
        assertEquals(Set.of("ROLE_TRAINEE", AccountUserDetails.ACTIVE), authorities(details));
        assertEquals(new AuthenticatedUser("John.Smith", Role.TRAINEE, true), details.toAuthenticatedUser());
    }

    @Test
    void aDeactivatedAccountHasOnlyItsRoleButCanStillLogIn() {
        when(authenticationService.findAccount("Anna.Brown"))
                .thenReturn(Optional.of(new UserAccount("Anna.Brown", "hash", Role.TRAINER, false)));

        AccountUserDetails details = service.loadUserByUsername("Anna.Brown");

        assertEquals(Set.of("ROLE_TRAINER"), authorities(details));
        assertTrue(details.isEnabled());
        assertTrue(details.isAccountNonLocked());
    }

    @Test
    void anUnknownUsernameThrows() {
        when(authenticationService.findAccount("nobody")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("nobody"));
    }

        @Test
    void withTheRoleFromTheTokenTheAccountIsLoadedFromThatRoleOnly() {
        when(authenticationService.findAccount("Anna.Brown", Role.TRAINER))
                .thenReturn(Optional.of(new UserAccount("Anna.Brown", "hash", Role.TRAINER, true)));

        AccountUserDetails details = service.loadAccount("Anna.Brown", Role.TRAINER);

        assertEquals(new AuthenticatedUser("Anna.Brown", Role.TRAINER, true), details.toAuthenticatedUser());
    }

    @Test
    void aDeletedAccountOfATokenThrows() {
        when(authenticationService.findAccount("John.Smith", Role.TRAINEE)).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.loadAccount("John.Smith", Role.TRAINEE));
    }
}
