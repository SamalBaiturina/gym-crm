package com.epam.gymcrm.application.service;

import com.epam.gymcrm.domain.model.UserProfile;

/**
 * The result of a registration: the saved profile, whose user holds only the password hash, and the generated
 * plain password. The caller shows the password to the user once; later it cannot be recovered from the hash.
 * toString never prints the password.
 */
public record Registered<T extends UserProfile<T>>(T profile, String generatedPassword) {

    @Override
    public String toString() {
        return "Registered{profile=" + profile + "}";
    }
}
