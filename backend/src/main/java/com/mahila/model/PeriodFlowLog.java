package com.mahila.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "period_flow_logs", uniqueConstraints = @UniqueConstraint(
        name = "uq_period_flow_user_client_record", columnNames = {"user_id", "client_record_id"}),
        indexes = @Index(name = "idx_period_flow_user_date", columnList = "user_id, log_date"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PeriodFlowLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "log_date", nullable = false)
    private LocalDate logDate;

    @Column(name = "flow_level", nullable = false, length = 20)
    private String flowLevel;

    @Column(name = "client_record_id", nullable = false, length = 36)
    private String clientRecordId;

    @Builder.Default @Column(name = "is_deleted", nullable = false)
    private Boolean isDeleted = false;
}
