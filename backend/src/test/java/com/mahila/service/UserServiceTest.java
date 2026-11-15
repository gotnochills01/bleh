package com.mahila.service;

import com.mahila.dto.UserProfileDTO;
import com.mahila.model.HealthProfile;
import com.mahila.model.User;
import com.mahila.repository.HealthProfileRepository;
import com.mahila.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private HealthProfileRepository healthProfileRepository;
    @InjectMocks private UserService userService;

    @Test
    void profileFieldsSaveToTheAuthenticatedUsersProfileAndReturnOnRead() {
        User owner = User.builder().id(17L).name("Anjali").email("anjali@example.com").passwordHash("hash").build();
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(healthProfileRepository.findByUserId(17L)).thenReturn(Optional.empty());
        when(healthProfileRepository.save(any(HealthProfile.class))).thenAnswer(call -> call.getArgument(0));

        UserProfileDTO update = UserProfileDTO.builder()
                .diagnosedConditions("Asthma")
                .city("Pune")
                .build();
        UserProfileDTO saved = userService.updateProfile(owner.getEmail(), update);

        assertEquals(17L, saved.getUserId());
        assertEquals("Asthma", saved.getDiagnosedConditions());
        assertEquals("Pune", saved.getCity());
        verify(healthProfileRepository).save(argThat(profile ->
                profile.getUser().getId().equals(17L)
                        && "Asthma".equals(profile.getDiagnosedConditions())
                        && "Pune".equals(profile.getCity())));
    }

    @Test
    void clientSuppliedUserIdCannotSelectAnotherUsersProfile() {
        User owner = User.builder().id(17L).name("Anjali").email("anjali@example.com").passwordHash("hash").build();
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(healthProfileRepository.findByUserId(17L)).thenReturn(Optional.empty());
        when(healthProfileRepository.save(any(HealthProfile.class))).thenAnswer(call -> call.getArgument(0));
        UserProfileDTO update = UserProfileDTO.builder().userId(999L).diagnosedConditions("Asthma").build();

        UserProfileDTO saved = userService.updateProfile(owner.getEmail(), update);

        assertEquals(17L, saved.getUserId());
        verify(healthProfileRepository).findByUserId(17L);
        verify(healthProfileRepository, never()).findByUserId(999L);
    }
}
