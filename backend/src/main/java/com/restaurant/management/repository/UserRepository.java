package com.restaurant.management.repository;

import com.restaurant.management.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findFirstByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
}
