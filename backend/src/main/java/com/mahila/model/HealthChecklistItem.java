package com.mahila.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name="health_checklist_items", uniqueConstraints=@UniqueConstraint(name="uk_checklist_user_date_item", columnNames={"user_id","checklist_date","item_key"}), indexes=@Index(name="idx_checklist_user_date", columnList="user_id,checklist_date"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HealthChecklistItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id", nullable=false) private User user;
    @Column(name="checklist_date", nullable=false) private LocalDate checklistDate;
    @Column(name="item_key", nullable=false, length=40) private String itemKey;
    @Builder.Default @Column(name="is_completed", nullable=false) private Boolean isCompleted=false;
    @Column(name="updated_at", insertable=false, updatable=false) private LocalDateTime updatedAt;
}
