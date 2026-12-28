package com.restaurant.management.dto;

import com.restaurant.management.entity.Order;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutRequest {
    @NotNull(message = "Phương thức thanh toán không được để trống")
    private Order.PaymentMethod paymentMethod;

    @Min(value = 0, message = "Chiết khấu không được âm")
    @Max(value = 100, message = "Chiết khấu tối đa 100%")
    @Builder.Default
    private Integer discountPercent = 0;

    private String note;

    /** Total before discount shown to the cashier; payment is refused if the bill has changed since. */
    private BigDecimal expectedTotal;
}
