package com.ironflow.api.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "admin_users")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    /** Null for accounts that sign in only through Google (authProvider = GOOGLE). */
    private String password;

    /** Verified Google e-mail (lower-case). Null for legacy local accounts. */
    @Column(unique = true)
    private String email;

    /** "LOCAL" (username + password) or "GOOGLE". Null on rows created before this column existed = LOCAL. */
    @Column(length = 20)
    @Builder.Default
    private String authProvider = "LOCAL";

    @Column(nullable = false)
    private String role; // ADMIN

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "gym_id", nullable = false)
    private Gym gym;

    public boolean hasPassword() {
        return password != null && !password.isBlank();
    }
}
