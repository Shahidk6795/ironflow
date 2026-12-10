package com.ironflow.api.repository;

import com.ironflow.api.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {
    List<Member> findByGymIdAndDeletedFalseOrderByIdDesc(Long gymId);
    Optional<Member> findByIdAndGymIdAndDeletedFalse(Long id, Long gymId);
    boolean existsByIdAndGymIdAndDeletedFalse(Long id, Long gymId);
    boolean existsByGymIdAndPhoneAndDeletedFalse(Long gymId, String phone);
    boolean existsByGymIdAndPhoneAndIdNotAndDeletedFalse(Long gymId, String phone, Long id);

    List<Member> findByExpiryDateAndDeletedFalse(LocalDate expiryDate);
    List<Member> findByGymIdAndExpiryDateAndDeletedFalse(Long gymId, LocalDate expiryDate);

    long countByGymIdAndDeletedFalse(Long gymId);
    long countByGymIdAndDeletedFalseAndExpiryDateGreaterThanEqual(Long gymId, LocalDate date);
    long countByGymIdAndDeletedFalseAndExpiryDateBefore(Long gymId, LocalDate date);
    long countByGymIdAndDeletedFalseAndExpiryDateBetween(Long gymId, LocalDate start, LocalDate end);
}
