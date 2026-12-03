package com.mahila.service;

import com.mahila.dto.MigrationSyncPayload;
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
    private PeriodRepository periodRepository;

    @Autowired
    private SymptomRepository symptomRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private MoodRepository moodRepository;

    @Transactional
    public void syncLegacyData(String authEmail, MigrationSyncPayload payload) {
        User user = userRepository.findByEmail(authEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (payload.getAge() != null || payload.getDateOfBirth() != null || payload.getWeightKg() != null
                || payload.getHeightCm() != null || payload.getBloodGroup() != null || payload.getCity() != null
                || payload.getEmergencyMedicalNotes() != null || payload.getDiagnosedConditions() != null) {
            HealthProfile profile = healthProfileRepository.findByUserId(user.getId()).orElse(null);
            if (profile == null) {
                profile = HealthProfile.builder().user(user)
                        .age(payload.getAge() != null ? payload.getAge() : 0)
                        .dateOfBirth(payload.getDateOfBirth()).weightKg(payload.getWeightKg()).heightCm(payload.getHeightCm())
                        .bloodGroup(payload.getBloodGroup()).city(payload.getCity())
                        .emergencyMedicalNotes(payload.getEmergencyMedicalNotes())
                        .diagnosedConditions(payload.getDiagnosedConditions()).build();
                healthProfileRepository.save(profile);
            }
        }

        if (payload.getPeriods() != null) {
            payload.getPeriods().forEach(dto -> {
                if (dto.getClientRecordId() == null || dto.getClientRecordId().isBlank()
                        || periodRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).isPresent()) return;
                Period period = Period.builder()
                        .user(user)
                        .clientRecordId(dto.getClientRecordId())
                        .startDate(dto.getStartDate())
                        .endDate(dto.getEndDate())
                        .flowLevel(dto.getFlowLevel() != null ? dto.getFlowLevel() : "MEDIUM")
                        .painScale(dto.getPainScale() != null ? dto.getPainScale() : 0)
                        .notes(dto.getNotes())
                        .build();
                periodRepository.save(period);
            });
        }

        if (payload.getSymptoms() != null) {
            payload.getSymptoms().forEach(dto -> {
                if (dto.getClientRecordId() == null || dto.getClientRecordId().isBlank()
                        || symptomRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).isPresent()) return;
                Symptom symptom = Symptom.builder()
                        .user(user)
                        .clientRecordId(dto.getClientRecordId())
                        .symptomName(dto.getSymptomName())
                        .severity(dto.getSeverity() != null ? dto.getSeverity() : "MODERATE")
                        .loggedDate(dto.getLoggedDate())
                        .build();
                symptomRepository.save(symptom);
            });
        }

        if (payload.getContacts() != null) {
            payload.getContacts().forEach(dto -> {
                if (dto.getClientRecordId() == null || dto.getClientRecordId().isBlank()
                        || contactRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).isPresent()) return;
                Contact contact = Contact.builder()
                        .user(user)
                        .clientRecordId(dto.getClientRecordId())
                        .contactName(dto.getContactName())
                        .phoneNumber(dto.getPhoneNumber())
                        .category(dto.getCategory() != null ? dto.getCategory() : "OTHER")
                        .isFavorite(dto.getIsFavorite() != null ? dto.getIsFavorite() : false)
                        .build();
                contactRepository.save(contact);
            });
        }

        if (payload.getMoods() != null) {
            payload.getMoods().forEach(dto -> {
                if (dto.getClientRecordId() == null || dto.getClientRecordId().isBlank()
                        || moodRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).isPresent()) return;
                Mood mood = Mood.builder()
                        .user(user)
                        .clientRecordId(dto.getClientRecordId())
                        .moodType(dto.getMoodType())
                        .intensity(dto.getIntensity() != null ? dto.getIntensity() : 3)
                        .loggedDate(dto.getLoggedDate())
                        .notes(dto.getNotes())
                        .build();
                moodRepository.save(mood);
            });
        }
    }
}
