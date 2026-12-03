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

        return symptomRepository.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(user.getId())
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public SymptomDTO saveSymptom(String email, SymptomDTO dto) {
        validate(dto);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (dto.getClientRecordId() != null && !dto.getClientRecordId().isBlank()) {
            Symptom existing = symptomRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
            if (existing != null) {
                if (Boolean.TRUE.equals(existing.getIsDeleted())) return mapToDTO(existing);
                apply(existing, dto);
                return mapToDTO(symptomRepository.save(existing));
            }
        }

        Symptom symptom = Symptom.builder()
                .user(user)
                .clientRecordId(dto.getClientRecordId())
                .symptomName(dto.getSymptomName())
                .severity(dto.getSeverity() != null ? dto.getSeverity() : "MODERATE")
                .loggedDate(dto.getLoggedDate() != null ? dto.getLoggedDate() : LocalDate.now())
                .notes(dto.getNotes())
                .build();

        symptom = symptomRepository.save(symptom);
        return mapToDTO(symptom);
    }

    public SymptomDTO updateSymptom(String email, Long id, SymptomDTO dto) {
        User user=userRepository.findByEmail(email).orElseThrow(()->new RuntimeException("User not found"));
        Symptom symptom=symptomRepository.findByIdAndUserId(id,user.getId()).orElseThrow(()->new RuntimeException("Symptom not found"));
        if(Boolean.TRUE.equals(symptom.getIsDeleted())) throw new RuntimeException("Symptom not found");
        validate(dto); apply(symptom,dto); return mapToDTO(symptomRepository.save(symptom));
    }

    public void deleteSymptom(String email, Long id) {
        User user=userRepository.findByEmail(email).orElseThrow(()->new RuntimeException("User not found"));
        Symptom symptom=symptomRepository.findByIdAndUserId(id,user.getId()).orElseThrow(()->new RuntimeException("Symptom not found"));
        symptom.setIsDeleted(true); symptomRepository.save(symptom);
    }

    private void apply(Symptom s, SymptomDTO d) {
        if(d.getSymptomName()!=null) s.setSymptomName(d.getSymptomName().trim());
        if(d.getSeverity()!=null) s.setSeverity(d.getSeverity());
        if(d.getLoggedDate()!=null) s.setLoggedDate(d.getLoggedDate());
        if(d.getNotes()!=null) s.setNotes(d.getNotes());
    }

    private void validate(SymptomDTO d) {
        if(d==null || d.getSymptomName()==null || d.getSymptomName().isBlank() || d.getSymptomName().length()>100)
            throw new IllegalArgumentException("Symptom name is required and must be under 100 characters");
        if(d.getSeverity()!=null && !java.util.Set.of("MILD","MODERATE","SEVERE").contains(d.getSeverity().toUpperCase(java.util.Locale.ROOT)))
            throw new IllegalArgumentException("Severity must be MILD, MODERATE, or SEVERE");
    }

    private SymptomDTO mapToDTO(Symptom s) {
        return SymptomDTO.builder()
                .id(s.getId())
                .clientRecordId(s.getClientRecordId())
                .symptomName(s.getSymptomName())
                .severity(s.getSeverity())
                .loggedDate(s.getLoggedDate())
                .notes(s.getNotes())
                .build();
    }
}
