package com.ironflow.api.dto;

import com.ironflow.api.model.Member;
import java.time.LocalDate;

public record MemberResponse(
        Long id,
        String fullName,
        String phone,
        String email,
        String planName,
        Double amountPaid,
        LocalDate startDate,
        LocalDate expiryDate,
        boolean active,
        String gymName
) {
    public static MemberResponse from(Member member) {
        boolean isActive = member.getExpiryDate() != null
                && !member.getExpiryDate().isBefore(LocalDate.now());
        String gymName = member.getGym() != null ? member.getGym().getName() : null;
        return new MemberResponse(
                member.getId(),
                member.getFullName(),
                member.getPhone(),
                member.getEmail(),
                member.getPlanName(),
                member.getAmountPaid(),
                member.getStartDate(),
                member.getExpiryDate(),
                isActive,
                gymName
        );
    }
}
