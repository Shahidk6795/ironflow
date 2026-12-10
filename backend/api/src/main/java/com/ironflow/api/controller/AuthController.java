package com.ironflow.api.controller;

import com.ironflow.api.dto.AuthResponse;
import com.ironflow.api.dto.GoogleLoginRequest;
import com.ironflow.api.dto.LoginRequest;
import com.ironflow.api.dto.RegisterGymRequest;
import com.ironflow.api.exception.DuplicateResourceException;
import com.ironflow.api.model.AdminUser;
import com.ironflow.api.model.Gym;
import com.ironflow.api.repository.AdminUserRepository;
import com.ironflow.api.repository.GymRepository;
import com.ironflow.api.security.JwtUtil;
import com.ironflow.api.service.GoogleAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final AdminUserRepository adminUserRepository;
    private final GymRepository gymRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final GoogleAuthService googleAuthService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        // Google-only accounts have no password: answer 401 like any wrong password, never a 500
        adminUserRepository.findByUsername(request.username())
                .filter(u -> !u.hasPassword())
                .ifPresent(u -> { throw new BadCredentialsException("Invalid username or password"); });

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );

        AdminUser user = adminUserRepository.findByUsername(request.username()).orElseThrow();
        Gym gym = user.getGym();

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole(), gym.getId(), gym.getName());
        return ResponseEntity.ok(new AuthResponse(token, user.getUsername(), user.getRole(), gym.getId(), gym.getName()));
    }

    @PostMapping("/google")
    public ResponseEntity<AuthResponse> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        return ResponseEntity.ok(googleAuthService.signIn(request.idToken()));
    }

    @PostMapping("/register-gym")
    @Transactional
    public ResponseEntity<AuthResponse> registerGym(@Valid @RequestBody RegisterGymRequest request) {
        String cleanUsername = request.username().trim();
        String cleanPhone = request.phone().trim();

        if (adminUserRepository.findByUsername(cleanUsername).isPresent()) {
            throw new DuplicateResourceException("Username '" + cleanUsername + "' is already taken");
        }
        if (gymRepository.existsByPhone(cleanPhone)) {
            throw new DuplicateResourceException("A gym with phone " + cleanPhone + " is already registered");
        }

        Gym gym = gymRepository.save(new Gym(
                request.gymName().trim(),
                request.ownerName().trim(),
                cleanPhone
        ));

        AdminUser user = adminUserRepository.save(AdminUser.builder()
                .username(cleanUsername)
                .password(passwordEncoder.encode(request.password()))
                .role("ADMIN")
                .gym(gym)
                .build());

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole(), gym.getId(), gym.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse(token, user.getUsername(), user.getRole(), gym.getId(), gym.getName()));
    }
}
