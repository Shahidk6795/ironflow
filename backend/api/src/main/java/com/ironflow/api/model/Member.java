package com.ironflow.api.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(
        name = "members",
        uniqueConstraints = @UniqueConstraint(columnNames = {"gym_id", "phone"})
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gym_id", nullable = false)
    private Gym gym;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String phone;

    private String email;

    @Column(nullable = false)
    private String planName;

    private Double amountPaid;

    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate expiryDate;

    private Boolean active;

    @Builder.Default
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean deleted = false;
    
    @PrePersist
    @PreUpdate
    public void syncStatus() {
        if (this.startDate == null) {
            this.startDate = LocalDate.now();
        }
        this.active = !this.expiryDate.isBefore(LocalDate.now());
    }
}