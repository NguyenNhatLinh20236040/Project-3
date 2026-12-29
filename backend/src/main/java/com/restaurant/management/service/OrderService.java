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

    private static final String MOVED_MESSAGE = "Hóa đơn vừa chuyển sang bàn khác, vui lòng tải lại";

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
        Order order = orderRepository.findOpenByTableId(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Bàn hiện tại chưa có đơn hàng nào"));
        return toDto(order);
    }

    @Transactional
    public OrderDto createCustomerOrder(CreateOrderRequest request) {
        Order.OrderType orderType = request.getOrderType() != null ? request.getOrderType() : Order.OrderType.DINE_IN;
        if (request.getItems().isEmpty()) {
            throw new BadRequestException("Vui lòng chọn ít nhất một món");
        }
        if (orderType == Order.OrderType.DINE_IN && request.getTableId() == null) {
            throw new BadRequestException("Vui lòng chọn số bàn phục vụ tại chỗ");
        }
        if (request.getTableId() != null
                && lockTable(request.getTableId()).getStatus() == RestaurantTable.TableStatus.RESERVED) {
            throw new BadRequestException("Bàn này đã được khách đặt trước, vui lòng chọn bàn trống khác");
        }
        request.setOpenOrderId(null); // only the POS shows a bill
        request.setDiningSessionId(null); // a guest must not attach an order to another table's session
        OrderDto order = createOrder(request, "Đặt món trực tuyến");
        // Public endpoint: never return the table's whole bill or another guest's name and phone.
        return OrderDto.builder()
                .orderNumber(order.getOrderNumber())
                .tableNumber(order.getTableNumber())
                .zone(order.getZone())
                .build();
    }

    @Transactional
    public OrderDto createOrder(CreateOrderRequest request, String actor) {
        DiningSession diningSession = null;
        RestaurantTable table = null;

        if (request.getTableId() != null) {
            table = lockTable(request.getTableId());
            Order openBill = orderRepository.findOpenByTableId(table.getId()).orElse(null);
            if (request.getOpenOrderId() != null && (openBill == null || !openBill.getId().equals(request.getOpenOrderId()))) {
                throw new BadRequestException(whereTheBillWent(request.getOpenOrderId(), table));
            }
            table.setStatus(RestaurantTable.TableStatus.OCCUPIED);
            tableRepository.save(table);

            // One table keeps one open bill: later rounds are added to it.
            if (openBill != null) {
                if (openBill.getNote() == null || openBill.getNote().isBlank()) {
                    openBill.setNote(request.getNote());
                }
                return addItemsToOrder(openBill.getId(), request.getItems(), actor);
            }
        }

        if (request.getDiningSessionId() != null) {
            diningSession = diningSessionRepository.findById(request.getDiningSessionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiên ăn với ID: " + request.getDiningSessionId()));
            if (diningSession.getStatus() == DiningSessionStatus.CLOSED || diningSession.getStatus() == DiningSessionStatus.CANCELLED) {
                throw new BadRequestException("Phiên ăn đã đóng hoặc đã hủy");
            }
        }

        if (table != null) {
            if (diningSession == null) {
                var activeAssignment = tableAssignmentRepository.findFirstByTableIdAndReleasedAtIsNull(table.getId());
                if (activeAssignment.isPresent() && activeAssignment.get().getDiningSession().getStatus() == DiningSessionStatus.OPEN) {
                    diningSession = activeAssignment.get().getDiningSession();
                } else {
                    String sessionCode = "SES-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" +
                            UUID.randomUUID().toString().substring(0, 6).toUpperCase();

                    diningSession = diningSessionRepository.save(DiningSession.builder()
                            .sessionCode(sessionCode)
                            .guestCount(table.getCapacity())
                            .status(DiningSessionStatus.OPEN)
                            .openedBy(actor)
                            .startedAt(LocalDateTime.now())
                            .build());

                    TableAssignment assignment = TableAssignment.builder()
                            .diningSession(diningSession)
                            .table(table)
                            .assignedAt(LocalDateTime.now())
                            .assignedBy(actor)
                            .build();

                    tableAssignmentRepository.save(assignment);
                }
            }
        }

        String orderNumber = "ORD-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" +
                UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        Order order = Order.builder()
                .orderNumber(orderNumber)
                .table(table)
                .diningSession(diningSession)
                .orderType(request.getOrderType() != null ? request.getOrderType() : Order.OrderType.DINE_IN)
                .status(Order.OrderStatus.PENDING)
                .note(request.getNote())
                .serverName(actor)
                .createdAt(LocalDateTime.now())
                .build();

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (AddOrderItemRequest itemReq : request.getItems()) {
                order.addItem(newItem(itemReq));
            }
        }

        order.recalculateTotals();
        Order saved = orderRepository.save(order);

        // Record initial status history
        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(saved)
                .fromStatus(null)
                .toStatus(saved.getStatus().name())
                .actor(actor)
                .occurredAt(LocalDateTime.now())
                .reason("Khởi tạo đơn hàng")
                .build());

        for (OrderItem item : saved.getItems()) {
            orderItemStatusHistoryRepository.save(OrderItemStatusHistory.builder()
                    .orderItem(item)
                    .fromStatus(null)
                    .toStatus(item.getStatus().name())
                    .actor(actor)
                    .occurredAt(LocalDateTime.now())
                    .reason("Thêm món vào đơn")
                    .build());
        }

        return toDto(saved);
    }

    @Transactional
    public OrderDto addItemsToOrder(Long orderId, List<AddOrderItemRequest> itemRequests, String actor) {
        Order order = lockOrder(orderId);

        if (order.getStatus() == Order.OrderStatus.PAID || order.getStatus() == Order.OrderStatus.CANCELLED) {
            throw new BadRequestException("Không thể thêm món vào đơn hàng đã thanh toán hoặc đã hủy");
        }

        List<OrderItem> newItems = new ArrayList<>();
        for (AddOrderItemRequest itemReq : itemRequests) {
            OrderItem item = newItem(itemReq);
            order.addItem(item);
            newItems.add(orderItemRepository.save(item)); // needs an id before its history is written
        }

        order.recalculateTotals();
        updateProgress(order, actor);
        Order saved = orderRepository.save(order);

        for (OrderItem item : newItems) {
            orderItemStatusHistoryRepository.save(OrderItemStatusHistory.builder()
                    .orderItem(item)
                    .fromStatus(null)
                    .toStatus(item.getStatus().name())
                    .actor(actor)
                    .occurredAt(LocalDateTime.now())
                    .reason("Thêm món bổ sung")
                    .build());
        }

        return toDto(saved);
    }

    @Transactional
    public OrderDto updateOrderStatus(Long orderId, Order.OrderStatus status, String actor) {
        Order order = lockOrder(orderId);

        Order.OrderStatus previousStatus = order.getStatus();
        if (previousStatus == Order.OrderStatus.PAID || previousStatus == Order.OrderStatus.CANCELLED) {
            throw new BadRequestException("Đơn hàng đã thanh toán hoặc đã hủy, không thể đổi trạng thái");
        }
        if (status == Order.OrderStatus.PAID) {
            throw new BadRequestException("Đơn chỉ chuyển sang đã thanh toán qua bước thu tiền");
        }
        if (status == Order.OrderStatus.CANCELLED && order.getItems().stream().anyMatch(i ->
                i.getStatus() != OrderItem.ItemStatus.QUEUED && i.getStatus() != OrderItem.ItemStatus.CANCELLED)) {
            throw new BadRequestException("Đơn có món đang nấu hoặc đã ra, không thể hủy");
        }
        order.setStatus(status);

        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(previousStatus != null ? previousStatus.name() : null)
                .toStatus(status.name())
                .actor(actor)
                .occurredAt(LocalDateTime.now())
                .reason("Cập nhật trạng thái đơn hàng")
                .build());

        if (status == Order.OrderStatus.CANCELLED) {
            releaseTable(order, DiningSessionStatus.CANCELLED, "Hủy đơn hàng " + order.getOrderNumber(), actor);
        }

        return toDto(orderRepository.save(order));
    }

    /** shown: the status on the caller's screen, so an outdated "start cooking" is not taken for an undo. */
    @Transactional
    public OrderItemDto updateOrderItemStatus(Long itemId, OrderItem.ItemStatus status, OrderItem.ItemStatus shown, String actor) {
        OrderItem item = lockItem(itemId);
        OrderItem.ItemStatus previousStatus = item.getStatus();
        boolean undo = (previousStatus == OrderItem.ItemStatus.COOKING && status == OrderItem.ItemStatus.QUEUED)
                || (previousStatus == OrderItem.ItemStatus.READY && status == OrderItem.ItemStatus.COOKING);
        boolean nextStep = (previousStatus == OrderItem.ItemStatus.QUEUED && status == OrderItem.ItemStatus.COOKING)
                || (previousStatus == OrderItem.ItemStatus.COOKING && status == OrderItem.ItemStatus.READY)
                || (previousStatus == OrderItem.ItemStatus.READY && status == OrderItem.ItemStatus.SERVED);
        boolean staleScreen = shown != null && shown != previousStatus;
        boolean billCancelled = item.getOrder().getStatus() == Order.OrderStatus.CANCELLED;
        if (billCancelled || staleScreen || (!nextStep && !undo)) {
            throw new BadRequestException("Món vừa đổi trạng thái hoặc bước này không hợp lệ, vui lòng tải lại");
        }

        item.setStatus(status);
        orderItemRepository.save(item);
        recordItemHistory(item, previousStatus, actor, undo ? "Hoàn tác" : "Cập nhật trạng thái chế biến");
        updateProgress(item.getOrder(), actor);

        return toItemDto(item);
    }

    @Transactional
    public OrderDto cancelOrderItem(Long itemId, CancelOrderItemRequest request, String actor) {
        OrderItem item = lockItem(itemId);
        Order order = item.getOrder();
        if (order.getStatus() == Order.OrderStatus.PAID || order.getStatus() == Order.OrderStatus.CANCELLED) {
            throw new BadRequestException("Không thể hủy món của đơn hàng đã thanh toán hoặc đã hủy");
        }
        if (item.getStatus() != OrderItem.ItemStatus.QUEUED) {
            throw new BadRequestException("Chỉ hủy được món đang chờ nấu");
        }
        int remaining = item.getQuantity() - request.getQuantity();
        if (remaining < 0) {
            throw new BadRequestException("Món này chỉ còn " + item.getQuantity() + " phần");
        }

        String reason = request.getReason();
        if (remaining == 0) {
            item.setStatus(OrderItem.ItemStatus.CANCELLED);
        } else {
            reason = "Giảm từ " + item.getQuantity() + " còn " + remaining + ": " + reason;
            item.setQuantity(remaining);
        }
        recordItemHistory(item, OrderItem.ItemStatus.QUEUED, actor, reason);

        order.recalculateTotals();
        if (order.getItems().stream().allMatch(i -> i.getStatus() == OrderItem.ItemStatus.CANCELLED)) {
            return updateOrderStatus(order.getId(), Order.OrderStatus.CANCELLED, actor);
        }
        updateProgress(order, actor);
        return toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderDto checkout(Long orderId, CheckoutRequest request, String actor) {
        Order order = lockOrder(orderId);

        if (order.getStatus() == Order.OrderStatus.PAID) {
            throw new BadRequestException("Đơn hàng này đã được thanh toán trước đó");
        }
        if (order.getStatus() == Order.OrderStatus.CANCELLED) {
            throw new BadRequestException("Đơn hàng này đã bị hủy");
        }

        if (paymentRepository.findFirstByOrderIdAndStatus(order.getId(), "SUCCEEDED").isPresent()) {
            throw new BadRequestException("Đơn hàng này đã có giao dịch thanh toán thành công");
        }

        Order.OrderStatus previousStatus = order.getStatus();

        order.setPaymentMethod(request.getPaymentMethod());
        order.setDiscountPercent(request.getDiscountPercent() != null ? request.getDiscountPercent() : 0);
        order.recalculateTotals();
        if (request.getExpectedTotal() != null && order.getTotalAmount().compareTo(request.getExpectedTotal()) != 0) {
            throw new BadRequestException("Hóa đơn vừa thay đổi, vui lòng kiểm tra lại số tiền");
        }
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
                .createdBy(actor)
                .note(request.getNote())
                .build());

        // Create Payment Transaction
        paymentTransactionRepository.save(PaymentTransaction.builder()
                .payment(payment)
                .provider("INTERNAL")
                .providerTransactionId("TX-" + UUID.randomUUID().toString())
                .idempotencyKey("IDEMP-" + order.getId())
                .amount(order.getFinalAmount())
                .status("SUCCESS")
                .createdAt(LocalDateTime.now())
                .build());

        // Record status history for payment
        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(previousStatus != null ? previousStatus.name() : null)
                .toStatus(Order.OrderStatus.PAID.name())
                .actor(actor)
                .occurredAt(LocalDateTime.now())
                .reason("Thanh toán thành công qua " + request.getPaymentMethod())
                .build());

        releaseTable(order, DiningSessionStatus.CLOSED, "Thanh toán hóa đơn " + order.getOrderNumber(), actor);

        return toDto(orderRepository.save(order));
    }

    private String whereTheBillWent(Long shownOrderId, RestaurantTable shownTable) {
        return orderRepository.findById(shownOrderId)
                .filter(bill -> bill.getStatus() != Order.OrderStatus.PAID && bill.getStatus() != Order.OrderStatus.CANCELLED)
                .map(Order::getTable)
                .filter(table -> !table.getId().equals(shownTable.getId()))
                .map(table -> "Hóa đơn đã sang " + table.getTableNumber() + ", hãy mở " + table.getTableNumber() + " để gọi thêm")
                .orElse("Hóa đơn của bàn vừa thay đổi, vui lòng kiểm tra lại rồi gửi");
    }

    /**
     * Guests change seats: the open bill, its dishes and its dining session follow them to a free table.
     * fromTableId: where the caller saw the bill, so an outdated floor map cannot move it a second time.
     */
    @Transactional
    public OrderDto moveToTable(Long orderId, Long fromTableId, Long tableId, String actor) {
        if (!orderRepository.existsById(orderId)) {
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng với ID: " + orderId);
        }
        Long currentTableId = orderRepository.findTableIdByOrderId(orderId)
                .orElseThrow(() -> new BadRequestException("Đơn hàng này không gắn với bàn nào"));
        if (!currentTableId.equals(fromTableId)) {
            throw new BadRequestException(MOVED_MESSAGE);
        }
        if (currentTableId.equals(tableId)) {
            throw new BadRequestException("Hóa đơn đang ở bàn này rồi");
        }
        // Always the lower id first, so two crossing moves cannot wait for each other forever
        RestaurantTable lower = lockTable(Math.min(currentTableId, tableId));
        RestaurantTable higher = lockTable(Math.max(currentTableId, tableId));
        RestaurantTable to = lower.getId().equals(tableId) ? lower : higher;
        Order order = orderRepository.findById(orderId).orElseThrow();
        RestaurantTable from = order.getTable();
        if (!from.getId().equals(currentTableId)) {
            throw new BadRequestException(MOVED_MESSAGE);
        }

        if (order.getStatus() == Order.OrderStatus.PAID || order.getStatus() == Order.OrderStatus.CANCELLED) {
            throw new BadRequestException("Hóa đơn đã thanh toán hoặc đã hủy, không thể đổi bàn");
        }
        if (to.getStatus() == RestaurantTable.TableStatus.RESERVED) {
            throw new BadRequestException(to.getTableNumber() + " đã được đặt trước. Nếu chưa tới giờ khách đến, hãy đổi bàn về Trống rồi chuyển");
        }
        if (to.getStatus() != RestaurantTable.TableStatus.AVAILABLE || orderRepository.findOpenByTableId(tableId).isPresent()) {
            throw new BadRequestException(to.getTableNumber() + " không còn trống, vui lòng chọn bàn khác");
        }

        DiningSession session = order.getDiningSession();
        if (session != null) {
            for (TableAssignment seat : tableAssignmentRepository.findByDiningSessionId(session.getId())) {
                if (seat.isActive()) {
                    seat.release("Đổi sang " + to.getTableNumber());
                    tableAssignmentRepository.save(seat);
                }
            }
            tableAssignmentRepository.save(TableAssignment.builder()
                    .diningSession(session).table(to).assignedAt(LocalDateTime.now()).assignedBy(actor).build());
        }

        order.setTable(to);
        Order saved = orderRepository.saveAndFlush(order); // the checks below must no longer find this bill on the old table
        to.setStatus(RestaurantTable.TableStatus.OCCUPIED);
        tableRepository.save(to);
        if (orderRepository.findOpenByTableId(from.getId()).isEmpty()) {
            freeTable(from);
        }
        return toDto(saved);
    }

    private RestaurantTable lockTable(Long tableId) {
        return tableRepository.findByIdForUpdate(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bàn với ID: " + tableId));
    }

    /** Every change to a bill locks its table row first, so two devices never change one bill at the same time. */
    private Order lockOrder(Long orderId) {
        Long lockedTableId = orderRepository.findTableIdByOrderId(orderId).orElse(null);
        if (lockedTableId != null) {
            lockTable(lockedTableId);
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với ID: " + orderId));
        // The bill moved while this request waited: the lock it holds is on the wrong table
        if (order.getTable() != null && !order.getTable().getId().equals(lockedTableId)) {
            throw new BadRequestException(MOVED_MESSAGE);
        }
        return order;
    }

    private OrderItem lockItem(Long itemId) {
        return orderItemRepository.findOrderIdByItemId(itemId)
                .map(this::lockOrder)
                .flatMap(order -> order.getItems().stream().filter(item -> item.getId().equals(itemId)).findFirst())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy món trong đơn với ID: " + itemId));
    }

    private OrderItem newItem(AddOrderItemRequest request) {
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new BadRequestException("Số lượng món phải lớn hơn 0");
        }

        MenuItem menuItem = menuItemRepository.findById(request.getMenuItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy món ăn ID: " + request.getMenuItemId()));
        if (!Boolean.TRUE.equals(menuItem.getIsAvailable())) {
            throw new BadRequestException("Món " + menuItem.getName() + " đã hết hàng");
        }

        return OrderItem.builder()
                .menuItem(menuItem)
                .itemNameSnapshot(menuItem.getName())
                .quantity(request.getQuantity())
                .price(menuItem.getPrice())
                .unitPrice(menuItem.getPrice())
                .note(request.getNote())
                .status(OrderItem.ItemStatus.QUEUED)
                .build();
    }

    private void recordItemHistory(OrderItem item, OrderItem.ItemStatus from, String actor, String reason) {
        orderItemStatusHistoryRepository.save(OrderItemStatusHistory.builder()
                .orderItem(item)
                .fromStatus(from.name())
                .toStatus(item.getStatus().name())
                .actor(actor)
                .occurredAt(LocalDateTime.now())
                .reason(reason)
                .build());
    }

    /** An unpaid bill follows its dishes: nothing started, something started, everything served. */
    private void updateProgress(Order order, String actor) {
        Order.OrderStatus previousStatus = order.getStatus();
        if (previousStatus == Order.OrderStatus.PAID || previousStatus == Order.OrderStatus.CANCELLED) {
            return;
        }
        List<OrderItem.ItemStatus> dishes = order.getItems().stream().map(OrderItem::getStatus)
                .filter(s -> s != OrderItem.ItemStatus.CANCELLED).toList();
        Order.OrderStatus progress = dishes.stream().allMatch(s -> s == OrderItem.ItemStatus.QUEUED) ? Order.OrderStatus.PENDING
                : dishes.stream().allMatch(s -> s == OrderItem.ItemStatus.SERVED) ? Order.OrderStatus.SERVED
                : Order.OrderStatus.PREPARING;
        if (progress == previousStatus) {
            return;
        }
        order.setStatus(progress);
        orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(previousStatus.name())
                .toStatus(progress.name())
                .actor(actor)
                .occurredAt(LocalDateTime.now())
                .reason("Theo tiến độ món")
                .build());
    }

    /** Closes the dining session and frees the table, unless another unpaid bill is still on it. */
    private void releaseTable(Order order, DiningSessionStatus sessionStatus, String reason, String actor) {
        RestaurantTable table = order.getTable();
        if (table != null && orderRepository.findOpenByTableId(table.getId()).isPresent()) {
            return;
        }

        DiningSession session = order.getDiningSession();
        List<TableAssignment> assignments = List.of();
        if (session != null) {
            session.setStatus(sessionStatus);
            session.setClosedAt(LocalDateTime.now());
            session.setClosedBy(actor);
            diningSessionRepository.save(session);
            assignments = tableAssignmentRepository.findByDiningSessionId(session.getId());
        } else if (table != null) {
            assignments = tableAssignmentRepository.findByTableIdAndReleasedAtIsNull(table.getId());
        }
        for (TableAssignment assignment : assignments) {
            if (assignment.isActive()) {
                assignment.release(reason);
                tableAssignmentRepository.save(assignment);
            }
        }

        if (table != null) {
            freeTable(table);
        }
    }

    /** Guests who paid early and still wait for food keep the table; staff free it when they leave. */
    private void freeTable(RestaurantTable table) {
        if (!orderItemRepository.existsPaidDishStillToServe(
                table.getId(), LocalDateTime.now().minus(KitchenService.PAID_VISIBLE))) {
            table.setStatus(RestaurantTable.TableStatus.AVAILABLE);
            tableRepository.save(table);
        }
    }

    private OrderDto toDto(Order order) {
        List<OrderItemDto> itemDtos = order.getItems().stream()
                .filter(item -> item.getStatus() != OrderItem.ItemStatus.CANCELLED)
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
