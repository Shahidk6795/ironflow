package com.ironflow.api.dto;

public record DashboardStatsResponse(
        long totalMembers,
        long activeMembers,
        long expiredMembers,
        long expiringIn7Days,
        double monthlyRevenue,
        double totalRevenue
) {}
