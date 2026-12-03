package com.epam.gymcrm.application.service;

import com.epam.gymcrm.domain.exception.ValidationException;
import com.epam.gymcrm.domain.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

/**
 * Checks that required fields are filled before create/update.
 */
final class Validation {

    private static final Logger log = LoggerFactory.getLogger(Validation.class);

    private Validation() {
    }

    /** Runs the checks; if one of them fails, logs a warning with the context and rethrows the exception. */
    static void validated(String context, Runnable checks) {
        try {
            checks.run();
        } catch (ValidationException e) {
            log.warn("Validation failed ({}): {}", context, e.getMessage());
            throw e;
        }
    }

    static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(field + " is required");
        }
    }

    static <T> T requireNotNull(T value, String field) {
        if (value == null) {
            throw new ValidationException(field + " is required");
        }
        return value;
    }

    static void requirePositive(int value, String field) {
        if (value <= 0) {
            throw new ValidationException(field + " must be positive");
        }
    }

    /**
     * Rejects a value longer than maxBytes in UTF-8. Bytes are counted, not characters: a Cyrillic letter
     * takes two bytes. A null value is accepted here; {@link #requireText} rejects it.
     */
    static void requireMaxBytes(String value, int maxBytes, String field) {
        if (value != null && value.getBytes(StandardCharsets.UTF_8).length > maxBytes) {
            throw new ValidationException(field + " must be at most " + maxBytes + " bytes");
        }
    }

    static void requireUser(User user) {
        requireNotNull(user, "user");
        requireText(user.firstName(), "firstName");
        requireText(user.lastName(), "lastName");
    }
}
