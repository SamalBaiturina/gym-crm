package com.epam.gymcrm.application.service;

import com.epam.gymcrm.application.port.out.PasswordHasher;
import com.epam.gymcrm.application.port.out.TraineeDao;
import com.epam.gymcrm.application.port.out.TrainerDao;
import com.epam.gymcrm.application.port.out.UsageMetrics;
import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Credentials;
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

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceRoleTest {

    private static final String HASH = "hashed-secret";

    @Mock
    private TraineeDao traineeDao;
    @Mock
    private TrainerDao trainerDao;
    @Mock
    private PasswordHasher passwordHasher;
    @Mock
    private UsageMetrics usageMetrics;
    @InjectMocks
    private AuthenticationService service;

    private Trainee trainee() {
        User user = new User("John", "Smith", "John.Smith", HASH, true);
        return new Trainee(1L, user, LocalDate.of(2000, 1, 1), "Astana");
    }

    private Trainer trainer() {
        User user = new User("Anna", "Brown", "Anna.Brown", HASH, true);
        return new Trainer(5L, user, new TrainingType("YOGA"));
    }

    @Test
    void traineeCredentialsGiveTraineeRole() {
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee()));
        when(passwordHasher.matches("secret", HASH)).thenReturn(true);

        AuthenticatedUser user = service.authenticateAndLoad(new Credentials("John.Smith", "secret"));

        assertEquals(Role.TRAINEE, user.role());
        assertEquals("John.Smith", user.credentials().username());
        verifyNoInteractions(trainerDao);
    }

    @Test
    void trainerCredentialsGiveTrainerRole() {
        when(traineeDao.findByUsername("Anna.Brown")).thenReturn(Optional.empty());
        when(trainerDao.findByUsername("Anna.Brown")).thenReturn(Optional.of(trainer()));
        when(passwordHasher.matches("secret", HASH)).thenReturn(true);

        AuthenticatedUser user = service.authenticateAndLoad(new Credentials("Anna.Brown", "secret"));

        assertEquals(Role.TRAINER, user.role());
    }

    @Test
    void wrongPasswordThrows() {
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee()));
        when(trainerDao.findByUsername("John.Smith")).thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class,
                () -> service.authenticateAndLoad(new Credentials("John.Smith", "wrong")));
    }

    @Test
    void unknownUserThrows() {
        when(traineeDao.findByUsername("nobody")).thenReturn(Optional.empty());
        when(trainerDao.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class,
                () -> service.authenticateAndLoad(new Credentials("nobody", "secret")));
    }
}
