# Màn hình bếp Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bếp thấy món cần nấu và cập nhật tiến độ trên một màn hình riêng; nhân viên thấy món nào đã xong để bưng.

**Architecture:** Trang `/kitchen` đọc thẳng `order_items` qua API mới `/api/kitchen`, tải lại mỗi 5 giây. Thêm trạng thái món `READY` và vai trò `ROLE_KITCHEN`. Mọi lần đổi trạng thái vẫn đi qua `OrderService` để giữ khóa bàn và lịch sử món.

**Tech Stack:** Spring Boot 3.3.5, Java 21, JPA, H2/MySQL; React 19, Vite, Tailwind 4. Không thêm gì.

**Spec:** mục "Quyết định đã chốt" bên dưới (người dùng duyệt qua 3 vòng hỏi, 2026-12-29; Q6, Q8, Q9, Q10 đổi và Q14 thêm sau khi một reviewer độc lập đánh giá, người dùng đã đồng ý).

## Quyết định đã chốt

| # | Quyết định | Căn cứ |
|---|---|---|
| Q1 | Thêm "Chờ bưng" (`READY`) giữa Đang nấu và Đã ra món | [2] |
| Q2 | Vai trò `ROLE_KITCHEN` và tài khoản mẫu `kitchen`; không vào POS, không thu tiền | [1] tr. 33 |
| Q3 | Mặc định xếp theo món, chờ lâu nhất ở trên; có nút chuyển "Theo bàn" | [2], [5] |
| Q4 | Đọc từ `order_items`; `kitchen_tickets` để dành cho thuật toán điều phối | Kỹ thuật |
| Q5 | Tải lại mỗi 5 giây | Kỹ thuật |
| Q6 | Không chặn thu tiền. POS nêu tên món chưa ra; món đã trả tiền ở lại bếp với nhãn "Đã thanh toán"; **bàn giữ "Có khách" nếu còn món chưa ra**, nhân viên bấm Trống khi khách đi | [6] có nhãn đã trả/chưa trả trên phiếu bếp; phần trạng thái bàn tự chọn, không nguồn nào nói |
| Q7 | Bếp, nhân viên, admin đều bấm được các bước tiến; lịch sử ghi người bấm | [2], [3] |
| Q8 | Cột "Chờ bưng" trên cùng trang; **bếp cũng bấm được "Đã ra món"** | [2] bếp bấm; [3] phục vụ bấm |
| Q9 | Hoàn tác một bước, có ghi lịch sử. Chờ bưng → Đang nấu: cả ba vai trò. **Đang nấu → Chờ nấu: chỉ bếp và admin**, vì món Chờ nấu hủy được khỏi hóa đơn | [5], [7] về gọi lại phiếu; phần quyền tự chọn |
| Q10 | "Trễ" khi thời gian từ lúc gọi vượt `preparationTimeMinutes` + **10 phút chờ**. Món Chờ bưng hiện "Xong N phút trước" | [5] có ngưỡng báo màu và tính được cả thời gian chế biến; mốc 10 phút tự chọn |
| Q11 | Chuyển cả dòng, chưa tách từng phần (kém [2], [4]) | Chủ động hoãn |
| Q12 | Món hủy hẳn được gạch ngang, nhãn "Đã hủy" trong 5 phút | [2], [5]; mốc 5 phút tự chọn |
| Q13 | Bếp báo hết món, có xác nhận, nêu các bàn còn đang đợi món đó | [2] |
| Q14 | Lọc theo danh mục để bếp không thấy đồ uống và ngược lại; nhớ theo máy | [1] tr. 33 tách bếp và pha chế; [2] có bộ lọc |

## Global Constraints

- Không thêm thư viện, bảng, cột, migration. Cột `role` và `status` là `VARCHAR(20)`, đủ chỗ cho giá trị mới.
- Mọi thay đổi món phải qua `lockItem` trong `OrderService`.
- Thông báo cho người dùng bằng tiếng Việt.
- Giao diện theo phong cách hiện tại (slate/amber, lucide, `rounded-xl`), không thiết kế lại.
- Nút trên màn hình bếp cao tối thiểu 44px; trạng thái luôn có chữ, không chỉ dựa vào màu.
- Làm trên nhánh `feat/man-hinh-bep` tách từ `main`. Commit ở máy, không push. Không commit `frontend/package-lock.json`. Không thêm dòng ghi công AI.
- Không sửa `docs/BAO_CAO_PROJECT_3.md` (chờ buổi demo với thầy).

