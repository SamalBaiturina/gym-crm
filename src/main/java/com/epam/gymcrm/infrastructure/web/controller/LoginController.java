package com.epam.gymcrm.infrastructure.web.controller;

import com.epam.gymcrm.application.service.AccountService;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.infrastructure.security.AccountUserDetails;
import com.epam.gymcrm.infrastructure.security.JwtService;
import com.epam.gymcrm.infrastructure.web.dto.ChangePasswordRequest;
import com.epam.gymcrm.infrastructure.web.dto.LoginRequest;
import com.epam.gymcrm.infrastructure.web.dto.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Login and password change. The passwords are checked by Spring Security against the stored hash. */
@Tag(name = "Login", description = "Login and password change. The login returns a JWT; every protected call "
        + "sends it in the Authorization: Bearer header.")
@RestController
@RequestMapping("/login")
public class LoginController {

    private static final Logger log = LoggerFactory.getLogger(LoginController.class);

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AccountService accountService;

    public LoginController(AuthenticationManager authenticationManager, JwtService jwtService,
                           AccountService accountService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.accountService = accountService;
    }

    /** Checks the username and password with Spring Security and returns a new token with the user's role. */
    @Operation(summary = "Log in",
            description = "Public endpoint. Returns a JWT for the Authorization: Bearer header. "
                    + "A deactivated user can log in too, so that he can activate himself.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The token"),
                    @ApiResponse(responseCode = "400", description = "Invalid request body"),
                    @ApiResponse(responseCode = "401", description = "Wrong username or password"),
                    @ApiResponse(responseCode = "429", description = "Blocked after too many failed logins")})
    @PostMapping
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        // after a successful check the principal is the account that AccountUserDetailsService loaded
        AccountUserDetails account = (AccountUserDetails) authentication.getPrincipal();
        log.info("Issued a token for username={}", account.getUsername());
        return new TokenResponse(jwtService.issue(account.getUsername(), account.account().role()));
    }

    /**
     * Replaces the password of the caller. The service checks the old password again, so a stolen token alone is
     * not enough to take over the account.
     */
    @Operation(summary = "Change the password",
            description = "The old password must be given and is checked again.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password changed"),
                    @ApiResponse(responseCode = "400", description = "Invalid request body"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid token, or a wrong old password"),
                    @ApiResponse(responseCode = "403", description = "The account is deactivated"),
                    @ApiResponse(responseCode = "429", description = "Blocked after too many failed password checks")})
    @PutMapping
    public void changePassword(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
                               @Valid @RequestBody ChangePasswordRequest request) {
        accountService.changePassword(user, request.oldPassword(), request.newPassword());
    }
}
