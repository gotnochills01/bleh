package com.mahila.service;

import com.mahila.dto.SymptomDTO;
import com.mahila.model.Symptom;
import com.mahila.model.User;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SymptomService {

    @Autowired
    private SymptomRepository symptomRepository;

    @Autowired
    private UserRepository userRepository;

    public List<SymptomDTO> getSymptoms(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return symptomRepository.findByUserIdOrderByLoggedDateDesc(user.getId())
                .stream()
                .filter(s -> !Boolean.TRUE.equals(s.getIsDeleted()))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public SymptomDTO saveSymptom(String email, SymptomDTO dto) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Symptom symptom = dto.getClientRecordId() == null ? null : symptomRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
        if (symptom == null) symptom = Symptom.builder().user(user).clientRecordId(dto.getClientRecordId()).build();
        if (Boolean.TRUE.equals(symptom.getIsDeleted())) return mapToDTO(symptom);
        symptom.setSymptomName(dto.getSymptomName());
        symptom.setSeverity(dto.getSeverity() != null ? dto.getSeverity() : "MODERATE");
        symptom.setLoggedDate(dto.getLoggedDate() != null ? dto.getLoggedDate() : LocalDate.now());

        symptom = symptomRepository.save(symptom);
        return mapToDTO(symptom);
    }

    public void deleteSymptomByClientKey(String email, String key) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        symptomRepository.findByUserIdAndClientRecordId(user.getId(), key).ifPresent(s -> { s.setIsDeleted(true); symptomRepository.save(s); });
    }

    public SymptomDTO updateSymptom(String email, Long id, SymptomDTO dto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "User not found"));
        Symptom s = symptomRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Symptom not found"));
        if (!s.getUser().getId().equals(user.getId()) || Boolean.TRUE.equals(s.getIsDeleted())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Symptom not found");
        if (dto.getSymptomName() != null) s.setSymptomName(dto.getSymptomName());
        if (dto.getSeverity() != null) s.setSeverity(dto.getSeverity());
        if (dto.getLoggedDate() != null) s.setLoggedDate(dto.getLoggedDate());
        return mapToDTO(symptomRepository.save(s));
    }

    public void deleteSymptom(String email, Long id) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "User not found"));
        Symptom s = symptomRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Symptom not found"));
        if (!s.getUser().getId().equals(user.getId())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Symptom not found");
        s.setIsDeleted(true); symptomRepository.save(s);
    }

    private SymptomDTO mapToDTO(Symptom s) {
        return SymptomDTO.builder()
                .id(s.getId())
                .symptomName(s.getSymptomName())
                .severity(s.getSeverity())
                .loggedDate(s.getLoggedDate())
                .clientRecordId(s.getClientRecordId())
                .build();
    }
}
