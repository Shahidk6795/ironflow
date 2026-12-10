package com.ironflow.api.repository;

import com.ironflow.api.model.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GymRepository extends JpaRepository<Gym, Long> {
    boolean existsByPhone(String phone);

    Optional<Gym> findFirstByNameOrderByIdAsc(String name);
}
