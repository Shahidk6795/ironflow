package com.ironflow.api.controller;

import com.ironflow.api.dto.GymSummaryResponse;
import com.ironflow.api.repository.GymRepository;
import com.ironflow.api.repository.MemberRepository;
import com.ironflow.api.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/super-admin")
@RequiredArgsConstructor
public class SuperAdminController {

    private final GymRepository gymRepository;
    private final MemberRepository memberRepository;
    private final PaymentRepository paymentRepository;

    @GetMapping("/gyms")
    public ResponseEntity<List<GymSummaryResponse>> getAllGyms() {
        LocalDate today = LocalDate.now();
        List<GymSummaryResponse> gyms = gymRepository.findAll().stream()
                .map(gym -> new GymSummaryResponse(
                        gym.getId(),
                        gym.getName(),
                        gym.getOwnerName(),
                        gym.getPhone(),
                        gym.getCreatedAt(),
                        memberRepository.countByGymIdAndDeletedFalse(gym.getId()),
                        memberRepository.countByGymIdAndDeletedFalseAndExpiryDateGreaterThanEqual(gym.getId(), today),
                        paymentRepository.sumTotalRevenueByGym(gym.getId())
                ))
                .toList();
        return ResponseEntity.ok(gyms);
    }
}
