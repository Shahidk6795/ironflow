package com.ironflow.api.dto;

import com.ironflow.api.model.Payment;
import java.time.LocalDate;

public record PaymentResponse(
        Long id,
        Long memberId,
        String memberName,
        String planName,
        Double amount,
        LocalDate paymentDate,
        String paymentMode,
        String type
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getMember().getId(),
                payment.getMember().getFullName(),
                payment.getPlanName(),
                payment.getAmount(),
                payment.getPaymentDate(),
                payment.getPaymentMode(),
                payment.getType()
        );
    }
}
