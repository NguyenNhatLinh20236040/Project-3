package com.restaurant.management.repository;

import com.restaurant.management.entity.DiningSession;
import com.restaurant.management.entity.DiningSessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DiningSessionRepository extends JpaRepository<DiningSession, Long> {
    Optional<DiningSession> findBySessionCode(String sessionCode);
    List<DiningSession> findByStatus(DiningSessionStatus status);
    Optional<DiningSession> findFirstByStatusOrderByIdDesc(DiningSessionStatus status);
}