## Điểm phát hiện khi đọc code

1. `GlobalExceptionHandler` bắt mọi `Exception`, nên lỗi quyền ném từ controller sẽ thành 500. Cần thêm handler trả 403.
2. API bật/tắt món hiện có là kiểu đảo trạng thái. Hai người cùng báo hết món thì món lại thành còn. Bếp dùng API mới, gửi rõ `available=true/false`.
3. Database MySQL cũ có thể còn món `QUEUED` trong đơn đã trả từ lâu. Đơn đã trả chỉ hiện ở bếp trong 3 giờ sau khi thu tiền.
4. Dữ liệu mẫu tạo món không kèm lịch sử, nên giờ gọi phải lùi về `order.createdAt`.
5. POS chỉ tải lại hóa đơn sau một thao tác, nên nhân viên không thấy món vừa nấu xong. Task 4 thêm tải lại định kỳ.
6. `ITEM_STATUS[item.status]` trên POS lỗi trắng khi gặp trạng thái lạ. POS phải biết `READY` ngay trong Task 1.
7. Không màn hình nào đổi trạng thái đơn, nên đơn đang nấu vẫn hiện "Chờ phục vụ" ở Lịch sử hóa đơn. Task 1 cho trạng thái đơn đi theo món.
8. `Order.items` là EAGER, mỗi lần bếp tải lại sẽ sinh thêm một truy vấn cho mỗi đơn. Task 2 gộp truy vấn.

## Review Focus

1. Hai người cùng bấm "Nấu xong" một món: người sau nhận lỗi rõ ràng, món không nhảy hai bước. (Task 1)
2. Đơn không gắn bàn: thẻ ghi "Mang về", không lỗi trang. (Task 2, 3)
3. Món không khai báo thời gian chế biến: vẫn hiện số phút, không báo trễ. (Task 2)
4. Bếp bấm vào món vừa bị nhân viên hủy: báo lỗi, danh sách tải lại. (Task 3)
5. Mất mạng giữa ca: giữ danh sách cũ, có cảnh báo và giờ cập nhật cuối. (Task 3)
6. POS tự tải lại khi thu ngân đang mở mã QR: số tiền trên QR không được đổi giữa chừng. (Task 4)

---

### Task 1: Trạng thái READY, hoàn tác, vai trò Bếp và trạng thái bàn

**Files:**
- Modify: `backend/src/main/java/com/restaurant/management/entity/OrderItem.java` (enum), `entity/Role.java`
- Modify: `service/OrderService.java` (`updateOrderItemStatus`, `updateOrderStatus`, `cancelOrderItem`, `addItemsToOrder`, `checkout`, `releaseTable`)
- Modify: các test cũ thu tiền khi món chưa ra: `PaymentAndHistoryTest`, `DiningSessionMigrationTest`, `TableBillingTest`
- Modify: `controller/OrderController.java`, `exception/GlobalExceptionHandler.java`, `config/SecurityConfig.java`, `config/DataInitializer.java`
- Modify: `frontend/src/pages/pos/OrderPosPage.jsx` (chỉ `ITEM_STATUS` và `handleNextStatus`)
- Test: `backend/src/test/java/com/restaurant/management/service/TableBillingTest.java`, `config/SecurityRbacTest.java`

**Interfaces:**
- Produces: `OrderItem.ItemStatus.READY` (đặt giữa `COOKING` và `SERVED`); `Role.ROLE_KITCHEN`; chữ ký `updateOrderItemStatus(Long, ItemStatus, String)` giữ nguyên.

- [x] **Step 1: Viết test trượt.** Trong `TableBillingTest`, thay `dishStatusOnlyMovesForwardOneStep` bằng:

