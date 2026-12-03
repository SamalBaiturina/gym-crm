package com.epam.gymcrm.infrastructure.web.dto;

/** Generated username and password, returned once after registration, with a token to start at once. */
public record CredentialsResponse(String username, String password, String token) {

    @Override
    public String toString() {
        return "CredentialsResponse{username='" + username + "'}";
    }
}
