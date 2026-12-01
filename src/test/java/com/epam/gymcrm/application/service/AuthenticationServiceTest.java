package com.epam.gymcrm.application.service;

import com.epam.gymcrm.application.port.out.TraineeDao;
import com.epam.gymcrm.application.port.out.TrainerDao;
import com.epam.gymcrm.application.port.out.UsageMetrics;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import com.epam.gymcrm.domain.model.Trainee;
import com.epam.gymcrm.domain.model.Trainer;
import com.epam.gymcrm.domain.model.TrainingType;
import com.epam.gymcrm.domain.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private TraineeDao traineeDao;
    @Mock
    private TrainerDao trainerDao;
    @Mock
    private UsageMetrics usageMetrics;
    @Mock
    private LoginAttemptService loginAttemptService;
    @InjectMocks
    private AuthenticationService service;

    @Test
    void findsATraineeAccountWithTheStoredHash() {
        User user = new User("John", "Smith", "John.Smith", "hash", false);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(new Trainee(1L, user, null, null)));

        UserAccount account = service.findAccount("John.Smith").orElseThrow();

        assertEquals(new UserAccount("John.Smith", "hash", Role.TRAINEE, false), account);
        verifyNoInteractions(trainerDao);
    }

    @Test
    void findsATrainerAccountWhenThereIsNoSuchTrainee() {
        User user = new User("Anna", "Brown", "Anna.Brown", "hash", true);
        when(traineeDao.findByUsername("Anna.Brown")).thenReturn(Optional.empty());
        when(trainerDao.findByUsername("Anna.Brown"))
                .thenReturn(Optional.of(new Trainer(5L, user, new TrainingType("YOGA"))));

        UserAccount account = service.findAccount("Anna.Brown").orElseThrow();

        assertEquals(new UserAccount("Anna.Brown", "hash", Role.TRAINER, true), account);
    }

    @Test
    void anUnknownUsernameGivesNoAccount() {
        when(traineeDao.findByUsername("nobody")).thenReturn(Optional.empty());
        when(trainerDao.findByUsername("nobody")).thenReturn(Optional.empty());

        assertTrue(service.findAccount("nobody").isEmpty());
    }

    @Test
    void anAccountGivesTheAuthenticatedUserWithoutTheHash() {
        UserAccount account = new UserAccount("John.Smith", "secret-hash", Role.TRAINEE, true);

        assertEquals(new AuthenticatedUser("John.Smith", Role.TRAINEE, true), account.toAuthenticatedUser());
        assertFalse(account.toString().contains("secret-hash"));
    }

    @Test
    void aRejectedPasswordIsCountedAsAFailedAttempt() {
        service.passwordRejected("John.Smith");

        verify(usageMetrics).authenticationFailed();
        verify(loginAttemptService).recordFailure("John.Smith");
    }

    @Test
    void anAcceptedPasswordClearsTheFailedAttempts() {
        service.passwordAccepted("John.Smith");

        verify(loginAttemptService).recordSuccess("John.Smith");
    }

        @Test
    void withTheRoleOnlyTheTableOfThatRoleIsQueried() {
        User user = new User("Anna", "Brown", "Anna.Brown", "hash", true);
        when(trainerDao.findByUsername("Anna.Brown"))
                .thenReturn(Optional.of(new Trainer(5L, user, new TrainingType("YOGA"))));

        UserAccount account = service.findAccount("Anna.Brown", Role.TRAINER).orElseThrow();

        assertEquals(new UserAccount("Anna.Brown", "hash", Role.TRAINER, true), account);
        verifyNoInteractions(traineeDao);
    }
}
