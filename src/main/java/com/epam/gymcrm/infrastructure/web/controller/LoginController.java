package com.epam.gymcrm.infrastructure.web.controller;

import com.epam.gymcrm.application.service.TraineeService;
import com.epam.gymcrm.application.service.TrainerService;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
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

/** Login and password change. The password is checked by Spring Security against the stored hash. */
@Tag(name = "Login", description = "Login and password change. The login returns a JWT; every protected call "
        + "sends it in the Authorization: Bearer header.")
@RestController
@RequestMapping("/login")
public class LoginController {

    private static final Logger log = LoggerFactory.getLogger(LoginController.class);

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TraineeService traineeService;
    private final TrainerService trainerService;

    public LoginController(AuthenticationManager authenticationManager, JwtService jwtService,
                           TraineeService traineeService, TrainerService trainerService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.traineeService = traineeService;
        this.trainerService = trainerService;
    }

    /** Checks the username and password with Spring Security and returns a new token. */
    @Operation(summary = "Log in",
            description = "Public endpoint. Returns a JWT for the Authorization: Bearer header. "
                    + "A deactivated user can log in too, so that he can activate himself.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The token"),
                    @ApiResponse(responseCode = "400", description = "Invalid request body"),
                    @ApiResponse(responseCode = "401", description = "Wrong username or password")})
    @PostMapping
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        log.info("Issued a token for username={}", authentication.getName());
        return new TokenResponse(jwtService.issue(authentication.getName()));
    }

    /**
     * Replaces the password of the caller. The old password is checked again, so a stolen token alone is not
     * enough to take over the account.
     */
    @Operation(summary = "Change the password",
            description = "The old password must be given and is checked again.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password changed"),
                    @ApiResponse(responseCode = "400", description = "Invalid request body"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid token, or a wrong old password"),
                    @ApiResponse(responseCode = "403", description = "The account is deactivated")})
    @PutMapping
    public void changePassword(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
                               @Valid @RequestBody ChangePasswordRequest request) {
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(user.username(), request.oldPassword()));
        switch (user.role()) {
            case TRAINEE -> traineeService.changePassword(user, request.newPassword());
            case TRAINER -> trainerService.changePassword(user, request.newPassword());
        }
    }
}
