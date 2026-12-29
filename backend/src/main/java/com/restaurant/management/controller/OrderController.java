package com.restaurant.management.controller;

import com.restaurant.management.dto.*;
import com.restaurant.management.entity.Order;
import com.restaurant.management.entity.OrderItem;
import com.restaurant.management.entity.Role;
import com.restaurant.management.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Order Management", description = "Quản lý gọi món, phục vụ tại bàn và thanh toán")
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    @Operation(summary = "Lấy danh sách đơn hàng (lọc theo trạng thái)")
    public ResponseEntity<List<OrderDto>> getAllOrders(@RequestParam(required = false) Order.OrderStatus status) {
        return ResponseEntity.ok(orderService.getAllOrders(status));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Xem chi tiết đơn hàng theo ID")
    public ResponseEntity<OrderDto> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @GetMapping("/table/{tableId}/active")
    @Operation(summary = "Lấy đơn hàng đang hoạt động của bàn")
    public ResponseEntity<OrderDto> getActiveOrderByTable(@PathVariable Long tableId) {
        return ResponseEntity.ok(orderService.getActiveOrderByTableId(tableId));
    }

    @PostMapping
    @Operation(summary = "Tạo đơn gọi món mới tại bàn")
    public ResponseEntity<OrderDto> createOrder(@Valid @RequestBody CreateOrderRequest request, Authentication authentication) {
        return new ResponseEntity<>(orderService.createOrder(request, authentication.getName()), HttpStatus.CREATED);
    }

    @PostMapping("/customer")
    @Operation(summary = "Khách hàng tự đặt món trực tuyến")
    public ResponseEntity<OrderDto> createCustomerOrder(@Valid @RequestBody CreateOrderRequest request) {
        return new ResponseEntity<>(orderService.createCustomerOrder(request), HttpStatus.CREATED);
    }

    @PostMapping("/{orderId}/items")
    @Operation(summary = "Gọi thêm món vào đơn hàng hiện tại của bàn")
    public ResponseEntity<OrderDto> addItemsToOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody List<AddOrderItemRequest> items,
            Authentication authentication) {
        return ResponseEntity.ok(orderService.addItemsToOrder(orderId, items, authentication.getName()));
    }

    @PatchMapping("/{orderId}/status")
    @Operation(summary = "Cập nhật trạng thái đơn hàng")
    public ResponseEntity<OrderDto> updateOrderStatus(
            @PathVariable Long orderId,
            @RequestParam Order.OrderStatus status,
            Authentication authentication) {
        return ResponseEntity.ok(orderService.updateOrderStatus(orderId, status, authentication.getName()));
    }

    @PatchMapping("/items/{itemId}/status")
    @Operation(summary = "Cập nhật trạng thái chế biến món ăn (Nhà bếp / Bồi bàn)")
    public ResponseEntity<OrderItemDto> updateOrderItemStatus(
            @PathVariable Long itemId,
            @RequestParam OrderItem.ItemStatus status,
            @RequestParam(required = false) OrderItem.ItemStatus from,
            Authentication authentication) {
        // A waiting dish can be cancelled off the bill, so waiters must not send a cooked dish back to the queue.
        if (status == OrderItem.ItemStatus.QUEUED && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(Role.ROLE_STAFF.name()))) {
            throw new AccessDeniedException("Chỉ bếp hoặc quản lý đưa món về Chờ nấu");
        }
        return ResponseEntity.ok(orderService.updateOrderItemStatus(itemId, status, from, authentication.getName()));
    }

    @PostMapping("/items/{itemId}/cancel")
    @Operation(summary = "Hủy hoặc giảm số phần của món đang chờ nấu")
    public ResponseEntity<OrderDto> cancelOrderItem(
            @PathVariable Long itemId,
            @Valid @RequestBody CancelOrderItemRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(orderService.cancelOrderItem(itemId, request, authentication.getName()));
    }

    @PostMapping("/{orderId}/move")
    @Operation(summary = "Đổi bàn: chuyển cả hóa đơn đang mở sang bàn trống")
    public ResponseEntity<OrderDto> moveToTable(
            @PathVariable Long orderId,
            @RequestParam Long fromTableId,
            @RequestParam Long tableId,
            Authentication authentication) {
        return ResponseEntity.ok(orderService.moveToTable(orderId, fromTableId, tableId, authentication.getName()));
    }

    @PostMapping("/{orderId}/checkout")
    @Operation(summary = "Thanh toán đơn hàng và giải phóng bàn")
    public ResponseEntity<OrderDto> checkout(
            @PathVariable Long orderId,
            @Valid @RequestBody CheckoutRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(orderService.checkout(orderId, request, authentication.getName()));
    }
}
