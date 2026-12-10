package com.ironflow.api.config;

import com.ironflow.api.model.AdminUser;
import com.ironflow.api.model.Gym;
import com.ironflow.api.repository.AdminUserRepository;
import com.ironflow.api.repository.GymRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final AdminUserRepository adminUserRepository;
    private final GymRepository gymRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${ironflow.admin.username}")
    private String adminUsername;

    @Value("${ironflow.admin.password}")
    private String adminPassword;

    @Value("${super-admin.email:}")
    private String superAdminEmail;

    @Override
    public void run(String... args) {
        Gym defaultGym = gymRepository.findAll().stream().findFirst()
                .orElseGet(() -> gymRepository.save(
                        new Gym(Gym.HQ_NAME, "Default Owner", "9999999999")
                ));

        String emailToAssign = unownedSuperAdminEmail();

        adminUserRepository.findByUsername(adminUsername).ifPresentOrElse(
                existing -> {
                    boolean changed = false;
                    if (!"SUPER_ADMIN".equals(existing.getRole())) {
                        existing.setRole("SUPER_ADMIN");
                        changed = true;
                        log.info("Promoted {} to SUPER_ADMIN", adminUsername);
                    }
                    if (emailToAssign != null && (existing.getEmail() == null || existing.getEmail().isBlank())) {
                        existing.setEmail(emailToAssign);
                        changed = true;
                        log.info("Linked super-admin e-mail to {}", adminUsername);
                    }
                    if (changed) {
                        adminUserRepository.save(existing);
                    }
                },
                () -> {
                    adminUserRepository.save(AdminUser.builder()
                            .username(adminUsername)
                            .password(passwordEncoder.encode(adminPassword))
                            .email(emailToAssign)
                            .role("SUPER_ADMIN")
                            .gym(defaultGym)
                            .build());
                    log.info("Seeded SUPER_ADMIN user: {} for gym: {}", adminUsername, defaultGym.getName());
                }
        );
    }

    /**
     * The configured super-admin e-mail (lower-case), or null when it is unset or already belongs to
     * some user, so the seeder never steals an e-mail (the column is unique).
     */
    private String unownedSuperAdminEmail() {
        if (superAdminEmail == null || superAdminEmail.isBlank()) {
            return null;
        }
        String email = superAdminEmail.trim().toLowerCase(Locale.ROOT);
        return adminUserRepository.findByEmail(email).isPresent() ? null : email;
    }
}