```java
@Test
@DisplayName("Món đi từng bước, hoàn tác được một bước trước khi ra món")
@Transactional
void dishMovesOneStepAndCanStepBackBeforeServed() {
    Long item = orderService.createOrder(order(dish, 1)).getItems().get(0).getId();

    assertRejected(item, OrderItem.ItemStatus.READY);
    move(item, OrderItem.ItemStatus.COOKING);
    assertRejected(item, OrderItem.ItemStatus.COOKING); // máy thứ hai bấm trễ
    assertRejected(item, OrderItem.ItemStatus.SERVED);
    move(item, OrderItem.ItemStatus.QUEUED);
    assertThat(lastHistory(item).getReason()).isEqualTo("Hoàn tác");
    move(item, OrderItem.ItemStatus.COOKING);
    move(item, OrderItem.ItemStatus.READY);
    move(item, OrderItem.ItemStatus.COOKING);
    move(item, OrderItem.ItemStatus.READY);
    move(item, OrderItem.ItemStatus.SERVED);
    assertRejected(item, OrderItem.ItemStatus.READY);
}

@Test
@DisplayName("Đơn có món chờ bưng thì không hủy cả đơn được")
@Transactional
void billWithAReadyDishCannotBeCancelled() {
    OrderDto bill = orderService.createOrder(order(dish, 1));
    Long item = bill.getItems().get(0).getId();
    move(item, OrderItem.ItemStatus.COOKING);
    move(item, OrderItem.ItemStatus.READY);
    assertThatThrownBy(() -> orderService.updateOrderStatus(bill.getId(), Order.OrderStatus.CANCELLED))
            .isInstanceOf(BadRequestException.class);
}
```

`move` gọi `updateOrderItemStatus(item, status, "bep")`; `assertRejected` kiểm tra cùng lời gọi ném `BadRequestException`.

Thêm ba test:

| Test | Khẳng định |
|---|---|
| `payingWithFoodPendingKeepsTheTableOccupied` | thu tiền khi còn món `QUEUED`, `COOKING` hoặc `READY` → đơn `PAID`, bàn vẫn `OCCUPIED`; sau đó `updateTableStatus(AVAILABLE)` được |
| `payingAfterEverythingIsServedFreesTheTable` | mọi món `SERVED` (món đã hủy không tính) → bàn `AVAILABLE` |
| `billProgressFollowsItsDishes` | gọi món → `PENDING`; một món nấu → `PREPARING`; ra hết → `SERVED`; gọi thêm → `PREPARING`; đơn `PAID` không đổi khi món cuối ra |

Các test cũ thu tiền khi món còn chờ rồi đòi bàn `AVAILABLE` phải cho món ra hết trước khi thu. Không nới khẳng định.

- [x] **Step 2: Viết test quyền trượt.** Trong `SecurityRbacTest`, thêm `kitchenOnlyCooks()` với authority `ROLE_KITCHEN`:
  - `PATCH /api/orders/items/{id}/status?status=COOKING` với món thật đang `QUEUED` → 200
  - đi tiếp `READY`, `SERVED` → 200
  - món khác đang `COOKING`, `status=QUEUED`: bếp 200, admin 200, **nhân viên 403**
  - `POST /api/orders`, `POST /api/orders/1/checkout`, `POST /api/orders/items/1/cancel`, `PATCH /api/orders/1/status?status=SERVED`, `GET /api/reservations` → 403
  - Tạo món thật bằng `orderRepository.save` với một `OrderItem` gắn vào đơn.

- [x] **Step 3: Chạy, xác nhận trượt.** `./gradlew test --tests "*TableBillingTest" --tests "*SecurityRbacTest"`. Expected: lỗi biên dịch vì chưa có `READY`.

- [x] **Step 4: Sửa `OrderService`.**
  - Bước tiến: `QUEUED→COOKING→READY→SERVED`. Bước lùi: `COOKING→QUEUED`, `READY→COOKING`, lý do lịch sử `"Hoàn tác"`.
  - Mọi bước khác: `BadRequestException("Món vừa đổi trạng thái hoặc bước này không hợp lệ, vui lòng tải lại")`.
  - `updateOrderStatus`: thêm `READY` vào điều kiện cấm hủy đơn.
  - Trạng thái đơn chưa trả đi theo món, tính ở một hàm dùng cho đổi trạng thái món, hủy món và gọi thêm: mọi món còn lại đã ra → `SERVED`; có món đã bắt đầu → `PREPARING`; còn lại → `PENDING`. Có đổi thì ghi lịch sử đơn.
  - `releaseTable`: vẫn đóng phiên ăn, nhưng khi thu tiền mà còn món `QUEUED/COOKING/READY` thì giữ bàn `OCCUPIED`.

