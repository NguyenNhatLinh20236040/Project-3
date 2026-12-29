package com.restaurant.management.dto;

import com.restaurant.management.entity.OrderItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** One dish line on the kitchen screen. Minutes are counted on the server, so a wrong tablet clock does no harm. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KitchenItemDto {
    private Long id;
    private Long menuItemId;
    private String name;
    private String categoryName;
    private Integer quantity;
    private String note;
    private OrderItem.ItemStatus status;
    private Long orderId;
    private String orderNumber;
    private String tableNumber; // null when the order has no table
    private LocalDateTime sentAt;
    private long waitingMinutes;
    private Long readyMinutes; // only for READY dishes
    private boolean late;
    private boolean paid;
    private boolean available;
    private String cancelledBy;
    private String cancelReason;
}
