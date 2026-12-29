package com.restaurant.management.service;

import com.restaurant.management.dto.AddOrderItemRequest;
import com.restaurant.management.dto.CheckoutRequest;
import com.restaurant.management.dto.CreateOrderRequest;
import com.restaurant.management.dto.OrderDto;
import com.restaurant.management.entity.*;
import com.restaurant.management.exception.BadRequestException;
import com.restaurant.management.repository.CategoryRepository;
import com.restaurant.management.repository.MenuItemRepository;
import com.restaurant.management.repository.OrderRepository;
import com.restaurant.management.repository.RestaurantTableRepository;
import org.junit.jupiter.api.BeforeEach;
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
public class OrderSnapshotTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private RestaurantTableRepository tableRepository;

    private MenuItem testMenuItem;
    private RestaurantTable testTable;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.findAll().stream().findFirst().orElseGet(() ->
                categoryRepository.save(Category.builder().name("Test Category").build())
        );

        testMenuItem = menuItemRepository.save(MenuItem.builder()
                .name("Mon An Ban Dau")
                .price(new BigDecimal("100000.00"))
                .category(category)
                .isAvailable(true)
                .build());

        testTable = tableRepository.findAll().stream().findFirst().orElseGet(() ->
                tableRepository.save(RestaurantTable.builder()
                        .tableNumber("TB-TEST")
                        .capacity(4)
                        .zone("Zone Test")
                        .status(RestaurantTable.TableStatus.AVAILABLE)
                        .build())
        );
    }

    @Test
    @DisplayName("Order item preserves item name snapshot and price when menu item is modified")
    @Transactional
    void orderItemPreservesSnapshotWhenMenuItemChanges() {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .tableId(testTable.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(
                        AddOrderItemRequest.builder()
                                .menuItemId(testMenuItem.getId())
                                .quantity(2)
                                .build()
                ))
                .build();

        OrderDto created = orderService.createOrder(request, "staff");
        assertThat(created.getItems()).hasSize(1);
        assertThat(created.getItems().get(0).getMenuItemName()).isEqualTo("Mon An Ban Dau");
        assertThat(created.getItems().get(0).getPrice()).isEqualByComparingTo(new BigDecimal("100000.00"));

        // Change menu item name and price in catalog
        testMenuItem.setName("Mon An Da Doi Ten");
        testMenuItem.setPrice(new BigDecimal("150000.00"));
        menuItemRepository.save(testMenuItem);

        // Fetch order again; snapshot must not change
        OrderDto reloaded = orderService.getOrderById(created.getId());
        assertThat(reloaded.getItems().get(0).getMenuItemName())
                .as("Snapshot name should remain unchanged even if catalog item name changed")
                .isEqualTo("Mon An Ban Dau");
        assertThat(reloaded.getItems().get(0).getPrice())
                .as("Snapshot price should remain unchanged even if catalog item price changed")
                .isEqualByComparingTo(new BigDecimal("100000.00"));

        // Direct entity verification
        Order orderEntity = orderRepository.findById(created.getId()).orElseThrow();
        OrderItem itemEntity = orderEntity.getItems().get(0);
        assertThat(itemEntity.getItemNameSnapshot()).isEqualTo("Mon An Ban Dau");
        assertThat(itemEntity.getUnitPrice()).isEqualByComparingTo(new BigDecimal("100000.00"));
    }

    @Test
    @DisplayName("Adding item to PAID or CANCELLED order is rejected")
    @Transactional
    void addingItemsToClosedOrderShouldBeRejected() {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .tableId(testTable.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(
                        AddOrderItemRequest.builder()
                                .menuItemId(testMenuItem.getId())
                                .quantity(1)
                                .build()
                ))
                .build();

        OrderDto created = orderService.createOrder(request, "staff");

        // Transition to PAID
        orderService.checkout(created.getId(), CheckoutRequest.builder().paymentMethod(Order.PaymentMethod.CASH).build(), "staff");

        AddOrderItemRequest addItemRequest = AddOrderItemRequest.builder()
                .menuItemId(testMenuItem.getId())
                .quantity(1)
                .build();

        assertThatThrownBy(() -> orderService.addItemsToOrder(created.getId(), List.of(addItemRequest), "staff"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể thêm món vào đơn hàng đã thanh toán hoặc đã hủy");

        // Transition another order to CANCELLED
        OrderDto created2 = orderService.createOrder(request, "staff");
        orderService.updateOrderStatus(created2.getId(), Order.OrderStatus.CANCELLED, "staff");

        assertThatThrownBy(() -> orderService.addItemsToOrder(created2.getId(), List.of(addItemRequest), "staff"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể thêm món vào đơn hàng đã thanh toán hoặc đã hủy");
    }

    @Test
    @DisplayName("Zero or negative item quantity is rejected by service")
    @Transactional
    void zeroOrNegativeQuantityIsRejected() {
        CreateOrderRequest zeroRequest = CreateOrderRequest.builder()
                .tableId(testTable.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(
                        AddOrderItemRequest.builder()
                                .menuItemId(testMenuItem.getId())
                                .quantity(0)
                                .build()
                ))
                .build();

        assertThatThrownBy(() -> orderService.createOrder(zeroRequest, "staff"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Số lượng món phải lớn hơn 0");

        CreateOrderRequest negativeRequest = CreateOrderRequest.builder()
                .tableId(testTable.getId())
                .orderType(Order.OrderType.DINE_IN)
                .items(List.of(
                        AddOrderItemRequest.builder()
                                .menuItemId(testMenuItem.getId())
                                .quantity(-3)
                                .build()
                ))
                .build();

        assertThatThrownBy(() -> orderService.createOrder(negativeRequest, "staff"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Số lượng món phải lớn hơn 0");
    }
}