- [x] **Step 5: Quyền.**
  - `SecurityConfig`: tách `PATCH /api/orders/items/*/status` cho `ROLE_KITCHEN, ROLE_STAFF, ROLE_ADMIN`; `PATCH /api/orders/*/status` giữ nguyên.
  - `OrderController.updateOrderItemStatus`: tài khoản `ROLE_STAFF` mà `status == QUEUED` thì ném `AccessDeniedException("Chỉ bếp hoặc quản lý đưa món về Chờ nấu")`.
  - `GlobalExceptionHandler`: thêm handler `AccessDeniedException` trả 403 theo mẫu `ErrorResponse` sẵn có.

- [x] **Step 6: Tài khoản mẫu.** `DataInitializer`: thêm user `kitchen`, họ tên "Bếp Trưởng", `ROLE_KITCHEN`, mật khẩu mẫu giống hai tài khoản kia. Database MySQL đã có dữ liệu sẽ không tự có tài khoản này.

- [x] **Step 7: POS hiểu `READY`.** `ITEM_STATUS` ghi rõ bước kế tiếp: `QUEUED` → `COOKING` "Bắt đầu nấu"; `COOKING` → `READY` "Nấu xong"; `READY` nhãn "Chờ bưng" → `SERVED` "Đã ra món"; `SERVED` nhãn "Đã ra món". `handleNextStatus` dùng giá trị này.

- [x] **Step 8: Chạy toàn bộ `./gradlew test`, `npm run build`.** Expected: 0 failed, build được. Mở POS, đưa một món qua đủ 4 trạng thái.

- [x] **Step 9: Commit** `feat: add ready dishes, undo and a kitchen role`

---

### Task 2: API màn hình bếp (backend)

**Files:**
- Create: `dto/KitchenItemDto.java`, `service/KitchenService.java`, `controller/KitchenController.java`
- Modify: `repository/OrderItemRepository.java`, `repository/OrderItemStatusHistoryRepository.java`, `service/MenuItemService.java`, `config/SecurityConfig.java`, `resources/application.properties`
- Test: Create `backend/src/test/java/com/restaurant/management/service/KitchenServiceTest.java`; Modify `SecurityRbacTest.java`

**Interfaces:**
- Consumes: `ItemStatus.READY`, `Role.ROLE_KITCHEN` (Task 1)
- Produces:
  - `GET /api/kitchen/items` → `List<KitchenItemDto>`, cho Bếp, nhân viên, admin
  - `PATCH /api/kitchen/menu-items/{menuItemId}/availability?available=true|false` → `MenuItemDto`, cùng nhóm quyền
  - `KitchenItemDto`: `Long id, Long menuItemId, String name, String categoryName, Integer quantity, String note, ItemStatus status, Long orderId, String orderNumber, String tableNumber` (null khi không gắn bàn), `LocalDateTime sentAt, long waitingMinutes, Long readyMinutes` (chỉ có khi `READY`)`, boolean late, boolean paid, boolean available, String cancelledBy, String cancelReason`
  - `MenuItemService.setAvailability(Long id, boolean available)`

- [x] **Step 1: Viết `KitchenServiceTest`** (`@SpringBootTest`, `@Transactional`, helper tạo bàn/món như `TableBillingTest`). Mỗi ý là một test:

