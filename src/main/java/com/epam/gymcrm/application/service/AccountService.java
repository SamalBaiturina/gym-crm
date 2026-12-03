package com.epam.gymcrm.application.service;

import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Account operations that are the same for every role. The profile service of the caller's role is picked from
 * a map built at start-up, so the callers do not switch on the role.
 */
@Service
public class AccountService {

    private final Map<Role, AbstractProfileService<?>> servicesByRole = new EnumMap<>(Role.class);

    /** @param profileServices every profile service; Spring passes the trainee and the trainer service */
    public AccountService(List<AbstractProfileService<?>> profileServices) {
        profileServices.forEach(service -> servicesByRole.put(service.role(), service));
    }

    /**
     * Replaces the caller's password after checking his old one.
     *
     * @see AbstractProfileService#changePassword(AuthenticatedUser, String, String)
     */
    public void changePassword(AuthenticatedUser user, String oldPassword, String newPassword) {
        servicesByRole.get(user.role()).changePassword(user, oldPassword, newPassword);
    }
}
