package com.mahila.dto;
import lombok.*;
import java.time.LocalDate;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HealthChecklistDTO {
    private String itemKey;
    private String title;
    private String subtitle;
    private LocalDate checklistDate;
    private Boolean completed;
}
