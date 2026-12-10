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

    @Override
    public void run(String... args) {
        Gym defaultGym = gymRepository.findAll().stream().findFirst()
                .orElseGet(() -> gymRepository.save(
                        new Gym("IronFlow HQ", "Default Owner", "9999999999")
                ));

        adminUserRepository.findByUsername(adminUsername).ifPresentOrElse(
                existing -> {
                    if (!"SUPER_ADMIN".equals(existing.getRole())) {
                        existing.setRole("SUPER_ADMIN");
                        adminUserRepository.save(existing);
                        log.info("Promoted {} to SUPER_ADMIN", adminUsername);
                    }
                },
                () -> {
                    adminUserRepository.save(AdminUser.builder()
                            .username(adminUsername)
                            .password(passwordEncoder.encode(adminPassword))
                            .role("SUPER_ADMIN")
                            .gym(defaultGym)
                            .build());
                    log.info("Seeded SUPER_ADMIN user: {} for gym: {}", adminUsername, defaultGym.getName());
                }
        );
    }
}
