package com.epam.gymcrm.infrastructure.web.dto;

/** The JWT returned by the login. toString never prints the token. */
public record TokenResponse(String token) {

    @Override
    public String toString() {
        return "TokenResponse{}";
    }
}
