package com.epam.gymcrm.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of POST /login. toString never prints the password. */
public record LoginRequest(@NotBlank String username, @NotBlank String password) {

    @Override
    public String toString() {
        return "LoginRequest{username='" + username + "'}";
    }
}
