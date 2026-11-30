package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.application.port.out.PasswordHasher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Implements the {@link PasswordHasher} port with the Spring Security {@link PasswordEncoder} (BCrypt). */
@Component
public class SpringPasswordHasher implements PasswordHasher {

    private final PasswordEncoder passwordEncoder;

    public SpringPasswordHasher(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String hash(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    /** BCrypt reads the salt from the stored hash, hashes the given password with it and compares the results. */
    @Override
    public boolean matches(String rawPassword, String hash) {
        if (rawPassword == null || hash == null) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, hash);
    }
}
