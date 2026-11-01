package com.restaurant.management.database;

import com.restaurant.management.entity.*;
import com.restaurant.management.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
public class KitchenSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private KitchenTicketRepository kitchenTicketRepository;

    @Autowired
    private KitchenTicketItemRepository kitchenTicketItemRepository;

    @Test
    @DisplayName("V5 Flyway migration creates kitchen_tickets and kitchen_ticket_items tables")
    void v5KitchenTablesShouldExist() {
        Integer flywayV5Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '5' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV5Count).as("Flyway migration V5 should be applied").isNotNull().isGreaterThan(0);

        Integer ticketsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM kitchen_tickets", Integer.class);
        assertThat(ticketsCount).isNotNull();

        Integer ticketItemsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM kitchen_ticket_items", Integer.class);
        assertThat(ticketItemsCount).isNotNull();
    }

    @Test
    @DisplayName("Kitchen ticket item links to an order item and supports queue ordering by status and queued_at")
    @Transactional
    void kitchenTicketItemQueueQueryAndIntegrity() {
        MenuItem menuItem = menuItemRepository.findAll().stream().findFirst().orElseThrow();

        Order order = orderRepository.save(Order.builder()
                .orderNumber("ORD-KITCHEN-" + System.currentTimeMillis())
                .orderType(Order.OrderType.DINE_IN)
                .status(Order.OrderStatus.PREPARING)
                .serverName("Server Chef")
                .build());

        OrderItem orderItem = OrderItem.builder()
                .order(order)
                .menuItem(menuItem)
                .itemNameSnapshot(menuItem.getName())
                .quantity(1)
                .price(menuItem.getPrice())
                .unitPrice(menuItem.getPrice())
                .status(OrderItem.ItemStatus.QUEUED)
                .build();
        orderItem = orderItemRepository.save(orderItem);

        // Create KitchenTicket
        KitchenTicket ticket = kitchenTicketRepository.save(KitchenTicket.builder()
                .ticketNumber("KT-" + System.currentTimeMillis())
                .order(order)
                .status("OPEN")
                .createdAt(LocalDateTime.now().minusMinutes(5))
                .build());

        // Create KitchenTicketItem
        KitchenTicketItem ticketItem = kitchenTicketItemRepository.save(KitchenTicketItem.builder()
                .kitchenTicket(ticket)
                .orderItem(orderItem)
                .status("QUEUED")
                .queuedAt(LocalDateTime.now().minusMinutes(5))
                .priorityScore(10)
                .build());

        assertThat(ticketItem.getId()).isNotNull();
        assertThat(ticketItem.getKitchenTicket().getOrder().getId()).isEqualTo(order.getId());
        assertThat(ticketItem.getOrderItem().getId()).isEqualTo(orderItem.getId());

        // Query queue by status ordered by queuedAt
        List<KitchenTicketItem> queue = kitchenTicketItemRepository.findByStatusOrderByQueuedAtAsc("QUEUED");
        assertThat(queue).isNotEmpty();
        assertThat(queue.stream().anyMatch(qi -> qi.getId().equals(ticketItem.getId()))).isTrue();

        // Enforce 1-to-1 relationship per active order item (duplicate ticket item for same order item rejected)
        KitchenTicketItem duplicate = KitchenTicketItem.builder()
                .kitchenTicket(ticket)
                .orderItem(orderItem)
                .status("QUEUED")
                .queuedAt(LocalDateTime.now())
                .build();

        assertThatThrownBy(() -> {
            kitchenTicketItemRepository.saveAndFlush(duplicate);
        }).isNotNull();
    }
}