| Test | Khẳng định |
|---|---|
| `oldestDishComesFirst` | món gọi trước đứng trước, dù món sau thuộc bàn khác |
| `servedDishLeavesTheScreen` | món `SERVED` không có trong danh sách |
| `dishIsLateAfterPrepTimePlusQueueTime` | món 20 phút: lùi giờ gọi 31 phút → `late` true; 29 phút → false |
| `dishWithoutPrepTimeIsNeverLate` | `preparationTimeMinutes` null, chờ 90 phút → `late` false, `waitingMinutes` 90 |
| `readyDishShowsHowLongItHasWaited` | món `READY` từ 7 phút trước → `late` false, `readyMinutes` 7 |
| `paidDishStaysUntilServed` | thanh toán khi còn `QUEUED` → vẫn có, `paid` true |
| `oldPaidBillIsHidden` | `paymentTime` cách 4 giờ → không có |
| `cancelledDishShowsForFiveMinutes` | vừa hủy → có, `status` CANCELLED, đúng người và lý do; hủy cách 6 phút → không có |
| `dishWithoutHistoryUsesOrderTime` | món không có lịch sử → `sentAt` = `order.createdAt`; nếu `READY` thì `readyMinutes` null, không lỗi |
| `takeawayDishHasNoTable` | đơn không bàn → `tableNumber` null, không lỗi |
| `reportingSoldOutTwiceKeepsItSoldOut` | `setAvailability(id, false)` hai lần → `isAvailable` false |

Lùi giờ bằng cách sửa `occurredAt` của dòng lịch sử rồi lưu lại.

- [x] **Step 2: Thêm vào `SecurityRbacTest`:** `GET /api/kitchen/items` → khách 401, `ROLE_CUSTOMER` 403, Bếp và nhân viên 200.

- [x] **Step 3: Chạy, xác nhận trượt** vì chưa có lớp.

- [x] **Step 4: Truy vấn.**
  - `OrderItemRepository.findForKitchen(LocalDateTime paidAfter)`: `JOIN FETCH` đơn, `LEFT JOIN FETCH` bàn; món `QUEUED/COOKING/READY`; đơn khác `CANCELLED`; nếu đơn `PAID` thì `paymentTime >= :paidAfter`.
  - `OrderItemRepository.findCancelledSince(LocalDateTime since)`: món `CANCELLED` có dòng lịch sử `toStatus = 'CANCELLED'` từ `since`.
  - `OrderItemStatusHistoryRepository.findByOrderItemIdInOrderByOccurredAtAsc(List<Long> ids)`: lấy lịch sử một lần, không truy vấn từng món.

- [x] **Step 5: `KitchenService.getItems()`** (`@Transactional(readOnly = true)`).
  - `sentAt`: dòng lịch sử có `fromStatus` null, không có thì `order.createdAt`.
  - `readyMinutes`: tính từ dòng lịch sử `toStatus = READY` mới nhất.
  - Số phút và `late` tính ở server, để đồng hồ máy bếp sai cũng không ảnh hưởng.
  - Sắp xếp theo `sentAt`, rồi `id`.
  - Hằng số: `QUEUE_ALLOWANCE = 10 phút`, `CANCELLED_VISIBLE = 5 phút`, `PAID_VISIBLE = 3 giờ` kèm comment `shortcut:` nêu giới hạn.

- [x] **Step 6: Gộp truy vấn.** Thêm `spring.jpa.properties.hibernate.default_batch_fetch_size=50` vào `application.properties`.

- [x] **Step 7: Controller, `setAvailability`, và quyền `/api/kitchen/**`** đặt trước dòng `/api/**`.

- [x] **Step 8: Chạy toàn bộ `./gradlew test`.** Expected: 0 failed.

- [x] **Step 9: Commit** `feat: add the kitchen queue api`

---

### Task 3: Trang bếp và điều hướng theo vai trò (frontend)

**Files:**
- Create: `frontend/src/pages/kitchen/KitchenPage.jsx`, `frontend/src/api/kitchenApi.js`, `frontend/src/utils/workspaceHome.js`
- Modify: `App.jsx`, `components/auth/ProtectedRoute.jsx`, `components/Navbar.jsx`, `pages/auth/LoginPage.jsx`, `layouts/WorkspaceLayout.jsx`

**Interfaces:**
- Consumes: API của Task 1 và 2; `orderApi.updateItemStatus(itemId, status)`
- Produces: `workspaceHome(role): string` → admin `/admin/dashboard`, nhân viên `/pos/tables`, bếp `/kitchen`, còn lại `/`; `kitchenApi.getItems()`, `kitchenApi.setAvailability(menuItemId, available)`

