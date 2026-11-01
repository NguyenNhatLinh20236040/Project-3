package com.restaurant.management.repository;

import com.restaurant.management.entity.TableAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TableAssignmentRepository extends JpaRepository<TableAssignment, Long> {
    List<TableAssignment> findByTableIdAndReleasedAtIsNull(Long tableId);
    Optional<TableAssignment> findFirstByTableIdAndReleasedAtIsNull(Long tableId);
    List<TableAssignment> findByDiningSessionId(Long diningSessionId);
}

