package com.ironflow.api;

import com.ironflow.api.config.DataSeeder;
import com.ironflow.api.dto.AuthResponse;
import com.ironflow.api.dto.GoogleLoginRequest;
import com.ironflow.api.model.AdminUser;
import com.ironflow.api.model.Gym;
import com.ironflow.api.repository.AdminUserRepository;
import com.ironflow.api.repository.GymRepository;
import com.ironflow.api.security.google.GoogleIdentity;
import com.ironflow.api.security.google.GoogleTokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * A user who signed in with Google as a normal ADMIN before their e-mail became the configured
 * super-admin e-mail must be upgraded in place, and the seeder must not steal an e-mail another user owns.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "super-admin.email=Upgrade-Boss@Example.com")
@ActiveProfiles("test")
class SuperAdminUpgradeTest {

    private static final String EMAIL = "upgrade-boss@example.com";

    @LocalServerPort
    private int port;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private GymRepository gymRepository;

    @Autowired
    private DataSeeder dataSeeder;

    @Test
    void existingAdminIsUpgradedInPlaceAndSeederDoesNotStealTheEmail() {
        // Startup already linked the e-mail to the seeded admin; undo that to model "signed in earlier as ADMIN"
        AdminUser seeded = adminUserRepository.findByUsername("testadmin").orElseThrow();
        assertThat(seeded.getEmail()).isEqualTo(EMAIL);
        seeded.setEmail(null);
        adminUserRepository.save(seeded);

        Gym ownGym = gymRepository.save(new Gym("Boss Own Gym", "Boss", null));
        AdminUser earlier = adminUserRepository.save(AdminUser.builder()
                .username(EMAIL)
                .email(EMAIL)
                .authProvider("GOOGLE")
                .role("ADMIN")
                .gym(ownGym)
                .build());

        // Seeder re-run: the e-mail is owned by someone else, so it must be left alone
        dataSeeder.run();
        assertThat(adminUserRepository.findByEmail(EMAIL).orElseThrow().getId()).isEqualTo(earlier.getId());
        assertThat(adminUserRepository.findByUsername("testadmin").orElseThrow().getEmail()).isNull();

        when(googleTokenVerifier.verify("upgrade-token"))
                .thenReturn(new GoogleIdentity("sub-up", EMAIL, true, "Upgrade Boss"));

        AuthResponse auth = RestClient.builder().baseUrl("http://localhost:" + port).build()
                .post()
                .uri("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new GoogleLoginRequest("upgrade-token"))
                .retrieve()
                .body(AuthResponse.class);

        assertThat(auth).isNotNull();
        assertThat(auth.role()).isEqualTo("SUPER_ADMIN");
        assertThat(auth.gymId()).isEqualTo(ownGym.getId()); // keeps their own workspace
        assertThat(adminUserRepository.findById(earlier.getId()).orElseThrow().getRole()).isEqualTo("SUPER_ADMIN");
    }
}
