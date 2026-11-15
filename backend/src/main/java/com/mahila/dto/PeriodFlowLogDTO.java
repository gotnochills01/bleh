package com.mahila.dto;

import lombok.*;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PeriodFlowLogDTO {
    private Long id;
    private LocalDate logDate;
    private String flowLevel;
    private String clientRecordId;
}
