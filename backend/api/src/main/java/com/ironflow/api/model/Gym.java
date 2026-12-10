package com.ironflow.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "gyms")
public class Gym {

    /** Name of the platform workspace that owns the seeded super-admin. */
    public static final String HQ_NAME = "IronFlow HQ";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String ownerName;

    // Nullable: gyms auto-provisioned by Google sign-in have no phone until the owner adds one.
    // UNIQUE still applies to real numbers (MySQL/TiDB allow many NULLs in a unique index).
    @Column(unique = true)
    private String phone;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Gym() {}

    public Gym(String name, String ownerName, String phone) {
        this.name = name;
        this.ownerName = ownerName;
        this.phone = phone;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
