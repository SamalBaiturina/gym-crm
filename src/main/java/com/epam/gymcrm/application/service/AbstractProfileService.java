package com.epam.gymcrm.application.service;

import com.epam.gymcrm.application.port.out.PasswordHasher;
import com.epam.gymcrm.application.port.out.PasswordVerifier;
import com.epam.gymcrm.application.port.out.ProfileDao;
import com.epam.gymcrm.application.port.out.UsageMetrics;
import com.epam.gymcrm.domain.exception.NotFoundException;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import com.epam.gymcrm.domain.model.User;
import com.epam.gymcrm.domain.model.UserProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Account behaviour shared by trainees and trainers: creation with generated credentials, lookup,
 * password change, update of the names and activation. Subclasses add only what differs.
 * <p>
 * The operations on an existing account take an {@link AuthenticatedUser}: the caller has already been
 * authenticated (by the web layer), so the services load the account by username. Only the password change
 * checks the password again, through the {@link PasswordVerifier} port.
 * <p>
 * Passwords are stored only as salted hashes made through the {@link PasswordHasher} port; {@code User.password}
 * always holds the hash.
 */
public abstract class AbstractProfileService<T extends UserProfile<T>> {

    /** BCrypt uses only the first 72 bytes of a password, so a longer new password is rejected. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final Logger log = LoggerFactory.getLogger(getClass());

    private final Role role;
    private final String roleName;
    private UsernameGenerator usernameGenerator;
    private PasswordGenerator passwordGenerator;
    private PasswordHasher passwordHasher;
    private PasswordVerifier passwordVerifier;
    private UsageMetrics usageMetrics;

    /** @param role the role served by this service: it is used in validation and log messages */
    protected AbstractProfileService(Role role) {
        this.role = role;
        this.roleName = role.name().toLowerCase(Locale.ROOT);
    }

    @Autowired
    public void setUsernameGenerator(UsernameGenerator usernameGenerator) {
        this.usernameGenerator = usernameGenerator;
    }

    @Autowired
    public void setPasswordGenerator(PasswordGenerator passwordGenerator) {
        this.passwordGenerator = passwordGenerator;
    }

    @Autowired
    public void setPasswordHasher(PasswordHasher passwordHasher) {
        this.passwordHasher = passwordHasher;
    }

    @Autowired
    public void setPasswordVerifier(PasswordVerifier passwordVerifier) {
        this.passwordVerifier = passwordVerifier;
    }

    @Autowired
    public void setUsageMetrics(UsageMetrics usageMetrics) {
        this.usageMetrics = usageMetrics;
    }

    /** The role served by this service. Public, so that it also works through the transactional proxy. */
    public Role role() {
        return role;
    }

    /** The storage of this kind of profile. */
    protected abstract ProfileDao<T> dao();

    /** Takes the fields that differ between roles from changes and keeps the rest from existing. */
    protected abstract T applyChanges(T existing, T changes);

    /** Role-specific checks of a profile; the common ones are done by the base class. */
    protected void validateDetails(T profile) {
    }

    /**
     * Loads the profile of an already authenticated user. The password is not checked here.
     *
     * @throws com.epam.gymcrm.domain.exception.ForbiddenOperationException if the user has another role
     * @throws NotFoundException if the account no longer exists
     */
    protected T load(AuthenticatedUser user) {
        user.requireRole(role);
        return dao().findByUsername(user.username()).orElseThrow(() -> {
            log.warn("Authenticated {} username={} not found", roleName, user.username());
            return new NotFoundException(roleName.substring(0, 1).toUpperCase(Locale.ROOT)
                    + roleName.substring(1) + " not found: " + user.username());
        });
    }

    /**
     * Creates a profile; username and password are generated. Only the hash of the password is stored, and the
     * saved profile keeps it; the plain generated password is returned next to the profile, see {@link Registered}.
     */
    @Transactional
    public Registered<T> create(T profile) {
        validate(profile, "create " + roleName);
        User user = profile.user();
        String username = usernameGenerator.generate(user.firstName(), user.lastName());
        String password = passwordGenerator.generate();
        T saved = dao().save(profile.withUser(user.withCredentials(username, passwordHasher.hash(password))));
        log.info("Created {} id={}, username={}", roleName, saved.id(), username);
        usageMetrics.registrationCompleted(role);
        return new Registered<>(saved, password);
    }

    @Transactional(readOnly = true)
    public T getByUsername(AuthenticatedUser user) {
        return load(user);
    }

    /**
     * Replaces the password of the authenticated user. The old password is checked first, with the same rules as
     * the login (a wrong one counts as a failed attempt), so a stolen token alone cannot change the password.
     * Only the hash of the new password is stored.
     */
    @Transactional
    public void changePassword(AuthenticatedUser user, String oldPassword, String newPassword) {
        passwordVerifier.verify(user.username(), oldPassword);
        Validation.validated("change password of " + roleName + " username=" + user.username(), () -> {
            Validation.requireText(newPassword, "newPassword");
            Validation.requireMaxBytes(newPassword, MAX_PASSWORD_BYTES, "newPassword");
        });
        T profile = load(user);
        dao().save(profile.withUser(profile.user().withPassword(passwordHasher.hash(newPassword))));
        log.info("Password changed for {} username={}", roleName, user.username());
    }

    /** Updates the names and the role-specific fields; username, password and the active flag stay the same. */
    @Transactional
    public T update(AuthenticatedUser user, T changes) {
        return doUpdate(user, changes, null);
    }

    /** Same as update, and also sets the active flag to the given value. */
    protected T updateWithActive(AuthenticatedUser user, T changes, boolean active) {
        return doUpdate(user, changes, active);
    }

    private T doUpdate(AuthenticatedUser user, T changes, Boolean active) {
        T existing = load(user);
        validate(changes, "update " + roleName + " username=" + user.username());
        User updated = existing.user().withNames(changes.user().firstName(), changes.user().lastName());
        if (active != null) {
            updated = updated.withActive(active);
        }
        T saved = dao().save(applyChanges(existing.withUser(updated), changes));
        log.info("Updated {} username={}", roleName, user.username());
        return saved;
    }

    /** Flips the active flag on every call (not idempotent) and returns the new value. */
    @Transactional
    public boolean toggleActive(AuthenticatedUser user) {
        T profile = load(user);
        boolean active = !profile.user().isActive();
        dao().save(profile.withUser(profile.user().withActive(active)));
        log.info("Set active={} for {} username={}", active, roleName, user.username());
        return active;
    }

    private void validate(T profile, String context) {
        Validation.validated(context, () -> {
            Validation.requireNotNull(profile, roleName);
            Validation.requireUser(profile.user());
            validateDetails(profile);
        });
    }
}
