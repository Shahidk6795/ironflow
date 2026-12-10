package com.ironflow.api;

import com.ironflow.api.dto.AuthResponse;
import com.ironflow.api.dto.GoogleLoginRequest;
import com.ironflow.api.dto.LoginRequest;
import com.ironflow.api.exception.InvalidGoogleTokenException;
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
 * Google sign-in end to end (HTTP -> controller -> service -> H2) with the token verifier mocked,
 * so no test ever contacts Google. Kept under the 15 requests/minute /api/auth rate limit per context.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GoogleAuthTest {

    private record Result(int status, AuthResponse body) {}

    @LocalServerPort
    private int port;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private GymRepository gymRepository;

    private RestClient client() {
        return RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    private Result post(String path, Object body) {
        return client().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange((req, res) -> {
                    int status = res.getStatusCode().value();
                    AuthResponse parsed = status == 200 ? res.bodyTo(AuthResponse.class) : null;
                    return new Result(status, parsed);
                });
    }

    private String uniqueEmail() {
        return "g" + System.nanoTime() + "@example.com";
    }

    @Test
    void firstGoogleSignInAutoProvisionsGymAndAdminUser() {
        String email = uniqueEmail();
        when(googleTokenVerifier.verify("good-token"))
                .thenReturn(new GoogleIdentity("sub-1", email, true, "Asha Rao"));

        Result result = post("/api/auth/google", new GoogleLoginRequest("good-token"));

        assertThat(result.status()).isEqualTo(200);
        AuthResponse auth = result.body();
        assertThat(auth.token()).isNotBlank();
        assertThat(auth.role()).isEqualTo("ADMIN");
        assertThat(auth.username()).isEqualTo(email);
        assertThat(auth.gymName()).isEqualTo("Asha Rao's Gym");
        assertThat(auth.gymId()).isNotNull();

        AdminUser saved = adminUserRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getAuthProvider()).isEqualTo("GOOGLE");
        assertThat(saved.getPassword()).isNull();
        assertThat(saved.getGym().getId()).isEqualTo(auth.gymId());
        assertThat(saved.getGym().getPhone()).isNull();

        // The issued JWT is a normal tenant token: protected endpoints accept it
        int membersStatus = client().get()
                .uri("/api/members")
                .header("Authorization", "Bearer " + auth.token())
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(membersStatus).isEqualTo(200);
    }

    @Test
    void superAdminEmailSignsInAsSuperAdminCaseInsensitively() {
        // The seeder linked the configured e-mail (stored lower-case) to the seeded SUPER_ADMIN
        AdminUser seeded = adminUserRepository.findByEmail("boss@example.com").orElseThrow();
        assertThat(seeded.getUsername()).isEqualTo("testadmin");
        assertThat(seeded.getRole()).isEqualTo("SUPER_ADMIN");

        when(googleTokenVerifier.verify("boss-token"))
                .thenReturn(new GoogleIdentity("sub-boss", "BOSS@example.COM", true, "The Boss"));

        Result result = post("/api/auth/google", new GoogleLoginRequest("boss-token"));

        assertThat(result.status()).isEqualTo(200);
        AuthResponse auth = result.body();
        assertThat(auth.role()).isEqualTo("SUPER_ADMIN");
        assertThat(auth.gymName()).isEqualTo("IronFlow HQ");
        assertThat(auth.gymId()).isEqualTo(seeded.getGym().getId());

        // The token really carries SUPER_ADMIN: the platform endpoint accepts it
        int platformStatus = client().get()
                .uri("/api/super-admin/gyms")
                .header("Authorization", "Bearer " + auth.token())
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(platformStatus).isEqualTo(200);
    }

    @Test
    void ordinaryGoogleUserIsNotSuperAdmin() {
        String email = uniqueEmail();
        when(googleTokenVerifier.verify("normal-token"))
                .thenReturn(new GoogleIdentity("sub-n", email, true, "Normal User"));

        AuthResponse auth = post("/api/auth/google", new GoogleLoginRequest("normal-token")).body();

        assertThat(auth).isNotNull();
        assertThat(auth.role()).isEqualTo("ADMIN");
    }

    @Test
    void repeatGoogleSignInReturnsSameTenantAndCreatesNoNewGym() {
        String email = uniqueEmail();
        when(googleTokenVerifier.verify("repeat-token"))
                .thenReturn(new GoogleIdentity("sub-2", email.toUpperCase(), true, "Ravi Kumar"));

        AuthResponse first = post("/api/auth/google", new GoogleLoginRequest("repeat-token")).body();
        long gymsAfterFirst = gymRepository.count();
        AuthResponse second = post("/api/auth/google", new GoogleLoginRequest("repeat-token")).body();

        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(second.gymId()).isEqualTo(first.gymId());
        assertThat(second.username()).isEqualTo(first.username());
        assertThat(gymRepository.count()).isEqualTo(gymsAfterFirst);
    }

    @Test
    void invalidGoogleTokenReturns401() {
        when(googleTokenVerifier.verify("bad-token"))
                .thenThrow(new InvalidGoogleTokenException("Invalid Google ID token"));

        assertThat(post("/api/auth/google", new GoogleLoginRequest("bad-token")).status()).isEqualTo(401);
    }

    @Test
    void unverifiedGoogleEmailReturns401AndCreatesNothing() {
        String email = uniqueEmail();
        when(googleTokenVerifier.verify("unverified-token"))
                .thenReturn(new GoogleIdentity("sub-3", email, false, "No Verify"));

        assertThat(post("/api/auth/google", new GoogleLoginRequest("unverified-token")).status()).isEqualTo(401);
        assertThat(adminUserRepository.findByEmail(email)).isEmpty();
    }

    @Test
    void blankIdTokenReturns400() {
        assertThat(post("/api/auth/google", new GoogleLoginRequest("")).status()).isEqualTo(400);
    }

    @Test
    void passwordLoginOnGoogleOnlyAccountReturns401NotServerError() {
        String email = uniqueEmail();
        when(googleTokenVerifier.verify("google-only-token"))
                .thenReturn(new GoogleIdentity("sub-4", email, true, "Google Only"));
        assertThat(post("/api/auth/google", new GoogleLoginRequest("google-only-token")).status()).isEqualTo(200);

        assertThat(post("/api/auth/login", new LoginRequest(email, "any-password")).status()).isEqualTo(401);
        assertThat(post("/api/auth/login", new LoginRequest(email, "")).status()).isIn(400, 401);
    }

    @Test
    void googleSignInNeverTakesOverExistingPasswordAccountWithSameUsername() {
        String email = uniqueEmail();
        Gym gym = gymRepository.save(new Gym("Local Gym", "Local Owner", null));
        adminUserRepository.save(AdminUser.builder()
                .username(email)
                .password("not-a-real-hash")
                .role("ADMIN")
                .gym(gym)
                .build());
        when(googleTokenVerifier.verify("collision-token"))
                .thenReturn(new GoogleIdentity("sub-5", email, true, "Someone Else"));

        assertThat(post("/api/auth/google", new GoogleLoginRequest("collision-token")).status()).isEqualTo(409);
    }
}