- [x] **Step 1: Điều hướng.** Thay 4 chỗ đang tự chọn trang chủ theo vai trò bằng `workspaceHome`. Khung nội bộ nhận thêm `ROLE_KITCHEN`; các trang `/pos/*` bọc thêm lớp chỉ cho nhân viên và admin. Menu: mục "Màn Hình Bếp" cho cả ba vai trò; Bếp chỉ thấy mục này, nhãn vai trò "Nhân viên bếp". Trang đăng nhập thêm nút nhanh "Bếp".

- [x] **Step 2: Bố cục `KitchenPage`.**

```text
Màn hình bếp            [Theo món | Theo bàn]   Cập nhật 18:42:05
Hiện: [x] Món Chính  [x] Cơm & Mì  [ ] Đồ Uống  ...
CHỜ NẤU (3)          ĐANG NẤU (2)          CHỜ BƯNG (1)
┌────────────────┐   ┌────────────────┐    ┌────────────────┐
│ Bàn 03  12 phút│   │ Bàn 05  36 phút│    │ Mang về        │
│ 2× Gỏi cuốn    │   │ Trễ            │    │ 1× Mì Ý        │
│ Không hành     │   │ 1× Bò bít tết  │    │ Đã thanh toán  │
│ [Bắt đầu nấu]  │   │ [Nấu xong]     │    │ Xong 4 phút tr.│
│ Báo hết món    │   │ Hoàn tác*      │    │ [Đã ra món]    │
│                │   │                │    │ Hoàn tác       │
└────────────────┘   └────────────────┘    └────────────────┘
* chỉ bếp và admin
```

  - Theo bàn: mỗi thẻ một đơn (gộp theo `orderId`), liệt kê các món kèm trạng thái và nút của từng món; đơn có món chờ lâu nhất đứng trước.
  - Món hủy: ở cột Chờ nấu, tên gạch ngang, "Đã hủy: {lý do} ({người hủy})", không có nút.
  - Món đã hết: nhãn "Hết hàng" và nút "Mở bán lại". Báo hết phải qua hộp xác nhận nêu tên món và các bàn đang đợi món đó: "Bàn 03, Bàn 07 còn đợi món này, hãy báo phục vụ". Món đang đợi không tự hủy.
  - Lọc danh mục: lấy từ `menuApi.getCategories()`, lưu danh mục bị ẩn vào `localStorage`. Danh mục mới mặc định hiện. Đang ẩn thì luôn hiện dòng "Đang ẩn N món thuộc danh mục khác".
  - Dưới 1024px xếp một cột theo thứ tự Chờ nấu, Đang nấu, Chờ bưng.

- [x] **Step 3: Hành vi.**
  - Tải khi mở trang và mỗi 5 giây, bỏ qua khi `document.hidden`; tải ngay khi quay lại tab.
  - Khóa nút của món đang xử lý; bỏ qua lần bấm thứ hai của bấm đúp (`e.detail < 2`) vì thẻ khác có thể trượt vào đúng chỗ.
  - Bỏ kết quả tải đã gửi trước một thao tác, để thẻ không nhảy ngược.
  - Thao tác lỗi: hiện toast rồi tải lại.
  - Tải lỗi: giữ danh sách, hiện `role="alert"` "Mất kết nối, đang hiện dữ liệu lúc HH:mm:ss".
  - Trống: "Không có món nào đang chờ".

- [x] **Step 4: `npm run build` và `npm run lint`.** Expected: build được, không có cảnh báo mới.

- [x] **Step 5: Thử trên trình duyệt với backend thật.** Chụp ảnh ở 390, 768, 1024, 1366px. Kiểm tra từng ý:
  - Đăng nhập bếp vào thẳng `/kitchen`; gõ `/pos/tables` hoặc `/admin/menu` bị đưa về `/kitchen`.
  - Gọi món ở POS, món hiện ở bếp trong 5 giây. Đi hết 4 trạng thái và hoàn tác.
  - Bấm đúp chỉ gửi một request.
  - Đăng nhập nhân viên: không có nút Hoàn tác ở cột Đang nấu.
  - Ẩn Đồ Uống, tải lại trang: vẫn ẩn, có dòng báo số món đang ẩn.
  - Nhân viên hủy món khi bếp đang mở trang: bếp bấm món đó thì có lỗi, thẻ thành "Đã hủy".
  - Tắt backend: danh sách còn nguyên và có cảnh báo; bật lại thì tự hồi phục hoặc về trang đăng nhập.
  - Dùng hết được bằng bàn phím; trang không cuộn ngang.

