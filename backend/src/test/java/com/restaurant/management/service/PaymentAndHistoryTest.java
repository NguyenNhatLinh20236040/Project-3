package com.restaurant.management.service;

import com.restaurant.management.dto.AddOrderItemRequest;
import com.restaurant.management.dto.CheckoutRequest;
import com.restaurant.management.dto.CreateOrderRequest;
import com.restaurant.management.dto.OrderDto;
import com.restaurant.management.entity.*;
import com.restaurant.management.exception.BadRequestException;
import com.restaurant.management.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
public class PaymentAndHistoryTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired
    private OrderItemStatusHistoryRepository orderItemStatusHistoryRepository;

    @Test
    @DisplayName("Checkout creates payment record, transaction and status history")
    @Transactional
    void checkoutCreatesPaymentAndTransaction() {
        RestaurantTable table = tableRepository.findAll().stream().findFirst().orElseThrow();
        MenuItem item = menuItemRepository.findAll().stream().findFirst().orElseThrow();

        CreateOrderRequest request = CreateOrderRequest.builder()
                .tableId(table.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(
                        AddOrderItemRequest.builder()
                                .menuItemId(item.getId())
                                .quantity(2)
                                .build()
                ))
                .build();

        OrderDto order = orderService.createOrder(request, "staff");

        // Perform checkout
        CheckoutRequest checkoutRequest = CheckoutRequest.builder()
                .paymentMethod(Order.PaymentMethod.BANK_TRANSFER_QR)
                .discountPercent(10)
                .note("Paid via VietQR")
                .build();

        OrderDto paid = orderService.checkout(order.getId(), checkoutRequest, "staff");
        assertThat(paid.getStatus()).isEqualTo(Order.OrderStatus.PAID);

        // Verify Payment record
        List<Payment> payments = paymentRepository.findByOrderId(order.getId());
        assertThat(payments).hasSize(1);
        Payment payment = payments.get(0);
        assertThat(payment.getStatus()).isEqualTo("SUCCEEDED");
        assertThat(payment.getMethod()).isEqualTo("BANK_TRANSFER_QR");
        assertThat(payment.getAmount()).isEqualByComparingTo(paid.getFinalAmount());
        assertThat(payment.getCompletedAt()).isNotNull();

        // Verify Payment Transaction record
        List<PaymentTransaction> transactions = paymentTransactionRepository.findByPaymentId(payment.getId());
        assertThat(transactions).hasSize(1);
        assertThat(transactions.get(0).getStatus()).isEqualTo("SUCCESS");
        assertThat(transactions.get(0).getAmount()).isEqualByComparingTo(paid.getFinalAmount());

        // Verify Order Status History
        List<OrderStatusHistory> histories = orderStatusHistoryRepository.findByOrderIdOrderByOccurredAtAsc(order.getId());
        assertThat(histories).isNotEmpty();
        OrderStatusHistory lastHistory = histories.get(histories.size() - 1);
        assertThat(lastHistory.getToStatus()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("Repeated checkout throws exception and does not create duplicate payment")
    @Transactional
    void duplicateCheckoutIsRejectedAndDoesNotDuplicatePayment() {
        RestaurantTable table = tableRepository.findAll().stream().findFirst().orElseThrow();
        MenuItem item = menuItemRepository.findAll().stream().findFirst().orElseThrow();

        CreateOrderRequest request = CreateOrderRequest.builder()
                .tableId(table.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(AddOrderItemRequest.builder().menuItemId(item.getId()).quantity(1).build()))
                .build();

        OrderDto order = orderService.createOrder(request, "staff");

        CheckoutRequest checkoutRequest = CheckoutRequest.builder()
                .paymentMethod(Order.PaymentMethod.CASH)
                .build();

        orderService.checkout(order.getId(), checkoutRequest, "staff");

        // Repeated checkout
        assertThatThrownBy(() -> orderService.checkout(order.getId(), checkoutRequest, "staff"))
                .isInstanceOf(BadRequestException.class);

        List<Payment> payments = paymentRepository.findByOrderId(order.getId());
        assertThat(payments).hasSize(1);
    }

    @Test
    @DisplayName("Order and item status changes write append-only status history")
    @Transactional
    void statusChangesWriteHistoryRecords() {
        RestaurantTable table = tableRepository.findAll().stream().findFirst().orElseThrow();
        MenuItem item = menuItemRepository.findAll().stream().findFirst().orElseThrow();

        CreateOrderRequest request = CreateOrderRequest.builder()
                .tableId(table.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(AddOrderItemRequest.builder().menuItemId(item.getId()).quantity(1).build()))
                .build();

        OrderDto order = orderService.createOrder(request, "staff");
        Long orderItemId = order.getItems().get(0).getId();

        // Update order status: PENDING -> PREPARING
        orderService.updateOrderStatus(order.getId(), Order.OrderStatus.PREPARING, "staff");

        List<OrderStatusHistory> histories = orderStatusHistoryRepository.findByOrderIdOrderByOccurredAtAsc(order.getId());
        assertThat(histories).isNotEmpty();
        OrderStatusHistory orderHistory = histories.get(histories.size() - 1);
        assertThat(orderHistory.getFromStatus()).isEqualTo("PENDING");
        assertThat(orderHistory.getToStatus()).isEqualTo("PREPARING");

        // Update item status: QUEUED -> COOKING
        orderService.updateOrderItemStatus(orderItemId, OrderItem.ItemStatus.COOKING, null, "Bếp");

        List<OrderItemStatusHistory> itemHistories = orderItemStatusHistoryRepository.findByOrderItemIdOrderByOccurredAtAsc(orderItemId);
        assertThat(itemHistories).isNotEmpty();
        OrderItemStatusHistory itemHistory = itemHistories.get(itemHistories.size() - 1);
        assertThat(itemHistory.getFromStatus()).isEqualTo("QUEUED");
        assertThat(itemHistory.getToStatus()).isEqualTo("COOKING");
    }
}

