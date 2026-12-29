package com.restaurant.management.repository;

import com.restaurant.management.entity.OrderItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrderId(Long orderId);
    boolean existsByMenuItemId(Long menuItemId);
    List<OrderItem> findByStatus(OrderItem.ItemStatus status);

    /** Dishes still to cook or carry; dishes of a paid bill stay while the payment is recent. */
    @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.order o LEFT JOIN FETCH o.table " +
           "WHERE oi.status IN ('QUEUED', 'COOKING', 'READY') AND o.status <> 'CANCELLED' " +
           "AND (o.status <> 'PAID' OR o.paymentTime >= :paidAfter)")
    List<OrderItem> findForKitchen(@Param("paidAfter") LocalDateTime paidAfter);

    @Query("SELECT COUNT(oi) > 0 FROM OrderItem oi WHERE oi.order.table.id = :tableId AND oi.order.status = 'PAID' " +
           "AND oi.order.paymentTime >= :paidAfter AND oi.status IN ('QUEUED', 'COOKING', 'READY')")
    boolean existsPaidDishStillToServe(@Param("tableId") Long tableId, @Param("paidAfter") LocalDateTime paidAfter);

    @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.order o LEFT JOIN FETCH o.table " +
           "WHERE oi.status = 'CANCELLED' AND EXISTS (SELECT h.id FROM OrderItemStatusHistory h " +
           "WHERE h.orderItem = oi AND h.toStatus = 'CANCELLED' AND h.occurredAt >= :since)")
    List<OrderItem> findCancelledSince(@Param("since") LocalDateTime since);

    @Query("SELECT oi.order.id FROM OrderItem oi WHERE oi.id = :itemId")
    Optional<Long> findOrderIdByItemId(@Param("itemId") Long itemId);

    @Query("SELECT oi.menuItem.id, oi.menuItem.name, SUM(oi.quantity), SUM(oi.price * oi.quantity) " +
           "FROM OrderItem oi WHERE oi.order.status = 'PAID' AND oi.status <> 'CANCELLED' " +
           "GROUP BY oi.menuItem.id, oi.menuItem.name " +
           "ORDER BY SUM(oi.quantity) DESC")
    List<Object[]> findTopSellingMenuItems(Pageable pageable);
}