- [x] **Step 6: Commit** `feat: add the kitchen screen`

---

### Task 4: POS tự tải lại và cảnh báo khi thu tiền

**Files:** Modify `frontend/src/pages/pos/OrderPosPage.jsx`

- [x] **Step 1: Tải lại định kỳ.** Mỗi 5 giây tải lại hóa đơn của bàn đang mở và thực đơn, để thấy món vừa xong và món vừa hết.
  - Gọi `loadActiveOrder(currentTableId, currentOrder?.id)` để giữ món chưa gửi và mức giảm giá.
  - Tạm dừng khi `document.hidden`, đang gửi hoặc thu tiền, đang mở mã QR hay hộp hủy món, và ở màn hình phiếu thanh toán.
  - Bỏ kết quả cũ về sau một thao tác. Lỗi khi tải định kỳ thì giữ nguyên màn hình, không hiện báo lỗi đỏ mỗi 5 giây.
- [x] **Step 2: Cảnh báo cạnh nút thu tiền** khi còn món `QUEUED`, `COOKING` hoặc `READY`, nêu tên và số phần: "Chưa ra: 1× Bò bít tết (đang nấu), 2× Gỏi cuốn (chờ nấu). Khách không đợi thì hủy món chờ nấu trước khi thu." Không khóa nút.
- [x] **Step 3: Phiếu sau thanh toán.** Còn món chưa ra: "Bàn vẫn giữ Có khách vì còn món chưa ra. Khi khách đi, bấm Bàn Trống ở Sơ đồ bàn." Đã ra hết: giữ câu "Bàn đã được giải phóng" như hiện nay. Hai câu này không in.
- [x] **Step 4: Thử trên trình duyệt.**
  - Bếp bấm "Nấu xong": POS đổi thành "Chờ bưng" trong 5 giây; món chưa gửi, ghi chú đang gõ và giảm giá còn nguyên.
  - Bếp báo hết món: món bị khóa trên POS trong 5 giây.
  - Mở mã QR rồi cho khách gọi thêm: số tiền trên QR không đổi, xác nhận thì bị từ chối và hiện tổng mới.
  - Trả tiền khi còn món chờ: thu được, bàn vẫn Có khách, món ở bếp có nhãn "Đã thanh toán"; bấm Trống được.
- [x] **Step 5:** Build, lint, commit `feat: refresh the POS bill and name unserved dishes before payment`

---

### Task 5: Tài liệu và kiểm tra cuối

**Files:** Modify `docs/STATE_MACHINES.md`, `ROLE_AND_ACCESS_MATRIX.md`, `BUSINESS_WORKFLOWS.md`, `DATABASE_SCHEMA.md`, `DOMAIN_MODEL.md`, `ARCHITECTURE.md`, `README.md`; bản chỉ ở máy: `KICH_BAN_DEMO_BAO_VE.md`, `SO_TAY_VAN_DAP_CODEBASE.md`

- [x] **Step 1:** Sửa trạng thái món và đơn, quyền của Bếp, luồng bếp, trạng thái bàn khi thu tiền sớm, API mới. `BUSINESS_WORKFLOWS.md` ghi kèm nguồn ở cuối plan này. Trong `KICH_BAN_DEMO_BAO_VE.md`:
  - Thêm cảnh bếp; cho món ra hết trước khi thu tiền để bàn về Trống.
  - Viết lại đoạn "Thứ nhất" ở phần kết (đang hứa KDS dùng WebSocket, có âm báo, không polling): KDS đã có, phần còn lại cho đồ án là đẩy tức thì và điều phối món.
  - Thêm câu trả lời: vì sao tải lại 5 giây thay vì WebSocket, và vì sao `kitchen_tickets` chưa dùng.
