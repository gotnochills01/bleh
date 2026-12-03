package com.mahila.dto;
import lombok.*;
import java.time.LocalDate;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MedicationDTO {
    private Long id; private String medicationName; private String dosage; private String frequency;
    private LocalDate startDate; private LocalDate endDate; private String notes;
}
