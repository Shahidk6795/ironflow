package com.ironflow.api.repository;

import com.ironflow.api.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByMemberIdOrderByPaymentDateDescIdDesc(Long memberId);

    void deleteByMemberId(Long memberId);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.member.gym.id = :gymId AND p.paymentDate BETWEEN :start AND :end")
    Double sumRevenueByGymBetween(@Param("gymId") Long gymId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.member.gym.id = :gymId")
    Double sumTotalRevenueByGym(@Param("gymId") Long gymId);
}
