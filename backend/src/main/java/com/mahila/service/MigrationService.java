package com.mahila.service;

import com.mahila.dto.MigrationSyncPayload;
import com.mahila.dto.UserProfileDTO;
import com.mahila.model.*;
import com.mahila.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MigrationService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HealthProfileRepository healthProfileRepository;

    @Autowired
    private SymptomRepository symptomRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private PeriodService periodService;

    @Autowired
    private PeriodFlowLogService periodFlowLogService;

    @Autowired
    private MoodService moodService;

    @Autowired
    private ContactService contactService;

    @Autowired
    private SymptomService symptomService;

    @Autowired
    private UserService userService;

    @Transactional
    public void syncLegacyData(String authEmail, MigrationSyncPayload payload) {
        User user = userRepository.findByEmail(authEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (healthProfileRepository.findByUserId(user.getId()).isEmpty() && (payload.getAge() != null || payload.getName() != null || payload.getDateOfBirth() != null
                || payload.getWeightKg() != null || payload.getHeightCm() != null || payload.getBloodGroup() != null
                || payload.getCity() != null || payload.getEmergencyMedicalNotes() != null
                || payload.getDiagnosedConditions() != null)) {
            userService.updateProfile(authEmail, UserProfileDTO.builder()
                    .name(payload.getName())
                    .age(payload.getAge())
                    .dateOfBirth(payload.getDateOfBirth())
                    .weightKg(payload.getWeightKg())
                    .heightCm(payload.getHeightCm())
                    .bloodGroup(payload.getBloodGroup())
                    .city(payload.getCity())
                    .emergencyMedicalNotes(payload.getEmergencyMedicalNotes())
                    .diagnosedConditions(payload.getDiagnosedConditions())
                    .build());
        }

        if (payload.getPeriods() != null) {
            payload.getPeriods().forEach(dto -> {
                periodService.savePeriod(authEmail, dto);
            });
        }
        if (payload.getDeletedPeriodClientRecordIds() != null) payload.getDeletedPeriodClientRecordIds().forEach(k -> periodService.deletePeriodByClientKey(authEmail, k));
        if (payload.getPeriodFlowLogs() != null) payload.getPeriodFlowLogs().forEach(dto -> periodFlowLogService.saveFlowLog(authEmail, dto));
        if (payload.getDeletedPeriodFlowClientRecordIds() != null) payload.getDeletedPeriodFlowClientRecordIds()
                .forEach(k -> periodFlowLogService.deleteByClientKey(authEmail, k));
        if (payload.getDeletedMoodClientRecordIds() != null) payload.getDeletedMoodClientRecordIds().forEach(k -> moodService.deleteMoodByClientKey(authEmail, k));
        if (payload.getDeletedContactClientRecordIds() != null) payload.getDeletedContactClientRecordIds().forEach(k -> contactService.deleteContactByClientKey(authEmail, k));
        if (payload.getDeletedSymptomClientRecordIds() != null) payload.getDeletedSymptomClientRecordIds().forEach(k -> symptomService.deleteSymptomByClientKey(authEmail, k));

        if (payload.getSymptoms() != null) {
            payload.getSymptoms().forEach(dto -> symptomService.saveSymptom(authEmail, dto));
        }

        if (payload.getContacts() != null) {
            payload.getContacts().forEach(dto -> contactService.saveContact(authEmail, dto));
        }

        if (payload.getMoods() != null) {
            payload.getMoods().forEach(dto -> {
                if (dto.getMoodType() == null || dto.getMoodType().isBlank() || dto.getLoggedDate() == null) return;
                moodService.saveMood(authEmail, dto);
            });
        }
    }
}
