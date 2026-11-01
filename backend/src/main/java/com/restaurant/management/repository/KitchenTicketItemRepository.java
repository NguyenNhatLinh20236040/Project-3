package com.restaurant.management.repository;

import com.restaurant.management.entity.KitchenTicketItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KitchenTicketItemRepository extends JpaRepository<KitchenTicketItem, Long> {
    Optional<KitchenTicketItem> findByOrderItemId(Long orderItemId);
    List<KitchenTicketItem> findByKitchenTicketId(Long kitchenTicketId);
    List<KitchenTicketItem> findByStatusOrderByQueuedAtAsc(String status);
}

