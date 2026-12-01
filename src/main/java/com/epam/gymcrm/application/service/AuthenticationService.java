package com.epam.gymcrm.application.service;

import com.epam.gymcrm.application.port.out.TraineeDao;
import com.epam.gymcrm.application.port.out.TrainerDao;
import com.epam.gymcrm.application.port.out.UsageMetrics;
import com.epam.gymcrm.domain.model.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * The application side of authentication. It finds the account of a username for the security layer and
 * records the result of every password check: the log, the failed-login counter and the brute-force protection
 * of {@link LoginAttemptService}. The password itself is compared with the stored hash by the security layer;
 * this service never sees it.
 */
@Service
public class AuthenticationService {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationService.class);

    private TraineeDao traineeDao;
    private TrainerDao trainerDao;
    private UsageMetrics usageMetrics;
    private LoginAttemptService loginAttemptService;

    @Autowired
    public void setTraineeDao(TraineeDao traineeDao) {
        this.traineeDao = traineeDao;
    }

    @Autowired
    public void setTrainerDao(TrainerDao trainerDao) {
        this.trainerDao = trainerDao;
    }

    @Autowired
    public void setUsageMetrics(UsageMetrics usageMetrics) {
        this.usageMetrics = usageMetrics;
    }

    @Autowired
    public void setLoginAttemptService(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    /**
     * Looks the account up by username: the trainees first, then the trainers (usernames are unique across both).
     */
    @Transactional(readOnly = true)
    public Optional<UserAccount> findAccount(String username) {
        return traineeDao.findByUsername(username)
                .map(trainee -> UserAccount.of(trainee.user(), Role.TRAINEE))
                .or(() -> trainerDao.findByUsername(username)
                        .map(trainer -> UserAccount.of(trainer.user(), Role.TRAINER)));
    }

    /** A login or a password change came with the right password: the failed attempts are cleared. */
    public void passwordAccepted(String username) {
        log.info("Password check passed for username={}", username);
        loginAttemptService.recordSuccess(username);
    }

    /** A login or a password change came with an unknown username or a wrong password: one more failed attempt. */
    public void passwordRejected(String username) {
        log.warn("Password check failed for username={}", username);
        usageMetrics.authenticationFailed();
        loginAttemptService.recordFailure(username);
    }
}
