package com.restaurant.management.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelOrderItemRequest {
    @NotNull(message = "Số phần hủy không được để trống")
    @Min(value = 1, message = "Số phần hủy tối thiểu là 1")
    private Integer quantity;

    @NotBlank(message = "Vui lòng ghi lý do hủy món")
    @Size(max = 200, message = "Lý do hủy tối đa 200 ký tự")
    private String reason;
}
