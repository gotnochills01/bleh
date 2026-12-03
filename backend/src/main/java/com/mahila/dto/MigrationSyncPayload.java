package com.mahila.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MigrationSyncPayload {
    private String email;
    private String name;
    private Integer age;
    private LocalDate dateOfBirth;
    private BigDecimal weightKg;
    private BigDecimal heightCm;
    private String bloodGroup;
    private String city;
    private String emergencyMedicalNotes;
    private String diagnosedConditions;
    private List<PeriodDTO> periods;
    private List<SymptomDTO> symptoms;
    private List<ContactDTO> contacts;
    private List<MoodDTO> moods;
}
