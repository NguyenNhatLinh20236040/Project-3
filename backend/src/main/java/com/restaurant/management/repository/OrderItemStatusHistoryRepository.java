package com.restaurant.management.repository;

import com.restaurant.management.entity.OrderItemStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderItemStatusHistoryRepository extends JpaRepository<OrderItemStatusHistory, Long> {
    List<OrderItemStatusHistory> findByOrderItemIdOrderByOccurredAtAsc(Long orderItemId);
    List<OrderItemStatusHistory> findByOrderItemIdInOrderByOccurredAtAsc(List<Long> orderItemIds);
}

