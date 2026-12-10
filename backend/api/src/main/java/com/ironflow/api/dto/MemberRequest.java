package com.ironflow.api.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record MemberRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be a valid 10-digit number")
        String phone,

        @Email(message = "Please provide a valid email address")
        String email,

        @NotBlank(message = "Plan name is required")
        String planName,

        @NotNull(message = "Amount paid is required")
        @Positive(message = "Amount paid must be greater than zero")
        Double amountPaid,

        LocalDate startDate,

        @NotNull(message = "Expiry date is required")
        LocalDate expiryDate,

        // Optional, used only when creating a member (defaults to UPI)
        @Pattern(regexp = "^(?i)(UPI|CASH|CARD)$", message = "Payment mode must be UPI, CASH or CARD")
        String paymentMode
) {}