- [x] **Step 2:** Tìm lại chỗ sót: `grep -rnE "QUEUED|COOKING|chưa có màn hình" docs README.md`. Chỉ `BAO_CAO_PROJECT_3.md` được phép còn nội dung cũ.
- [x] **Step 3:** Chạy lại toàn bộ test, build, lint và một lượt demo: đặt bàn → nhận bàn → gọi món → bếp nấu → bưng → thu tiền → dashboard.
- [x] **Step 4:** Một reviewer độc lập soát cả nhánh; sửa lỗi Critical và Important, mỗi lỗi có test trượt trước.
- [x] **Step 5:** Commit `docs: describe the kitchen workflow`

## Không làm

Tách từng phần, hoàn tác món đã ra, âm báo ([2] có, để sau buổi demo), WebSocket, giao món tự động cho từng trạm bếp, vai trò thu ngân, dùng `kitchen_tickets`.

## Giới hạn đã biết

- Bàn thu tiền sớm giữ "Có khách" đến khi nhân viên bấm Trống, kể cả khi món cuối đã ra (Q6).
- Món đã trả tiền không hủy và không hoàn tiền được. Hết hàng sau khi thu thì phải xử lý ngoài hệ thống.
- Nhân viên vẫn bấm thay bếp được, chỉ có lịch sử ghi lại.
- Tài khoản mẫu `kitchen` chỉ tự có trên database mới.
- Frontend không có test tự động, chỉ kiểm tra trên trình duyệt.
- Chưa chạy trên MySQL.
- Đơn không gắn bàn không có khóa: nấu và hủy cùng lúc có thể cùng thành công. Có từ trước, hiện không màn hình nào tạo loại đơn này.
- Món đã trả tiền mà không ai bấm "Đã ra món" giữ bàn ở "Có khách" tới 3 giờ, nhân viên vẫn bấm Trống được.

## Thay đổi khi làm

- `PATCH /api/orders/items/{id}/status` nhận thêm `from` (trạng thái đang hiện), để máy hiển thị cũ không vô tình hoàn tác.
- Bàn "Có khách" không bị lịch đặt bàn đổi trạng thái, kể cả khi khách đã trả tiền.
- Trạng thái bàn khi thu hoặc hủy xét mọi món đã trả tiền chưa ra của bàn, không chỉ hóa đơn vừa đóng.
- POS khóa nút thu tiền từ lúc đổi hoặc hủy món đến khi hóa đơn mới hiện ra.

## Nguồn

1. Tổng cục Du lịch, *VTOS: Nghề Phục vụ nhà hàng*, đơn vị FBS1.4 (tr. 33), hình thức thanh toán (tr. 168): https://images.vietnamtourism.gov.vn/vn/dmdocuments/VTOS2013FoodandBeverageServiceVN.pdf
2. KiotViet, *Màn hình bếp*: https://www.kiotviet.vn/huong-dan-su-dung-kiotviet/fnb-che-bien/man-hinh-bep/
3. MISA CUKCUK, *Xem danh sách món đã chế biến xong để trả món*: https://helpv2.cukcuk.vn/vi/kb/xem_danh_sach_mon_da_che_bien_xong_de_tra_mon
4. MISA CUKCUK, *Trả món từng phần*: https://helpv2.cukcuk.com/vi/kb/dau-bep-nhan-vien-pha-che-muon-tra-mon-tung-phan-thi-lam-the-nao/
5. Oracle, *Simphony 19.2 KDS Configuration and User Guide*, trang PDF 17, 23, 35, 37: https://docs.oracle.com/cd/F32325_01/doc.192/f32331.pdf
6. Toast, *Kitchen display system overview*: https://doc.toasttab.com/doc/platformguide/platformKDSOverview.html
7. Toast, *Redisplaying tickets with recall and unfulfill*: https://doc.toasttab.com/doc/platformguide/adminRedisplayingTickets.html

Nguồn 2–7 là tài liệu của hãng phần mềm, không phải tiêu chuẩn nhà nước. Chưa có khảo sát tại nhà hàng thật.
