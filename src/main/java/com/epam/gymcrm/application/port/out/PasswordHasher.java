package com.epam.gymcrm.application.port.out;

/**
 * Turns a plain password into a one-way salted hash and checks a plain password against a stored hash.
 * The services store and compare passwords only through this port; the algorithm is chosen by the
 * infrastructure layer.
 */
public interface PasswordHasher {

    /** Returns a salted hash of the password. Hashing the same password twice gives different results. */
    String hash(String rawPassword);

    /**
     * Checks the plain password against a hash produced by {@link #hash(String)}.
     *
     * @return false if the password does not match or one of the values is null
     */
    boolean matches(String rawPassword, String hash);
}
