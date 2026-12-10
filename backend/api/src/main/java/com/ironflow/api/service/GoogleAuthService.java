package com.ironflow.api.service;

import com.ironflow.api.dto.AuthResponse;
import com.ironflow.api.exception.DuplicateResourceException;
import com.ironflow.api.exception.InvalidGoogleTokenException;
import com.ironflow.api.model.AdminUser;
import com.ironflow.api.model.Gym;
import com.ironflow.api.repository.AdminUserRepository;
import com.ironflow.api.repository.GymRepository;
import com.ironflow.api.security.JwtUtil;
import com.ironflow.api.security.google.GoogleIdentity;
import com.ironflow.api.security.google.GoogleTokenVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Google ID token -> IronFlow JWT. The JWT is the same one password login issues
 * (role + gymId claims), so JwtAuthFilter and TenantContext work unchanged.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleAuthService {

    static final String PROVIDER_GOOGLE = "GOOGLE";
    static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    private final GoogleTokenVerifier googleTokenVerifier;
    private final AdminUserRepository adminUserRepository;
    private final GymRepository gymRepository;
    private final JwtUtil jwtUtil;

    /** Verified Google e-mail that is always a platform SUPER_ADMIN. Blank = feature off. */
    @Value("${super-admin.email:}")
    private String superAdminEmail;

    @Transactional
    public AuthResponse signIn(String idToken) {
        GoogleIdentity identity = googleTokenVerifier.verify(idToken);

        if (!identity.emailVerified() || identity.email() == null || identity.email().isBlank()) {
            throw new InvalidGoogleTokenException("Your Google account's e-mail is not verified");
        }
        String email = identity.email().trim().toLowerCase(Locale.ROOT);

        boolean superAdmin = isSuperAdminEmail(email);

        AdminUser user = adminUserRepository.findByEmail(email).orElse(null);
        if (user == null) {
            user = adminUserRepository.findByUsername(email).orElse(null);
            if (user != null && !PROVIDER_GOOGLE.equals(user.getAuthProvider())) {
                // Matched only by username, and a password account owns it. Never auto-link: anyone can
                // register a username that looks like someone else's e-mail address. (An account that
                // owns the e-mail column was linked by the operator or by Google, so it is trusted.)
                throw new DuplicateResourceException(
                        "An account named '" + email + "' already exists. Sign in with its username and password.");
            }
        }

        if (user == null) {
            user = provisionTenant(email, identity.name(), superAdmin);
        } else if (superAdmin && !ROLE_SUPER_ADMIN.equals(user.getRole())) {
            user.setRole(ROLE_SUPER_ADMIN);
            user = adminUserRepository.save(user);
            log.info("Upgraded user {} to SUPER_ADMIN", user.getId());
        }

        Gym gym = user.getGym();
        String token = jwtUtil.generateToken(user.getUsername(), user.getRole(), gym.getId(), gym.getName());
        return new AuthResponse(token, user.getUsername(), user.getRole(), gym.getId(), gym.getName());
    }

    private boolean isSuperAdminEmail(String normalizedEmail) {
        return superAdminEmail != null
                && !superAdminEmail.isBlank()
                && superAdminEmail.trim().equalsIgnoreCase(normalizedEmail);
    }

    private AdminUser provisionTenant(String email, String displayName, boolean superAdmin) {
        String owner = (displayName != null && !displayName.isBlank())
                ? displayName.trim()
                : email.substring(0, email.indexOf('@') > 0 ? email.indexOf('@') : email.length());

        Gym gym = superAdmin
                ? gymRepository.findFirstByNameOrderByIdAsc(Gym.HQ_NAME)
                        .orElseGet(() -> gymRepository.save(new Gym(Gym.HQ_NAME, "Default Owner", null)))
                : gymRepository.save(new Gym(truncate(owner + "'s Gym", 100), truncate(owner, 100), null));

        log.info("Provisioned {} {} for Google user", superAdmin ? "SUPER_ADMIN in gym" : "gym", gym.getId());
        return adminUserRepository.save(AdminUser.builder()
                .username(email)
                .email(email)
                .password(null)
                .authProvider(PROVIDER_GOOGLE)
                .role(superAdmin ? ROLE_SUPER_ADMIN : "ADMIN")
                .gym(gym)
                .build());
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
