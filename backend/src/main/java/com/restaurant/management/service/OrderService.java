package com.restaurant.management.service;

import com.restaurant.management.dto.*;
import com.restaurant.management.entity.*;
import com.restaurant.management.exception.BadRequestException;
import com.restaurant.management.exception.ResourceNotFoundException;
import com.restaurant.management.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final RestaurantTableRepository tableRepository;
    private final MenuItemRepository menuItemRepository;
    private final DiningSessionRepository diningSessionRepository;
    private final TableAssignmentRepository tableAssignmentRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final OrderItemStatusHistoryRepository orderItemStatusHistoryRepository;

    public List<OrderDto> getAllOrders(Order.OrderStatus status) {
        List<Order> orders = (status != null)
                ? orderRepository.findByStatus(status)
                : orderRepository.findAllByOrderByCreatedAtDesc();

        return orders.stream().map(this::toDto).collect(Collectors.toList());
    }

    public OrderDto getOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với ID: " + id));
        return toDto(order);
    }

    public OrderDto getOrderByOrderNumber(String orderNumber) {
        Order order = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với mã: " + orderNumber));
        return toDto(order);
    }

    public OrderDto getActiveOrderByTableId(Long tableId) {
        Order order = orderRepository.findFirstByTableIdAndStatusNotOrderByCreatedAtDesc(tableId, Order.OrderStatus.PAID)
                .filter(o -> o.getStatus() != Order.OrderStatus.CANCELLED)
                .orElseThrow(() -> new ResourceNotFoundException("Bàn hiện tại chưa có đơn hàng nào"));
        return toDto(order);
    }

    @Transactional
    public OrderDto createOrder(CreateOrderRequest request) {
        DiningSession diningSession = null;
        RestaurantTable table = null;

        if (request.getDiningSessionId() != null) {
            diningSession = diningSessionRepository.findById(request.getDiningSessionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiên ăn với ID: " + request.getDiningSessionId()));
            if (diningSession.getStatus() == DiningSessionStatus.CLOSED || diningSession.getStatus() == DiningSessionStatus.CANCELLED) {
                throw new BadRequestException("Phiên ăn đã đóng hoặc đã hủy");
            }
        }

        if (request.getTableId() != null) {
            table = tableRepository.findById(request.getTableId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bàn với ID: " + request.getTableId()));

            table.setStatus(RestaurantTable.TableStatus.OCCUPIED);
            tableRepository.save(table);

            if (diningSession == null) {
                var activeAssignment = tableAssignmentRepository.findFirstByTableIdAndReleasedAtIsNull(table.getId());
                if (activeAssignment.isPresent() && activeAssignment.get().getDiningSession().getStatus() == DiningSessionStatus.OPEN) {
                    diningSession = activeAssignment.get().getDiningSession();
                } else {
                    String sessionCode = "SES-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" +
                            UUID.randomUUID().toString().substring(0, 4).toUpperCase();

                    diningSession = diningSessionRepository.save(DiningSession.builder()
                            .sessionCode(sessionCode)
                            .guestCount(table.getCapacity())
                            .status(DiningSessionStatus.OPEN)
                            .openedBy(request.getServerName() != null ? request.getServerName() : "Nhân viên")
                            .startedAt(LocalDateTime.now())
                            .build());

                    TableAssignment assignment = TableAssignment.builder()
                            .diningSession(diningSession)
                            .table(table)
                            .assignedAt(LocalDateTime.now())
                            .assignedBy(request.getServerName() != null ? request.getServerName() : "Nhân viên")
                            .build();

                    tableAssignmentRepository.save(assignment);
                }
            }
        }

        String orderNumber = "ORD-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" +
                UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        Order order = Order.builder()
                .orderNumber(orderNumber)
                .table(table)
                .diningSession(diningSession)
                .orderType(request.getOrderType() != null ? request.getOrderType() : Order.OrderType.DINE_IN)
                .status(Order.OrderStatus.PENDING)
                .note(request.getNote())
                .serverName(request.getServerName() != null ? request.getServerName() : "Nhân viên")
                .createdAt(LocalDateTime.now())
                .build();

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (AddOrderItemRequest itemReq : request.getItems()) {
                if (itemReq.getQuantity() == null || itemReq.getQuantity() <= 0) {
                    throw new BadRequestException("Số lượng món phải lớn hơn 0");
                }

                MenuItem menuItem = menuItemRepository.findById(itemReq.getMenuItemId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy món ăn ID: " + itemReq.getMenuItemId()));

                OrderItem item = OrderItem.builder()
                        .menuItem(menuItem)
                        .itemNameSnapshot(menuItem.getName())
                        .quantity(itemReq.getQuantity())
                        .price(menuItem.getPrice())
                        .unitPrice(menuItem.getPrice())
                        .note(itemReq.getNote())
                        .status(OrderItem.ItemStatus.QUEUED)
                        .build();

                order.addItem(item);
            }
        }

        order.recalculateTotals();
        Order saved = orderRepository.save(order);

        // Record initial status history
        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(saved)
                .fromStatus(null)
                .toStatus(saved.getStatus().name())
                .actor(saved.getServerName())
                .occurredAt(LocalDateTime.now())
                .reason("Khởi tạo đơn hàng")
                .build());

        for (OrderItem item : saved.getItems()) {
            orderItemStatusHistoryRepository.save(OrderItemStatusHistory.builder()
                    .orderItem(item)
                    .fromStatus(null)
                    .toStatus(item.getStatus().name())
                    .actor(saved.getServerName())
                    .occurredAt(LocalDateTime.now())
                    .reason("Thêm món vào đơn")
                    .build());
        }

        return toDto(saved);
    }

    @Transactional
    public OrderDto addItemsToOrder(Long orderId, List<AddOrderItemRequest> itemRequests) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với ID: " + orderId));

        if (order.getStatus() == Order.OrderStatus.PAID || order.getStatus() == Order.OrderStatus.CANCELLED) {
            throw new BadRequestException("Không thể thêm món vào đơn hàng đã thanh toán hoặc đã hủy");
        }

        List<OrderItem> newItems = new ArrayList<>();
        for (AddOrderItemRequest itemReq : itemRequests) {
            if (itemReq.getQuantity() == null || itemReq.getQuantity() <= 0) {
                throw new BadRequestException("Số lượng món phải lớn hơn 0");
            }

            MenuItem menuItem = menuItemRepository.findById(itemReq.getMenuItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy món ăn ID: " + itemReq.getMenuItemId()));

            OrderItem item = OrderItem.builder()
                    .menuItem(menuItem)
                    .itemNameSnapshot(menuItem.getName())
                    .quantity(itemReq.getQuantity())
                    .price(menuItem.getPrice())
                    .unitPrice(menuItem.getPrice())
                    .note(itemReq.getNote())
                    .status(OrderItem.ItemStatus.QUEUED)
                    .build();

            order.addItem(item);
            newItems.add(item);
        }

        order.recalculateTotals();
        Order saved = orderRepository.save(order);

        for (OrderItem item : newItems) {
            orderItemStatusHistoryRepository.save(OrderItemStatusHistory.builder()
                    .orderItem(item)
                    .fromStatus(null)
                    .toStatus(item.getStatus().name())
                    .actor(order.getServerName())
                    .occurredAt(LocalDateTime.now())
                    .reason("Thêm món bổ sung")
                    .build());
        }

        return toDto(saved);
    }

    @Transactional
    public OrderDto updateOrderStatus(Long orderId, Order.OrderStatus status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với ID: " + orderId));

        Order.OrderStatus previousStatus = order.getStatus();
        order.setStatus(status);

        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(previousStatus != null ? previousStatus.name() : null)
                .toStatus(status.name())
                .actor(order.getServerName())
                .occurredAt(LocalDateTime.now())
                .reason("Cập nhật trạng thái đơn hàng")
                .build());

        if (status == Order.OrderStatus.CANCELLED) {
            if (order.getDiningSession() != null) {
                DiningSession session = order.getDiningSession();
                session.setStatus(DiningSessionStatus.CANCELLED);
                session.setClosedAt(LocalDateTime.now());
                diningSessionRepository.save(session);

                List<TableAssignment> assignments = tableAssignmentRepository.findByDiningSessionId(session.getId());
                for (TableAssignment assignment : assignments) {
                    if (assignment.isActive()) {
                        assignment.release("Hủy đơn hàng " + order.getOrderNumber());
                        tableAssignmentRepository.save(assignment);
                    }
                }
            }

            if (order.getTable() != null) {
                RestaurantTable table = order.getTable();
                table.setStatus(RestaurantTable.TableStatus.AVAILABLE);
                tableRepository.save(table);
            }
        }

        return toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderItemDto updateOrderItemStatus(Long itemId, OrderItem.ItemStatus status) {
        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy món trong đơn với ID: " + itemId));

        OrderItem.ItemStatus previousStatus = item.getStatus();
        item.setStatus(status);
        orderItemRepository.save(item);

        orderItemStatusHistoryRepository.save(OrderItemStatusHistory.builder()
                .orderItem(item)
                .fromStatus(previousStatus != null ? previousStatus.name() : null)
                .toStatus(status.name())
                .actor("Bếp")
                .occurredAt(LocalDateTime.now())
                .reason("Cập nhật trạng thái chế biến")
                .build());

        return toItemDto(item);
    }

    @Transactional
    public OrderDto checkout(Long orderId, CheckoutRequest request) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với ID: " + orderId));

        if (order.getStatus() == Order.OrderStatus.PAID) {
            throw new BadRequestException("Đơn hàng này đã được thanh toán trước đó");
        }

        if (paymentRepository.findFirstByOrderIdAndStatus(order.getId(), "SUCCEEDED").isPresent()) {
            throw new BadRequestException("Đơn hàng này đã có giao dịch thanh toán thành công");
        }

        Order.OrderStatus previousStatus = order.getStatus();

        order.setPaymentMethod(request.getPaymentMethod());
        order.setDiscountPercent(request.getDiscountPercent() != null ? request.getDiscountPercent() : 0);
        order.recalculateTotals();
        order.setStatus(Order.OrderStatus.PAID);
        order.setPaymentTime(LocalDateTime.now());
        if (request.getNote() != null && !request.getNote().isBlank()) {
            order.setNote(request.getNote());
        }

        // Create independent Payment record
        Payment payment = paymentRepository.save(Payment.builder()
                .order(order)
                .amount(order.getFinalAmount())
                .currency("VND")
                .status("SUCCEEDED")
                .method(request.getPaymentMethod().name())
                .createdAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .createdBy(order.getServerName())
                .note(request.getNote())
                .build());

        // Create Payment Transaction
        paymentTransactionRepository.save(PaymentTransaction.builder()
                .payment(payment)
                .provider("INTERNAL")
                .providerTransactionId("TX-" + UUID.randomUUID().toString())
                .idempotencyKey("IDEMP-" + order.getId() + "-" + System.currentTimeMillis())
                .amount(order.getFinalAmount())
                .status("SUCCESS")
                .createdAt(LocalDateTime.now())
                .build());

        // Record status history for payment
        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(previousStatus != null ? previousStatus.name() : null)
                .toStatus(Order.OrderStatus.PAID.name())
                .actor(order.getServerName())
                .occurredAt(LocalDateTime.now())
                .reason("Thanh toán thành công qua " + request.getPaymentMethod())
                .build());

        // Release active table assignments and close dining session if any
        if (order.getDiningSession() != null) {
            DiningSession session = order.getDiningSession();
            session.setStatus(DiningSessionStatus.CLOSED);
            session.setClosedAt(LocalDateTime.now());
            session.setClosedBy(order.getServerName());
            diningSessionRepository.save(session);

            List<TableAssignment> assignments = tableAssignmentRepository.findByDiningSessionId(session.getId());
            for (TableAssignment assignment : assignments) {
                if (assignment.isActive()) {
                    assignment.release("Thanh toán hóa đơn " + order.getOrderNumber());
                    tableAssignmentRepository.save(assignment);
                }
            }
        } else if (order.getTable() != null) {
            List<TableAssignment> assignments = tableAssignmentRepository.findByTableIdAndReleasedAtIsNull(order.getTable().getId());
            for (TableAssignment assignment : assignments) {
                assignment.release("Thanh toán hóa đơn " + order.getOrderNumber());
                tableAssignmentRepository.save(assignment);
            }
        }

        // Free up the table
        if (order.getTable() != null) {
            RestaurantTable table = order.getTable();
            table.setStatus(RestaurantTable.TableStatus.AVAILABLE);
            tableRepository.save(table);
        }

        return toDto(orderRepository.save(order));
    }

    private OrderDto toDto(Order order) {
        List<OrderItemDto> itemDtos = order.getItems().stream()
                .map(this::toItemDto)
                .collect(Collectors.toList());

        Long sessionId = order.getDiningSession() != null ? order.getDiningSession().getId() : null;
        String sessionCode = order.getDiningSession() != null ? order.getDiningSession().getSessionCode() : null;

        return OrderDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .tableId(order.getTable() != null ? order.getTable().getId() : null)
                .tableNumber(order.getTable() != null ? order.getTable().getTableNumber() : null)
                .zone(order.getTable() != null ? order.getTable().getZone() : null)
                .diningSessionId(sessionId)
                .sessionCode(sessionCode)
                .orderType(order.getOrderType())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .discountPercent(order.getDiscountPercent())
                .finalAmount(order.getFinalAmount())
                .paymentMethod(order.getPaymentMethod())
                .paymentTime(order.getPaymentTime())
                .createdAt(order.getCreatedAt())
                .note(order.getNote())
                .serverName(order.getServerName())
                .items(itemDtos)
                .build();
    }

    private OrderItemDto toItemDto(OrderItem item) {
        String itemName = item.getItemNameSnapshot() != null
                ? item.getItemNameSnapshot()
                : (item.getMenuItem() != null ? item.getMenuItem().getName() : null);

        String itemImage = item.getMenuItem() != null ? item.getMenuItem().getImageUrl() : null;
        Long menuItemId = item.getMenuItem() != null ? item.getMenuItem().getId() : null;

        return OrderItemDto.builder()
                .id(item.getId())
                .menuItemId(menuItemId)
                .menuItemName(itemName)
                .menuItemImage(itemImage)
                .quantity(item.getQuantity())
                .price(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .note(item.getNote())
                .status(item.getStatus())
                .build();
    }
}
