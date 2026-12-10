package com.ironflow.api.dto;

import java.time.LocalDateTime;

public record GymSummaryResponse(
        Long id,
        String name,
        String ownerName,
        String phone,
        LocalDateTime createdAt,
        long totalMembers,
        long activeMembers,
        double totalRevenue
) {}
