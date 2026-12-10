package com.ironflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

public record RenewRequest(
        @NotBlank(message = "Plan name is required")
        String planName,

        @NotNull(message = "Amount paid is required")
        @Positive(message = "Amount paid must be greater than zero")
        Double amountPaid,

        @NotNull(message = "New expiry date is required")
        LocalDate newExpiryDate,

        @Pattern(regexp = "^(?i)(UPI|CASH|CARD)$", message = "Payment mode must be UPI, CASH or CARD")
        String paymentMode
) {}
