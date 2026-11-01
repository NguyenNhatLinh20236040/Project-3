package com.restaurant.management.database;

import com.restaurant.management.dto.AddOrderItemRequest;
import com.restaurant.management.dto.CheckoutRequest;
import com.restaurant.management.dto.CreateOrderRequest;
import com.restaurant.management.dto.OrderDto;
import com.restaurant.management.entity.*;
import com.restaurant.management.repository.*;
import com.restaurant.management.service.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class DiningSessionMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private DiningSessionRepository diningSessionRepository;

    @Autowired
    private TableAssignmentRepository tableAssignmentRepository;

    @Test
    @DisplayName("V3 migration creates dining_sessions and table_assignments and preserves legacy table_id")
    void v3TablesAndOrderCompatibilityShouldExist() {
        // 1. Verify Flyway V3 executed
        Integer flywayV3Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '3' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV3Count).as("Flyway migration V3 should be applied").isNotNull().isGreaterThan(0);

        // 2. Verify new tables are queryable
        Integer sessionCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM dining_sessions", Integer.class);
        assertThat(sessionCount).isNotNull();

        Integer assignmentCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM table_assignments", Integer.class);
        assertThat(assignmentCount).isNotNull();

        // 3. Verify orders has both dining_session_id and legacy table_id
        Integer columnCheck = jdbcTemplate.queryForObject(
                "SELECT COUNT(dining_session_id) FROM orders",
                Integer.class
        );
        assertThat(columnCheck).isNotNull();

        Integer legacyTableCheck = jdbcTemplate.queryForObject(
                "SELECT COUNT(table_id) FROM orders",
                Integer.class
        );
        assertThat(legacyTableCheck).isNotNull();
    }

    @Test
    @DisplayName("Dine-in order automatically creates dining session and table assignment, and checkout releases them")
    @Transactional
    void diningSessionLifecycleAndBackwardCompatibility() {
        RestaurantTable table = tableRepository.save(RestaurantTable.builder()
                .tableNumber("TB-SESSION-TEST")
                .capacity(4)
                .zone("VIP Zone")
                .status(RestaurantTable.TableStatus.AVAILABLE)
                .build());

        MenuItem item = menuItemRepository.findAll().stream().findFirst().orElseThrow();

        CreateOrderRequest request = CreateOrderRequest.builder()
                .tableId(table.getId())
                .orderType(Order.OrderType.DINE_IN)
                .serverName("Server A")
                .items(List.of(
                        AddOrderItemRequest.builder()
                                .menuItemId(item.getId())
                                .quantity(1)
                                .build()
                ))
                .build();

        OrderDto orderDto = orderService.createOrder(request);

        assertThat(orderDto.getTableId()).isEqualTo(table.getId());
        assertThat(orderDto.getDiningSessionId()).isNotNull();
        assertThat(orderDto.getSessionCode()).isNotNull().startsWith("SES-");

        // Verify assignment active
        List<TableAssignment> activeAssignments = tableAssignmentRepository.findByTableIdAndReleasedAtIsNull(table.getId());
        assertThat(activeAssignments).hasSize(1);
        TableAssignment assignment = activeAssignments.get(0);
        assertThat(assignment.getDiningSession().getId()).isEqualTo(orderDto.getDiningSessionId());
        assertThat(assignment.isActive()).isTrue();

        // Perform checkout
        CheckoutRequest checkoutRequest = CheckoutRequest.builder()
                .paymentMethod(Order.PaymentMethod.CASH)
                .build();

        OrderDto paidOrder = orderService.checkout(orderDto.getId(), checkoutRequest);
        assertThat(paidOrder.getStatus()).isEqualTo(Order.OrderStatus.PAID);

        // Verify dining session is closed
        DiningSession session = diningSessionRepository.findById(orderDto.getDiningSessionId()).orElseThrow();
        assertThat(session.getStatus()).isEqualTo(DiningSessionStatus.CLOSED);
        assertThat(session.getClosedAt()).isNotNull();

        // Verify assignment is released
        List<TableAssignment> remainingActive = tableAssignmentRepository.findByTableIdAndReleasedAtIsNull(table.getId());
        assertThat(remainingActive).isEmpty();
    }
}
