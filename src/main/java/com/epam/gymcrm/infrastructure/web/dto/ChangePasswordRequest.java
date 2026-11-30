package com.epam.gymcrm.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of PUT /login. The username comes from the token; the old password is checked again. */
public record ChangePasswordRequest(@NotBlank String oldPassword, @NotBlank String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest{}";
    }
}
