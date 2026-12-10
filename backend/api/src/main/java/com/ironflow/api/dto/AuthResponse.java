package com.ironflow.api.dto;

public record AuthResponse(
        String token,
        String username,
        String role,
        Long gymId,
        String gymName
) {}
