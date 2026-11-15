package com.mahila.service;

import com.mahila.dto.MigrationSyncPayload;
import com.mahila.dto.MoodDTO;
import com.mahila.model.User;
import com.mahila.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MigrationServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private HealthProfileRepository healthProfileRepository;
    @Mock private SymptomRepository symptomRepository;
    @Mock private ContactRepository contactRepository;
    @Mock private PeriodService periodService;
    @Mock private MoodService moodService;
    @Mock private UserService userService;
    @InjectMocks private MigrationService migrationService;

    @Test
    void migratedMoodIsSavedForAuthenticatedUserRatherThanPayloadEmail() {
        User owner = User.builder().id(41L).email("owner@example.com").name("Owner").passwordHash("hash").build();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
        MoodDTO mood = MoodDTO.builder().moodType("CALM").intensity(4)
                .loggedDate(LocalDate.of(2026, 10, 28)).build();
        MigrationSyncPayload payload = MigrationSyncPayload.builder()
                .email("attacker@example.com").moods(List.of(mood)).build();

        migrationService.syncLegacyData("owner@example.com", payload);

        verify(moodService).saveMood("owner@example.com", mood);
    }
}
