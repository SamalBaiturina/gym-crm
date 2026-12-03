package com.epam.gymcrm.application.port.out;

/**
 * Turns a plain password into a one-way salted hash before it is stored. The services store passwords only
 * through this port; the algorithm is chosen by the infrastructure layer. Checking a password at login is the
 * job of Spring Security, which uses the same encoder.
 */
public interface PasswordHasher {

    /** Returns a salted hash of the password. Hashing the same password twice gives different results. */
    String hash(String rawPassword);
}
