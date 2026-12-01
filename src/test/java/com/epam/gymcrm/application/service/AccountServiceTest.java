package com.epam.gymcrm.application.service;

import com.epam.gymcrm.domain.model.AuthenticatedUser;
import com.epam.gymcrm.domain.model.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The password change goes to the profile service of the caller's role. */
@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private TraineeService traineeService;
    @Mock
    private TrainerService trainerService;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        when(traineeService.role()).thenReturn(Role.TRAINEE);
        when(trainerService.role()).thenReturn(Role.TRAINER);
        accountService = new AccountService(List.of(traineeService, trainerService));
    }

    @Test
    void aTraineeChangesThePasswordThroughTheTraineeService() {
        AuthenticatedUser john = new AuthenticatedUser("John.Smith", Role.TRAINEE, true);

        accountService.changePassword(john, "oldPass", "newPass");

        verify(traineeService).changePassword(john, "oldPass", "newPass");
        verify(trainerService, never()).changePassword(any(), any(), any());
    }

    @Test
    void aTrainerChangesThePasswordThroughTheTrainerService() {
        AuthenticatedUser anna = new AuthenticatedUser("Anna.Brown", Role.TRAINER, true);

        accountService.changePassword(anna, "oldPass", "newPass");

        verify(trainerService).changePassword(anna, "oldPass", "newPass");
        verify(traineeService, never()).changePassword(any(), any(), any());
    }
}
