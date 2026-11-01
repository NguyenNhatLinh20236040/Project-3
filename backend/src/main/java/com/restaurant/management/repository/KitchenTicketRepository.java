package com.restaurant.management.repository;

import com.restaurant.management.entity.KitchenTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KitchenTicketRepository extends JpaRepository<KitchenTicket, Long> {
    Optional<KitchenTicket> findByTicketNumber(String ticketNumber);
    List<KitchenTicket> findByOrderId(Long orderId);
    List<KitchenTicket> findByStatus(String status);
}

