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
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class TableBillingTest {

    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private OrderService orderService;
    @Autowired private TableService tableService;
    @Autowired private ReservationService reservationService;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private OrderItemStatusHistoryRepository itemHistoryRepository;
    @Autowired private OrderStatusHistoryRepository orderHistoryRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private MenuItemRepository menuItemRepository;
    @Autowired private RestaurantTableRepository tableRepository;
    @Autowired private TableAssignmentRepository assignmentRepository;

    private RestaurantTable table;
    private MenuItem dish;
    private MenuItem drink;

    @BeforeEach
    void setUp() {
        table = newTable();
        dish = newMenuItem("Món thử", "100000");
        drink = newMenuItem("Đồ uống thử", "50000");
    }

    @Test
    @DisplayName("Khách gọi thêm thì món vào hóa đơn đang mở của bàn")
    @Transactional
    void secondRoundGoesToTheOpenBill() {
        OrderDto first = orderService.createOrder(order(dish, 1), "staff");
        OrderDto second = orderService.createOrder(order(drink, 1), "staff");

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(second.getItems()).hasSize(2);
        assertThat(second.getFinalAmount()).isEqualByComparingTo("150000");
    }

    @Test
    @DisplayName("API công khai không trả hóa đơn hay ghi chú của khách khác cùng bàn")
    @Transactional
    void customerRoundDoesNotExposeTheTableBill() {
        CreateOrderRequest first = order(dish, 1);
        first.setNote("Khách: A (0901234567)");
        orderService.createOrder(first, "staff");

        OrderDto response = orderService.createCustomerOrder(order(drink, 1));

        assertThat(response.getTableNumber()).isEqualTo(table.getTableNumber());
        assertThat(response.getItems()).isEmpty();
        assertThat(response.getNote()).isNull();
        assertThat(response.getFinalAmount()).isNull();
        assertThat(orderService.getActiveOrderByTableId(table.getId()).getFinalAmount()).isEqualByComparingTo("150000");
    }

    @Test
    @DisplayName("Bàn chỉ về Trống khi không còn đơn nào chưa trả")
    @Transactional
    void tableStaysOccupiedWhileAnotherBillIsUnpaid() {
        OrderDto first = orderService.createOrder(order(dish, 1), "staff");
        Order leftover = orderRepository.save(Order.builder().orderNumber("ORD-" + UUID.randomUUID())
                .table(table).createdAt(LocalDateTime.now().minusHours(1)).build());
        serve(first.getItems().get(0).getId());

        orderService.checkout(first.getId(), pay(), "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
        assertThat(orderService.getActiveOrderByTableId(table.getId()).getId()).isEqualTo(leftover.getId());

        orderService.updateOrderStatus(leftover.getId(), Order.OrderStatus.CANCELLED, "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
    }

    @Test
    @DisplayName("Hóa đơn ghi đúng người mở, người gọi thêm và người thu tiền")
    @Transactional
    void eachPersonIsRecordedForTheirOwnAction() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "lan");
        Long added = orderService.createOrder(order(drink, 1), "minh").getItems().get(1).getId();
        serve(bill.getItems().get(0).getId());
        serve(added);
        orderService.checkout(bill.getId(), pay(), "thu");

        Order saved = orderRepository.findById(bill.getId()).orElseThrow();
        assertThat(saved.getServerName()).isEqualTo("lan");
        assertThat(saved.getDiningSession().getOpenedBy()).isEqualTo("lan");
        assertThat(saved.getDiningSession().getClosedBy()).isEqualTo("thu");
        assertThat(itemHistoryRepository.findByOrderItemIdOrderByOccurredAtAsc(added).get(0).getActor()).isEqualTo("minh");
        assertThat(paymentRepository.findByOrderId(bill.getId()).get(0).getCreatedBy()).isEqualTo("thu");
        assertThat(orderHistoryRepository.findByOrderIdOrderByOccurredAtAsc(bill.getId()))
                .filteredOn(h -> h.getToStatus().equals("PAID")).extracting(OrderStatusHistory::getActor).containsExactly("thu");
        assertThat(orderHistoryRepository.findByOrderIdOrderByOccurredAtAsc(bill.getId()))
                .filteredOn(h -> h.getToStatus().equals("PREPARING")).extracting(OrderStatusHistory::getActor).containsOnly("bep");
    }

    @Test
    @DisplayName("Hủy món cuối thì lịch sử đơn và phiên ăn ghi người hủy; khách tự gọi ghi là đặt trực tuyến")
    @Transactional
    void cancellerAndGuestAreRecorded() {
        orderService.createCustomerOrder(order(dish, 1));
        OrderDto bill = orderService.getActiveOrderByTableId(table.getId());
        assertThat(bill.getServerName()).isEqualTo("Đặt món trực tuyến");

        orderService.cancelOrderItem(bill.getItems().get(0).getId(), cancel(1, "Khách đổi ý"), "minh");

        assertThat(orderHistoryRepository.findByOrderIdOrderByOccurredAtAsc(bill.getId()))
                .filteredOn(h -> h.getToStatus().equals("CANCELLED")).extracting(OrderStatusHistory::getActor).containsExactly("minh");
        assertThat(orderRepository.findById(bill.getId()).orElseThrow().getDiningSession().getClosedBy()).isEqualTo("minh");
    }

    @Test
    @DisplayName("Đơn đã hủy không thu tiền được")
    @Transactional
    void cancelledBillCannotBePaid() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        orderService.updateOrderStatus(bill.getId(), Order.OrderStatus.CANCELLED, "staff");

        assertThatThrownBy(() -> orderService.checkout(bill.getId(), pay(), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã bị hủy");
    }

    @Test
    @DisplayName("Đổi trạng thái đơn không đi vòng qua thu tiền hay hủy món")
    @Transactional
    void orderStatusCannotBypassPaymentOrCancelRules() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");

        assertThatThrownBy(() -> orderService.updateOrderStatus(bill.getId(), Order.OrderStatus.PAID, "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("thu tiền");
        orderService.updateOrderItemStatus(bill.getItems().get(0).getId(), OrderItem.ItemStatus.COOKING, null, "staff");
        assertThatThrownBy(() -> orderService.updateOrderStatus(bill.getId(), Order.OrderStatus.CANCELLED, "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đang nấu");
        orderService.checkout(bill.getId(), pay(), "staff");
        for (Order.OrderStatus status : List.of(Order.OrderStatus.PENDING, Order.OrderStatus.CANCELLED)) {
            assertThatThrownBy(() -> orderService.updateOrderStatus(bill.getId(), status, "staff"))
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("đã thanh toán");
        }
    }

    @Test
    @DisplayName("API khách không nhận đơn rỗng, không lách bàn đặt trước, không gắn vào phiên ăn của bàn khác")
    @Transactional
    void customerOrderOnlyTouchesTheChosenTable() {
        CreateOrderRequest empty = order(dish, 1);
        empty.setItems(List.of());
        assertThatThrownBy(() -> orderService.createCustomerOrder(empty))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("ít nhất một món");

        Long otherSession = orderService.createOrder(order(dish, 1), "staff").getDiningSessionId();
        table = newTable();
        CreateOrderRequest foreign = order(dish, 1);
        foreign.setDiningSessionId(otherSession);
        orderService.createCustomerOrder(foreign);
        assertThat(orderService.getActiveOrderByTableId(table.getId()).getDiningSessionId()).isNotEqualTo(otherSession);

        table = newTable();
        table.setStatus(RestaurantTable.TableStatus.RESERVED);
        tableRepository.save(table);
        CreateOrderRequest takeaway = order(dish, 1);
        takeaway.setOrderType(Order.OrderType.TAKEAWAY);
        assertThatThrownBy(() -> orderService.createCustomerOrder(takeaway))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đặt trước");
    }

    @Test
    @DisplayName("Không thu tiền khi hóa đơn đã khác số thu ngân đang thấy")
    @Transactional
    void paymentIsRejectedWhenTheBillChanged() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        orderService.createCustomerOrder(order(drink, 1));

        CheckoutRequest request = pay();
        request.setExpectedTotal(new BigDecimal("100000"));
        assertThatThrownBy(() -> orderService.checkout(bill.getId(), request, "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("vừa thay đổi");

        request.setExpectedTotal(new BigDecimal("150000"));
        request.setDiscountPercent(10);
        assertThat(orderService.checkout(bill.getId(), request, "staff").getFinalAmount()).isEqualByComparingTo("135000");
    }

    @Test
    @DisplayName("Món đã báo hết không gọi được, kể cả khi gọi thêm")
    @Transactional
    void soldOutDishIsRejected() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        drink.setIsAvailable(false);
        menuItemRepository.save(drink);

        assertThatThrownBy(() -> orderService.createOrder(order(drink, 1), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("hết hàng");
        assertThatThrownBy(() -> orderService.addItemsToOrder(bill.getId(), order(drink, 1).getItems(), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("hết hàng");
    }

    @Test
    @DisplayName("Giảm rồi hủy hẳn món chờ nấu: tổng tiền giảm theo, lịch sử ghi người và lý do")
    @Transactional
    void waitingDishCanBeReducedThenCancelled() {
        orderService.createOrder(order(dish, 1), "staff");
        Long item = orderService.createOrder(order(drink, 3), "staff").getItems().get(1).getId();

        OrderDto reduced = orderService.cancelOrderItem(item, cancel(1, "Khách đổi ý"), "staff");
        assertThat(reduced.getFinalAmount()).isEqualByComparingTo("200000");
        assertThat(lastHistory(item).getToStatus()).isEqualTo("QUEUED");
        assertThat(lastHistory(item).getReason()).isEqualTo("Giảm từ 3 còn 2: Khách đổi ý");

        OrderDto cancelled = orderService.cancelOrderItem(item, cancel(2, "Hết nguyên liệu"), "admin");
        assertThat(cancelled.getFinalAmount()).isEqualByComparingTo("100000");
        assertThat(cancelled.getItems()).extracting(OrderItemDto::getId).doesNotContain(item);
        assertThat(lastHistory(item).getToStatus()).isEqualTo("CANCELLED");
        assertThat(lastHistory(item).getActor()).isEqualTo("admin");
        assertThat(lastHistory(item).getReason()).isEqualTo("Hết nguyên liệu");
    }

    @Test
    @DisplayName("Không hủy quá số đã gọi, không hủy món đang nấu, không hủy món của đơn đã trả")
    @Transactional
    void dishThatCannotBeCancelledIsRejected() {
        OrderDto bill = orderService.createOrder(order(dish, 2), "staff");
        Long item = bill.getItems().get(0).getId();
        Long waiting = orderService.createOrder(order(drink, 1), "staff").getItems().get(1).getId();

        assertThatThrownBy(() -> orderService.cancelOrderItem(item, cancel(3, "Nhầm"), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("chỉ còn 2 phần");
        orderService.updateOrderItemStatus(item, OrderItem.ItemStatus.COOKING, null, "staff");
        assertThatThrownBy(() -> orderService.cancelOrderItem(item, cancel(1, "Nhầm"), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("chờ nấu");
        Long gone = orderService.createOrder(order(drink, 1), "staff").getItems().get(2).getId();
        orderService.cancelOrderItem(gone, cancel(1, "Nhầm"), "staff");
        assertThatThrownBy(() -> orderService.updateOrderItemStatus(gone, OrderItem.ItemStatus.COOKING, null, "staff"))
                .isInstanceOf(BadRequestException.class);
        orderService.checkout(bill.getId(), pay(), "staff");
        assertThatThrownBy(() -> orderService.cancelOrderItem(waiting, cancel(1, "Nhầm"), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã thanh toán");
    }

    @Test
    @DisplayName("Hủy món cuối cùng thì hủy đơn và trả bàn về Trống")
    @Transactional
    void cancellingTheLastDishClosesTheBill() {
        Long item = orderService.createOrder(order(dish, 1), "staff").getItems().get(0).getId();

        OrderDto closed = orderService.cancelOrderItem(item, cancel(1, "Mở nhầm bàn"), "staff");

        assertThat(closed.getStatus()).isEqualTo(Order.OrderStatus.CANCELLED);
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
    }

    @Test
    @DisplayName("Món đã hủy không tính vào món bán chạy")
    @Transactional
    void cancelledDishIsNotCountedAsSold() {
        OrderDto bill = orderService.createOrder(order(dish, 500), "staff");
        Long item = orderService.createOrder(order(drink, 900), "staff").getItems().get(1).getId();
        orderService.cancelOrderItem(item, cancel(900, "Nhầm số lượng"), "staff");
        orderService.checkout(bill.getId(), pay(), "staff");

        assertThat(orderItemRepository.findTopSellingMenuItems(PageRequest.of(0, 5)))
                .extracting(row -> row[0]).contains(dish.getId()).doesNotContain(drink.getId());
    }

    @Test
    @DisplayName("Món đi từng bước, hoàn tác được một bước trước khi ra món")
    @Transactional
    void dishMovesOneStepAndCanStepBackBeforeServed() {
        Long item = orderService.createOrder(order(dish, 1), "staff").getItems().get(0).getId();

        assertRejected(item, OrderItem.ItemStatus.READY);
        move(item, OrderItem.ItemStatus.COOKING);
        assertRejected(item, OrderItem.ItemStatus.COOKING); // máy thứ hai bấm trễ
        assertRejected(item, OrderItem.ItemStatus.SERVED);
        move(item, OrderItem.ItemStatus.QUEUED);
        assertThat(lastHistory(item).getReason()).isEqualTo("Hoàn tác");
        assertThat(lastHistory(item).getActor()).isEqualTo("bep");
        move(item, OrderItem.ItemStatus.COOKING);
        move(item, OrderItem.ItemStatus.READY);
        move(item, OrderItem.ItemStatus.COOKING);
        move(item, OrderItem.ItemStatus.READY);
        move(item, OrderItem.ItemStatus.SERVED);
        assertRejected(item, OrderItem.ItemStatus.READY);
    }

    @Test
    @DisplayName("Máy hiển thị cũ bấm nút thì bị từ chối, không biến thành hoàn tác")
    @Transactional
    void staleScreenDoesNotUndoSomeoneElsesWork() {
        Long item = orderService.createOrder(order(dish, 1), "staff").getItems().get(0).getId();
        move(item, OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY);

        assertThatThrownBy(() -> orderService.updateOrderItemStatus(
                item, OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.QUEUED, "bep"))
                .isInstanceOf(BadRequestException.class);
        assertThat(lastHistory(item).getToStatus()).isEqualTo("READY");
    }

    @Test
    @DisplayName("Đơn có món chờ bưng thì không hủy cả đơn được")
    @Transactional
    void billWithAReadyDishCannotBeCancelled() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        move(bill.getItems().get(0).getId(), OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY);

        assertThatThrownBy(() -> orderService.updateOrderStatus(bill.getId(), Order.OrderStatus.CANCELLED, "staff"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Thu tiền khi còn món chưa ra thì bàn vẫn Có khách, nhân viên tự trả bàn khi khách đi")
    @Transactional
    void payingWithFoodPendingKeepsTheTableOccupied() {
        List<List<OrderItem.ItemStatus>> unserved = List.of(List.of(),
                List.of(OrderItem.ItemStatus.COOKING),
                List.of(OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY));
        for (List<OrderItem.ItemStatus> steps : unserved) {
            table = newTable();
            OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
            move(bill.getItems().get(0).getId(), steps.toArray(new OrderItem.ItemStatus[0]));

            assertThat(orderService.checkout(bill.getId(), pay(), "staff").getStatus()).isEqualTo(Order.OrderStatus.PAID);
            assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
            tableService.updateTableStatus(table.getId(), RestaurantTable.TableStatus.AVAILABLE);
            assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
        }
    }

    @Test
    @DisplayName("Khách trả tiền sớm còn đợi món: lịch đặt của người khác không lấy mất bàn")
    @Transactional
    void reservationDoesNotTakeTheTableOfGuestsStillWaiting() {
        orderService.checkout(orderService.createOrder(order(dish, 1), "staff").getId(), pay(), "staff");
        ReservationRequest request = new ReservationRequest();
        request.setCustomerName("Khách mai");
        request.setCustomerPhone("0900000000");
        request.setGuestCount(2);
        request.setReservationTime(LocalDateTime.now().plusDays(1));
        request.setTableId(table.getId());

        Long id = reservationService.createReservation(request).getId();
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
        reservationService.updateReservationStatus(id, Reservation.ReservationStatus.CANCELLED, null);
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
    }

    @Test
    @DisplayName("Món của hóa đơn trả sớm chưa ra thì hóa đơn sau thu hay hủy cũng không trả bàn")
    @Transactional
    void laterBillDoesNotFreeTheTableWhileEarlierFoodIsPending() {
        Long earlyDish = orderService.createOrder(order(dish, 1), "staff").getItems().get(0).getId();
        orderService.checkout(orderService.getActiveOrderByTableId(table.getId()).getId(), pay(), "staff");

        Long dropped = orderService.createOrder(order(drink, 1), "staff").getItems().get(0).getId();
        orderService.cancelOrderItem(dropped, cancel(1, "Khách đổi ý"), "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);

        OrderDto second = orderService.createOrder(order(drink, 1), "staff");
        serve(second.getItems().get(0).getId());
        orderService.checkout(second.getId(), pay(), "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);

        serve(earlyDish);
        OrderDto third = orderService.createOrder(order(drink, 1), "staff");
        serve(third.getItems().get(0).getId());
        orderService.checkout(third.getId(), pay(), "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
    }

    @Test
    @DisplayName("Không nấu món của đơn đã hủy")
    @Transactional
    void dishOfACancelledBillCannotBeCooked() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        orderService.updateOrderStatus(bill.getId(), Order.OrderStatus.CANCELLED, "staff");
        assertRejected(bill.getItems().get(0).getId(), OrderItem.ItemStatus.COOKING);
    }

    @Test
    @DisplayName("Món đã ra hết thì thu tiền xong bàn về Trống, món đã hủy không tính")
    @Transactional
    void payingAfterEverythingIsServedFreesTheTable() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        Long cancelled = orderService.createOrder(order(drink, 1), "staff").getItems().get(1).getId();
        orderService.cancelOrderItem(cancelled, cancel(1, "Khách đổi ý"), "staff");
        serve(bill.getItems().get(0).getId());

        orderService.checkout(bill.getId(), pay(), "staff");

        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
    }

    @Test
    @DisplayName("Trạng thái đơn đi theo tiến độ của các món")
    @Transactional
    void billProgressFollowsItsDishes() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        Long first = bill.getItems().get(0).getId();
        assertThat(billStatus(bill)).isEqualTo(Order.OrderStatus.PENDING);

        move(first, OrderItem.ItemStatus.COOKING);
        assertThat(billStatus(bill)).isEqualTo(Order.OrderStatus.PREPARING);
        move(first, OrderItem.ItemStatus.READY, OrderItem.ItemStatus.SERVED);
        assertThat(billStatus(bill)).isEqualTo(Order.OrderStatus.SERVED);

        Long second = orderService.createOrder(order(drink, 1), "staff").getItems().get(1).getId();
        assertThat(billStatus(bill)).isEqualTo(Order.OrderStatus.PREPARING);
        orderService.cancelOrderItem(second, cancel(1, "Khách đổi ý"), "staff");
        assertThat(billStatus(bill)).isEqualTo(Order.OrderStatus.SERVED);

        Long third = orderService.createOrder(order(drink, 1), "staff").getItems().get(1).getId();
        orderService.checkout(bill.getId(), pay(), "staff");
        serve(third);
        assertThat(billStatus(bill)).isEqualTo(Order.OrderStatus.PAID);
    }

    @Test
    @DisplayName("Bàn còn đơn chưa trả thì không ai đổi được trạng thái")
    @Transactional
    void tableWithUnpaidBillStaysOccupied() {
        orderService.createOrder(order(dish, 1), "staff");

        assertThatThrownBy(() -> tableService.updateTableStatus(table.getId(), RestaurantTable.TableStatus.AVAILABLE))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("chưa thanh toán");
        assertThatThrownBy(() -> tableService.updateTable(table.getId(), TableDto.builder().tableNumber(table.getTableNumber())
                .capacity(4).zone("Test").status(RestaurantTable.TableStatus.RESERVED).build()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("chưa thanh toán");
    }

    @Test
    @DisplayName("Đặt bàn, duyệt hay hủy lịch hẹn không làm đổi bàn đang có khách")
    @Transactional
    void reservationDoesNotTouchATableWithAnUnpaidBill() {
        orderService.createOrder(order(dish, 1), "staff");
        ReservationRequest request = new ReservationRequest();
        request.setCustomerName("Khách mai");
        request.setCustomerPhone("0900000000");
        request.setGuestCount(2);
        request.setReservationTime(LocalDateTime.now().plusDays(1));
        request.setTableId(table.getId());

        Long id = reservationService.createReservation(request).getId();
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
        reservationService.updateReservationStatus(id, Reservation.ReservationStatus.CONFIRMED, table.getId());
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
        reservationService.updateReservationStatus(id, Reservation.ReservationStatus.CANCELLED, null);
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
    }

    @Test
    @DisplayName("Đổi bàn: cả hóa đơn đi theo khách, bàn cũ Trống, bàn mới Có khách")
    @Transactional
    void movingTakesTheWholeBill() {
        Long id = orderService.createOrder(order(dish, 1), "lan").getId();
        orderService.createOrder(order(drink, 2), "lan");
        RestaurantTable target = newTable();

        OrderDto moved = orderService.moveToTable(id, table.getId(), target.getId(), "minh");

        assertThat(moved.getId()).isEqualTo(id);
        assertThat(moved.getTableNumber()).isEqualTo(target.getTableNumber());
        assertThat(moved.getItems()).hasSize(2);
        assertThat(moved.getFinalAmount()).isEqualByComparingTo("200000");
        assertThat(orderService.getActiveOrderByTableId(target.getId()).getId()).isEqualTo(id);
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
        assertThat(tableStatus(target)).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
    }

    @Test
    @DisplayName("Máy còn mở bàn cũ gửi món thì bị từ chối kèm tên bàn mới, không sinh hóa đơn ở bàn cũ")
    @Transactional
    void sendingToABillThatLeftTheTableIsRejected() {
        Long id = orderService.createOrder(order(dish, 1), "staff").getId();
        RestaurantTable target = newTable();
        orderService.moveToTable(id, table.getId(), target.getId(), "staff");
        CreateOrderRequest late = order(drink, 1);
        late.setOpenOrderId(id);

        assertThatThrownBy(() -> orderService.createOrder(late, "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã sang " + target.getTableNumber());
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
        assertThat(orderRepository.findByTableId(table.getId())).isEmpty();
    }

    @Test
    @DisplayName("Gửi món vào hóa đơn vừa thu tiền thì bị từ chối; gửi đúng hóa đơn đang mở thì được gộp")
    @Transactional
    void sendingToAPaidBillIsRejected() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        CreateOrderRequest next = order(drink, 1);
        next.setOpenOrderId(bill.getId());
        assertThat(orderService.createOrder(next, "staff").getId()).isEqualTo(bill.getId());

        orderService.checkout(bill.getId(), pay(), "staff");
        assertThatThrownBy(() -> orderService.createOrder(next, "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("vừa thay đổi");
        assertThat(orderRepository.findOpenByTableId(table.getId())).isEmpty();
    }

    @Test
    @DisplayName("Khách tự gọi món không dò được hóa đơn của bàn khác qua openOrderId")
    @Transactional
    void guestOrderIgnoresTheShownBill() {
        Long other = orderService.createOrder(order(dish, 1), "staff").getId();
        table = newTable();
        CreateOrderRequest guest = order(drink, 1);
        guest.setOpenOrderId(other);
        assertThat(orderService.createCustomerOrder(guest).getTableNumber()).isEqualTo(table.getTableNumber());
    }

    @Test
    @DisplayName("Sơ đồ chưa cập nhật không chuyển nhầm hóa đơn đã sang bàn khác")
    @Transactional
    void staleMapCannotMoveTheBillAgain() {
        Long id = orderService.createOrder(order(dish, 1), "staff").getId();
        RestaurantTable target = newTable();
        orderService.moveToTable(id, table.getId(), target.getId(), "staff");
        Long another = newTable().getId();

        assertThatThrownBy(() -> orderService.moveToTable(id, table.getId(), another, "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("vừa chuyển sang bàn khác");
        assertThat(orderService.getActiveOrderByTableId(target.getId()).getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("Bàn cũ còn hóa đơn khác hoặc còn món đã trả tiền chưa ra thì vẫn Có khách")
    @Transactional
    void oldTableStaysTakenWhileSomethingIsLeftOnIt() {
        Long id = orderService.createOrder(order(dish, 1), "staff").getId();
        orderRepository.save(Order.builder().orderNumber("ORD-" + UUID.randomUUID()).table(table)
                .createdAt(LocalDateTime.now().minusHours(1)).build());
        orderService.moveToTable(id, table.getId(), newTable().getId(), "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);

        table = newTable();
        orderService.checkout(orderService.createOrder(order(dish, 1), "staff").getId(), pay(), "staff");
        Long second = orderService.createOrder(order(drink, 1), "staff").getId();
        orderService.moveToTable(second, table.getId(), newTable().getId(), "staff");
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.OCCUPIED);
    }

    @Test
    @DisplayName("Hai máy chuyển một hóa đơn sang hai bàn: máy chờ sau bị từ chối")
    void secondMoveOfTheSameBillIsRejected() throws Exception {
        Long bill = orderService.createOrder(order(dish, 1), "staff").getId();
        Long source = table.getId();
        Long first = newTable().getId();
        Long second = newTable().getId();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Future<OrderDto> late = new TransactionTemplate(transactionManager).execute(tx -> {
            orderService.moveToTable(bill, source, first, "a"); // not committed yet: the source table is still locked
            Future<OrderDto> waiting = pool.submit(() -> orderService.moveToTable(bill, source, second, "b"));
            assertThatThrownBy(() -> waiting.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            return waiting;
        });

        assertThatThrownBy(() -> late.get(20, TimeUnit.SECONDS)).cause()
                .isInstanceOf(BadRequestException.class).hasMessageContaining("vừa chuyển sang bàn khác");
        assertThat(orderRepository.findByTableId(first)).hasSize(1);
        assertThat(tableRepository.findById(second).orElseThrow().getStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
        pool.shutdown();
    }

    @Test
    @DisplayName("Đổi bàn lưu lại ai đổi, từ bàn nào sang bàn nào")
    @Transactional
    void movingRecordsWhoAndWhere() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "lan");
        RestaurantTable target = newTable();
        orderService.moveToTable(bill.getId(), table.getId(), target.getId(), "minh");

        List<TableAssignment> seats = assignmentRepository.findByDiningSessionId(bill.getDiningSessionId());
        assertThat(seats).hasSize(2);
        TableAssignment before = seats.stream().filter(a -> !a.isActive()).findFirst().orElseThrow();
        TableAssignment after = seats.stream().filter(TableAssignment::isActive).findFirst().orElseThrow();
        assertThat(before.getTable().getId()).isEqualTo(table.getId());
        assertThat(before.getReleaseReason()).isEqualTo("Đổi sang " + target.getTableNumber());
        assertThat(after.getTable().getId()).isEqualTo(target.getId());
        assertThat(after.getAssignedBy()).isEqualTo("minh");
    }

    @Test
    @DisplayName("Chỉ chuyển sang bàn đang trống và không có hóa đơn")
    @Transactional
    void cannotMoveToABusyOrReservedTable() {
        Long id = orderService.createOrder(order(dish, 1), "staff").getId();
        RestaurantTable busy = newTable();
        busy.setStatus(RestaurantTable.TableStatus.OCCUPIED);
        RestaurantTable reserved = newTable();
        reserved.setStatus(RestaurantTable.TableStatus.RESERVED);
        RestaurantTable unpaid = newTable();
        orderRepository.save(Order.builder().orderNumber("ORD-" + UUID.randomUUID()).table(unpaid).build());

        for (RestaurantTable target : List.of(busy, unpaid)) {
            assertThatThrownBy(() -> orderService.moveToTable(id, table.getId(), target.getId(), "staff"))
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("không còn trống");
        }
        assertThatThrownBy(() -> orderService.moveToTable(id, table.getId(), reserved.getId(), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã được đặt trước");
        assertThatThrownBy(() -> orderService.moveToTable(id, table.getId(), table.getId(), "staff"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đang ở");
        assertThat(orderService.getActiveOrderByTableId(table.getId()).getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("Không chuyển đơn đã trả, đã hủy hoặc không gắn bàn")
    @Transactional
    void cannotMoveAClosedBillOrOneWithoutATable() {
        Long paid = orderService.createOrder(order(dish, 1), "staff").getId();
        orderService.checkout(paid, pay(), "staff");
        table = newTable();
        Long cancelled = orderService.createOrder(order(dish, 1), "staff").getId();
        orderService.updateOrderStatus(cancelled, Order.OrderStatus.CANCELLED, "staff");
        Long takeaway = orderRepository.save(Order.builder().orderNumber("ORD-" + UUID.randomUUID()).build()).getId();
        Long target = newTable().getId();

        for (Long id : List.of(paid, cancelled, takeaway)) {
            assertThatThrownBy(() -> orderService.moveToTable(id, table.getId(), target, "staff")).isInstanceOf(BadRequestException.class);
        }
    }

    @Test
    @DisplayName("Đơn cũ không có phiên ăn vẫn đổi bàn được")
    @Transactional
    void billWithoutASessionCanMove() {
        table.setStatus(RestaurantTable.TableStatus.OCCUPIED);
        Long id = orderRepository.save(Order.builder().orderNumber("ORD-" + UUID.randomUUID()).table(table).build()).getId();
        RestaurantTable target = newTable();

        assertThat(orderService.moveToTable(id, table.getId(), target.getId(), "staff").getTableId()).isEqualTo(target.getId());
        assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
    }

    @Test
    @DisplayName("Thu tiền sau khi đổi bàn thì bàn mới về Trống, phiên ăn đóng")
    @Transactional
    void payingAfterMovingFreesTheNewTable() {
        OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
        RestaurantTable target = newTable();
        orderService.moveToTable(bill.getId(), table.getId(), target.getId(), "staff");
        serve(bill.getItems().get(0).getId());
        orderService.checkout(bill.getId(), pay(), "staff");

        assertThat(tableStatus(target)).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
        assertThat(assignmentRepository.findByDiningSessionId(bill.getDiningSessionId())).noneMatch(TableAssignment::isActive);
        assertThat(orderRepository.findById(bill.getId()).orElseThrow().getDiningSession().getStatus()).isEqualTo(DiningSessionStatus.CLOSED);
    }

    @Test
    @DisplayName("Hai hóa đơn cùng chuyển vào một bàn trống: chỉ một được")
    void twoBillsRacingForOneTable() throws Exception {
        for (int round = 0; round < 20; round++) {
            table = newTable();
            Long first = orderService.createOrder(order(dish, 1), "staff").getId();
            Long from = table.getId();
            table = newTable();
            Long second = orderService.createOrder(order(dish, 1), "staff").getId();
            Long target = newTable().getId();

            atTheSameTime(() -> orderService.moveToTable(first, from, target, "a"), () -> orderService.moveToTable(second, table.getId(), target, "b"));

            assertThat(orderRepository.findByTableId(target)).hasSize(1);
        }
    }

    @Test
    @DisplayName("Hai hóa đơn đổi chỗ chéo nhau không làm kẹt hệ thống")
    void crossingMovesDoNotDeadlock() throws Exception {
        for (int round = 0; round < 10; round++) {
            RestaurantTable left = table = newTable();
            Long first = orderService.createOrder(order(dish, 1), "staff").getId();
            RestaurantTable right = table = newTable();
            Long second = orderService.createOrder(order(dish, 1), "staff").getId();

            atTheSameTime(() -> orderService.moveToTable(first, left.getId(), right.getId(), "a"),
                    () -> orderService.moveToTable(second, right.getId(), left.getId(), "b"));

            assertThat(orderRepository.findByTableId(left.getId())).hasSize(1);
            assertThat(orderRepository.findByTableId(right.getId())).hasSize(1);
        }
    }

    @Test
    @DisplayName("Lệnh đang chờ khóa bàn cũ bị từ chối khi hóa đơn đã sang bàn khác")
    void requestWaitingOnTheOldTableIsRejectedAfterTheMove() throws Exception {
        Long bill = orderService.createOrder(order(dish, 1), "staff").getId();
        Long target = newTable().getId();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Future<OrderDto> payment = new TransactionTemplate(transactionManager).execute(tx -> {
            orderService.moveToTable(bill, table.getId(), target, "a"); // not committed yet: the old table is still locked
            Future<OrderDto> waiting = pool.submit(() -> orderService.checkout(bill, pay(), "b"));
            assertThatThrownBy(() -> waiting.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            return waiting;
        });

        assertThatThrownBy(() -> payment.get(20, TimeUnit.SECONDS)).cause()
                .isInstanceOf(BadRequestException.class).hasMessageContaining("vừa chuyển sang bàn khác");
        pool.shutdown();
    }

    @Test
    @DisplayName("Đổi bàn đúng lúc thu tiền: tối đa một giao dịch, trạng thái bàn khớp với hóa đơn")
    void movingWhilePaying() throws Exception {
        for (int round = 0; round < 20; round++) {
            table = newTable();
            OrderDto bill = orderService.createOrder(order(dish, 1), "staff");
            serve(bill.getItems().get(0).getId());
            RestaurantTable target = newTable();

            atTheSameTime(() -> orderService.moveToTable(bill.getId(), table.getId(), target.getId(), "a"),
                    () -> orderService.checkout(bill.getId(), pay(), "b"));

            boolean paid = orderRepository.findById(bill.getId()).orElseThrow().getStatus() == Order.OrderStatus.PAID;
            assertThat(paymentRepository.findByOrderId(bill.getId())).hasSize(paid ? 1 : 0);
            assertThat(tableStatus()).isEqualTo(RestaurantTable.TableStatus.AVAILABLE);
            assertThat(tableStatus(target)).isEqualTo(paid ? RestaurantTable.TableStatus.AVAILABLE : RestaurantTable.TableStatus.OCCUPIED);
        }
    }

    @Test
    @DisplayName("Hai khách cùng bàn gửi đơn đầu cùng lúc vẫn chung một hóa đơn")
    void twoGuestsOrderingAtOnceShareOneBill() throws Exception {
        for (int round = 0; round < 10; round++) {
            table = newTable();
            atTheSameTime(() -> orderService.createCustomerOrder(order(dish, 1)));
            List<Order> bills = orderRepository.findByTableId(table.getId());
            assertThat(bills).hasSize(1);
            assertThat(bills.get(0).getFinalAmount()).isEqualByComparingTo("200000");
        }
    }

    @Test
    @DisplayName("Hai máy thu tiền một đơn cùng lúc chỉ ghi một giao dịch")
    void twoDevicesPayingAtOnceRecordOnePayment() throws Exception {
        for (int round = 0; round < 20; round++) {
            table = newTable();
            Long bill = orderService.createOrder(order(dish, 1), "staff").getId();
            atTheSameTime(() -> orderService.checkout(bill, pay(), "staff"));
            assertThat(paymentRepository.findByOrderId(bill)).hasSize(1);
        }
    }

    private RestaurantTable newTable() {
        return tableRepository.save(RestaurantTable.builder().tableNumber("T-" + UUID.randomUUID().toString().substring(0, 12))
                .capacity(4).zone("Test").status(RestaurantTable.TableStatus.AVAILABLE).build());
    }

    private MenuItem newMenuItem(String name, String price) {
        return menuItemRepository.save(MenuItem.builder().name(name).price(new BigDecimal(price))
                .category(categoryRepository.findAll().get(0)).isAvailable(true).build());
    }

    private CreateOrderRequest order(MenuItem item, int quantity) {
        return CreateOrderRequest.builder().tableId(table.getId())
                .items(List.of(AddOrderItemRequest.builder().menuItemId(item.getId()).quantity(quantity).build())).build();
    }

    private CheckoutRequest pay() {
        return CheckoutRequest.builder().paymentMethod(Order.PaymentMethod.CASH).build();
    }

    private CancelOrderItemRequest cancel(int quantity, String reason) {
        return CancelOrderItemRequest.builder().quantity(quantity).reason(reason).build();
    }

    private void move(Long item, OrderItem.ItemStatus... steps) {
        for (OrderItem.ItemStatus step : steps) {
            orderService.updateOrderItemStatus(item, step, null, "bep");
        }
    }

    private void serve(Long item) {
        move(item, OrderItem.ItemStatus.COOKING, OrderItem.ItemStatus.READY, OrderItem.ItemStatus.SERVED);
    }

    private void assertRejected(Long item, OrderItem.ItemStatus step) {
        assertThatThrownBy(() -> move(item, step)).isInstanceOf(BadRequestException.class);
    }

    private Order.OrderStatus billStatus(OrderDto bill) {
        return orderService.getOrderById(bill.getId()).getStatus();
    }

    private OrderItemStatusHistory lastHistory(Long itemId) {
        List<OrderItemStatusHistory> all = itemHistoryRepository.findByOrderItemIdOrderByOccurredAtAsc(itemId);
        return all.get(all.size() - 1);
    }

    private RestaurantTable.TableStatus tableStatus() {
        return tableStatus(table);
    }

    private RestaurantTable.TableStatus tableStatus(RestaurantTable any) {
        return tableRepository.findById(any.getId()).orElseThrow().getStatus();
    }

    private void atTheSameTime(Callable<?> action) throws Exception {
        atTheSameTime(action, action);
    }

    /** Chạy hai việc trên hai luồng xuất phát cùng lúc; luồng bị từ chối là bình thường. */
    private void atTheSameTime(Callable<?> one, Callable<?> other) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier start = new CyclicBarrier(2);
        List<Future<Object>> results = new ArrayList<>();
        for (Callable<?> action : List.of(one, other)) {
            results.add(pool.submit(() -> { start.await(); return action.call(); }));
        }
        for (Future<Object> result : results) {
            try {
                result.get(20, TimeUnit.SECONDS);
            } catch (ExecutionException rejected) {
                assertThat(rejected.getCause()).isInstanceOf(BadRequestException.class);
            }
        }
        pool.shutdown();
    }
}
