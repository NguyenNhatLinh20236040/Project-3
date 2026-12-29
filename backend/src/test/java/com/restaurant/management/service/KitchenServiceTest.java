package com.restaurant.management.service;

import com.restaurant.management.dto.*;
import com.restaurant.management.entity.*;
import com.restaurant.management.exception.BadRequestException;
import com.restaurant.management.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class KitchenServiceTest {

    @Autowired private KitchenService kitchenService;
    @Autowired private MenuItemService menuItemService;
    @Autowired private OrderService orderService;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemStatusHistoryRepository historyRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private MenuItemRepository menuItemRepository;
    @Autowired private RestaurantTableRepository tableRepository;

    private MenuItem dish;

    @BeforeEach
    void setUp() {
        dish = newDish(20);
    }

    @Test
    @DisplayName("Món chờ lâu nhất đứng trước, dù ở bàn khác")
    void oldestDishComesFirst() {
        Long newer = send(newTable(), dish);
        Long older = send(newTable(), dish);
        sentMinutesAgo(newer, 3);
        sentMinutesAgo(older, 9);

        assertThat(kitchenService.getItems()).extracting(KitchenItemDto::getId).containsSubsequence(older, newer);
    }

    @Test
    @DisplayName("Thẻ có đủ bàn, món, danh mục, số phần, ghi chú")
    void cardTellsTheCookWhatAndForWhom() {
        RestaurantTable table = newTable();
        Long id = orderService.createOrder(CreateOrderRequest.builder().tableId(table.getId())
                .items(List.of(AddOrderItemRequest.builder().menuItemId(dish.getId()).quantity(2).note("Không hành").build()))
                .build(), "staff").getItems().get(0).getId();

        KitchenItemDto card = card(id);
        assertThat(card.getTableNumber()).isEqualTo(table.getTableNumber());
        assertThat(card.getName()).isEqualTo(dish.getName());
        assertThat(card.getCategoryName()).isEqualTo(dish.getCategory().getName());
        assertThat(card.getQuantity()).isEqualTo(2);
        assertThat(card.getNote()).isEqualTo("Không hành");
        assertThat(card.isAvailable()).isTrue();
        assertThat(card.isPaid()).isFalse();
    }

    @Test
    @DisplayName("Món đã ra thì rời màn hình")
    void servedDishLeavesTheScreen() {
        Long id = send(newTable(), dish);
        move(id, OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY);
        assertThat(ids()).contains(id);
        move(id, OrderItem.ItemStatus.SERVED);
        assertThat(ids()).doesNotContain(id);
    }

    @Test
    @DisplayName("Trễ khi quá thời gian chế biến cộng 10 phút xếp hàng")
    void dishIsLateAfterPrepTimePlusQueueTime() {
        Long id = send(newTable(), dish);
        sentMinutesAgo(id, 29);
        assertThat(card(id).isLate()).isFalse();
        sentMinutesAgo(id, 31);
        assertThat(card(id).isLate()).isTrue();
        assertThat(card(id).getWaitingMinutes()).isEqualTo(31);
    }

    @Test
    @DisplayName("Món không khai thời gian chế biến thì không báo trễ")
    void dishWithoutPrepTimeIsNeverLate() {
        Long id = send(newTable(), newDish(null));
        sentMinutesAgo(id, 90);
        assertThat(card(id).isLate()).isFalse();
        assertThat(card(id).getWaitingMinutes()).isEqualTo(90);
    }

    @Test
    @DisplayName("Món chờ bưng hiện đã xong bao lâu, tính từ lần nấu xong gần nhất")
    void readyDishShowsHowLongItHasWaited() {
        Long id = send(newTable(), dish);
        sentMinutesAgo(id, 60);
        move(id, OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY, OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY);
        List<OrderItemStatusHistory> steps = historyRepository.findByOrderItemIdOrderByOccurredAtAsc(id);
        for (int i = 1; i < steps.size(); i++) {
            steps.get(i).setOccurredAt(LocalDateTime.now().minusMinutes(i == steps.size() - 1 ? 7 : 40 - i));
        }
        historyRepository.saveAllAndFlush(steps);

        assertThat(card(id).getReadyMinutes()).isEqualTo(7);
        assertThat(card(id).isLate()).isFalse();
    }

    @Test
    @DisplayName("Khách trả tiền sớm thì món vẫn ở lại bếp, tối đa 3 giờ")
    void paidDishStaysUntilServedButNotForever() {
        Long id = send(newTable(), dish);
        Order order = orderRepository.findById(card(id).getOrderId()).orElseThrow();
        orderService.checkout(order.getId(), CheckoutRequest.builder().paymentMethod(Order.PaymentMethod.CASH).build(), "staff");
        assertThat(card(id).isPaid()).isTrue();

        order.setPaymentTime(LocalDateTime.now().minusHours(4));
        orderRepository.saveAndFlush(order);
        assertThat(ids()).doesNotContain(id);
    }

    @Test
    @DisplayName("Món vừa hủy còn hiện 5 phút kèm người và lý do")
    void cancelledDishShowsForFiveMinutes() {
        Long id = send(newTable(), dish);
        orderService.cancelOrderItem(id, CancelOrderItemRequest.builder().quantity(1).reason("Khách đổi ý").build(), "lan");

        assertThat(card(id).getStatus()).isEqualTo(OrderItem.ItemStatus.CANCELLED);
        assertThat(card(id).getCancelledBy()).isEqualTo("lan");
        assertThat(card(id).getCancelReason()).isEqualTo("Khách đổi ý");

        List<OrderItemStatusHistory> steps = historyRepository.findByOrderItemIdOrderByOccurredAtAsc(id);
        steps.get(steps.size() - 1).setOccurredAt(LocalDateTime.now().minusMinutes(6));
        historyRepository.saveAllAndFlush(steps);
        assertThat(ids()).doesNotContain(id);
    }

    @Test
    @DisplayName("Món cũ không có lịch sử lấy giờ của đơn; đơn không bàn không gây lỗi")
    void dishWithoutHistoryOrTableStillShows() {
        LocalDateTime openedAt = LocalDateTime.now().minusMinutes(12);
        Order order = Order.builder().orderNumber("ORD-" + UUID.randomUUID()).createdAt(openedAt).build();
        order.addItem(OrderItem.builder().menuItem(dish).price(dish.getPrice()).build());
        order.addItem(OrderItem.builder().menuItem(dish).price(dish.getPrice()).status(OrderItem.ItemStatus.READY).build());
        List<OrderItem> saved = orderRepository.saveAndFlush(order).getItems();

        KitchenItemDto waiting = card(saved.get(0).getId());
        assertThat(waiting.getSentAt()).isEqualTo(openedAt);
        assertThat(waiting.getWaitingMinutes()).isEqualTo(12);
        assertThat(waiting.getTableNumber()).isNull();
        assertThat(card(saved.get(1).getId()).getReadyMinutes()).isNull();
    }

    @Test
    @DisplayName("Hai người cùng báo hết thì món vẫn hết")
    void reportingSoldOutTwiceKeepsItSoldOut() {
        menuItemService.setAvailability(dish.getId(), false);
        assertThat(menuItemService.setAvailability(dish.getId(), false).getIsAvailable()).isFalse();
        assertThat(menuItemService.setAvailability(dish.getId(), true).getIsAvailable()).isTrue();
    }

    @Test
    @DisplayName("Sửa món mà không đổi tình trạng thì giữ nguyên báo hết của bếp")
    void editingADishKeepsItSoldOut() {
        menuItemService.setAvailability(dish.getId(), false);
        MenuItemDto edit = menuItemService.getMenuItemById(dish.getId());
        edit.setIsAvailable(null);
        edit.setCategoryId(categoryRepository.findAll().get(1).getId());

        assertThat(menuItemService.updateMenuItem(dish.getId(), edit).getIsAvailable()).isFalse();
    }

    @Test
    @DisplayName("Món đã có trong hóa đơn thì không xóa được, món chưa bán thì xóa được")
    void soldDishCannotBeDeleted() {
        send(newTable(), dish);
        assertThatThrownBy(() -> menuItemService.deleteMenuItem(dish.getId()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã có trong hóa đơn");

        Long unsold = newDish(5).getId();
        menuItemService.deleteMenuItem(unsold);
        assertThat(menuItemRepository.existsById(unsold)).isFalse();
    }

    private Long send(RestaurantTable table, MenuItem item) {
        return orderService.createOrder(CreateOrderRequest.builder().tableId(table.getId())
                .items(List.of(AddOrderItemRequest.builder().menuItemId(item.getId()).quantity(1).build())).build(), "staff")
                .getItems().get(0).getId();
    }

    private void sentMinutesAgo(Long id, int minutes) {
        OrderItemStatusHistory sent = historyRepository.findByOrderItemIdOrderByOccurredAtAsc(id).get(0);
        sent.setOccurredAt(LocalDateTime.now().minusMinutes(minutes));
        historyRepository.saveAndFlush(sent);
    }

    private void move(Long id, OrderItem.ItemStatus... steps) {
        for (OrderItem.ItemStatus step : steps) {
            orderService.updateOrderItemStatus(id, step, null, "bep");
        }
    }

    private List<Long> ids() {
        return kitchenService.getItems().stream().map(KitchenItemDto::getId).toList();
    }

    private KitchenItemDto card(Long id) {
        return kitchenService.getItems().stream().filter(i -> i.getId().equals(id)).findFirst().orElseThrow();
    }

    private RestaurantTable newTable() {
        return tableRepository.save(RestaurantTable.builder().tableNumber("K-" + UUID.randomUUID().toString().substring(0, 12))
                .capacity(4).zone("Test").status(RestaurantTable.TableStatus.AVAILABLE).build());
    }

    private MenuItem newDish(Integer prepMinutes) {
        return menuItemRepository.save(MenuItem.builder().name("Món bếp").price(new BigDecimal("100000"))
                .category(categoryRepository.findAll().get(0)).isAvailable(true).preparationTimeMinutes(prepMinutes).build());
    }
}
