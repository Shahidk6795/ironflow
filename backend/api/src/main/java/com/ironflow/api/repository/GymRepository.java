package com.ironflow.api.repository;

import com.ironflow.api.model.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GymRepository extends JpaRepository<Gym, Long> {
    boolean existsByPhone(String phone);
}
