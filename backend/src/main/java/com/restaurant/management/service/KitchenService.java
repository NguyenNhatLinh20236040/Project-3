package com.restaurant.management.service;

import com.restaurant.management.dto.KitchenItemDto;
import com.restaurant.management.entity.MenuItem;
import com.restaurant.management.entity.Order;
import com.restaurant.management.entity.OrderItem;
import com.restaurant.management.entity.OrderItemStatusHistory;
import com.restaurant.management.repository.OrderItemRepository;
import com.restaurant.management.repository.OrderItemStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class KitchenService {

    /** Normal time in the queue before cooking starts; a dish is late only after this plus its own prep time. */
    private static final Duration QUEUE_ALLOWANCE = Duration.ofMinutes(10);
    private static final Duration CANCELLED_VISIBLE = Duration.ofMinutes(5);
    // shortcut: a paid dish nobody marks as served drops off after 3 hours, use a real close-of-day step if that is too short
    private static final Duration PAID_VISIBLE = Duration.ofHours(3);

    private final OrderItemRepository orderItemRepository;
    private final OrderItemStatusHistoryRepository historyRepository;

    @Transactional(readOnly = true)
    public List<KitchenItemDto> getItems() {
        LocalDateTime now = LocalDateTime.now();
        List<OrderItem> items = new ArrayList<>(orderItemRepository.findForKitchen(now.minus(PAID_VISIBLE)));
        items.addAll(orderItemRepository.findCancelledSince(now.minus(CANCELLED_VISIBLE)));

        Map<Long, List<OrderItemStatusHistory>> history = historyRepository
                .findByOrderItemIdInOrderByOccurredAtAsc(items.stream().map(OrderItem::getId).toList()).stream()
                .collect(Collectors.groupingBy(h -> h.getOrderItem().getId()));

        return items.stream()
                .map(item -> toDto(item, history.getOrDefault(item.getId(), List.of()), now))
                .sorted(Comparator.comparing(KitchenItemDto::getSentAt).thenComparing(KitchenItemDto::getId))
                .toList();
    }

    private KitchenItemDto toDto(OrderItem item, List<OrderItemStatusHistory> history, LocalDateTime now) {
        Order order = item.getOrder();
        MenuItem menuItem = item.getMenuItem();
        LocalDateTime sentAt = history.stream().filter(h -> h.getFromStatus() == null)
                .map(OrderItemStatusHistory::getOccurredAt).findFirst().orElse(order.getCreatedAt());
        OrderItemStatusHistory current = history.stream()
                .filter(h -> h.getToStatus().equals(item.getStatus().name())).reduce((a, b) -> b).orElse(null);

        boolean ready = item.getStatus() == OrderItem.ItemStatus.READY;
        boolean cancelled = item.getStatus() == OrderItem.ItemStatus.CANCELLED;
        Integer prepMinutes = menuItem != null ? menuItem.getPreparationTimeMinutes() : null;
        long waitingMinutes = Duration.between(sentAt, now).toMinutes();

        return KitchenItemDto.builder()
                .id(item.getId())
                .menuItemId(menuItem != null ? menuItem.getId() : null)
                .name(item.getItemNameSnapshot() != null || menuItem == null ? item.getItemNameSnapshot() : menuItem.getName())
                .categoryName(menuItem != null ? menuItem.getCategory().getName() : null)
                .quantity(item.getQuantity())
                .note(item.getNote())
                .status(item.getStatus())
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .tableNumber(order.getTable() != null ? order.getTable().getTableNumber() : null)
                .sentAt(sentAt)
                .waitingMinutes(waitingMinutes)
                .readyMinutes(ready && current != null ? Duration.between(current.getOccurredAt(), now).toMinutes() : null)
                .late(!ready && !cancelled && prepMinutes != null
                        && waitingMinutes > prepMinutes + QUEUE_ALLOWANCE.toMinutes())
                .paid(order.getStatus() == Order.OrderStatus.PAID)
                .available(menuItem != null && Boolean.TRUE.equals(menuItem.getIsAvailable()))
                .cancelledBy(cancelled && current != null ? current.getActor() : null)
                .cancelReason(cancelled && current != null ? current.getReason() : null)
                .build();
    }
}
