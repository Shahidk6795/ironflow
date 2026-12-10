package com.ironflow.api.dto;

import jakarta.validation.constraints.*;

public record RegisterGymRequest(
        @NotBlank(message = "Gym name is required")
        @Size(min = 2, max = 100, message = "Gym name must be between 2 and 100 characters")
        String gymName,

        @NotBlank(message = "Owner name is required")
        @Size(min = 2, max = 100, message = "Owner name must be between 2 and 100 characters")
        String ownerName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be a valid 10-digit number")
        String phone,

        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        String username,

        @NotBlank(message = "Password is required")
        @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
        String password
) {}
