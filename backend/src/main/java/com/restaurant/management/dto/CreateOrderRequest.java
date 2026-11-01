package com.restaurant.management.dto;

import com.restaurant.management.entity.Order;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateOrderRequest {
    private Long tableId;
    private Long diningSessionId;
    @Builder.Default
    private Order.OrderType orderType = Order.OrderType.DINE_IN;
    private String note;
    private String serverName;
    @Builder.Default
    private List<AddOrderItemRequest> items = new ArrayList<>();
}
