package com.restaurant.management.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "table_assignments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TableAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dining_session_id", nullable = false)
    @JsonIgnore
    private DiningSession diningSession;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "table_id", nullable = false)
    private RestaurantTable table;

    @Column(name = "assigned_at", nullable = false)
    @Builder.Default
    private LocalDateTime assignedAt = LocalDateTime.now();

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "assigned_by", length = 50)
    private String assignedBy;

    @Column(name = "release_reason", length = 255)
    private String releaseReason;

    public boolean isActive() {
        return releasedAt == null;
    }

    public void release(String reason) {
        this.releasedAt = LocalDateTime.now();
        this.releaseReason = reason;
    }
}

