package com.restaurant.management.dto;

import com.restaurant.management.entity.Order;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
    /** The bill the POS is showing for this table. Null skips the check: dishes join whatever bill is open. */
    private Long openOrderId;
    @Builder.Default
    private Order.OrderType orderType = Order.OrderType.DINE_IN;
    @Size(max = 500, message = "Ghi chú đơn tối đa 500 ký tự")
    private String note;
    @Builder.Default
    @Valid
    @NotNull(message = "Danh sách món không được để trống")
    private List<AddOrderItemRequest> items = new ArrayList<>();
}
