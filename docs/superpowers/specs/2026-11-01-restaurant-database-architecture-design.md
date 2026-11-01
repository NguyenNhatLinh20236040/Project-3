# Database Architecture Design — Restaurant Management System

> **Trạng thái:** Design proposal — chưa phải schema triển khai và chưa thay đổi source code.
>
> **Phạm vi:** Project 3 → định hướng ĐATN, cho một người phát triển trên Spring Boot modular monolith và relational database.

## 1. Mục tiêu

Thiết kế database đủ ổn định cho workflow cốt lõi:

```text
Reservation → Receive table → Dining session → Order → Kitchen → Serve → Payment → Release table
```

Database cần:

- Phản ánh đúng các khái niệm nghiệp vụ thay vì chỉ bám vào entity hiện tại.
- Bảo toàn lịch sử giá, thanh toán và thay đổi trạng thái.
- Cho phép gọi món nhiều đợt, nhiều order trong một lượt khách và mở rộng split bill/chuyển bàn về sau.
- Hỗ trợ kitchen workflow và nghiên cứu scheduling mà không bắt buộc RabbitMQ, Kafka hoặc Redis.
- Giảm số lần sửa bảng lõi khi thêm chức năng.
- Giữ mức phức tạp phù hợp với project cá nhân và modular monolith.

## 2. Không thuộc phạm vi hiện tại

Chưa thiết kế triển khai chi tiết cho:

- Multi-branch/multi-tenant.
- Delivery, routing và shipper.
- Inventory/accounting đầy đủ.
- Event sourcing.
- Microservices.
- Redis, RabbitMQ hoặc Kafka như dependency bắt buộc.
- Loyalty, subscription hoặc marketplace.

Các phần này có thể bổ sung sau bằng module và bảng riêng nếu có use case thực tế.

## 3. Các quyết định kiến trúc

### 3.1. Relational database là source of truth

Dùng relational database cho reservation, table, session, order, item và payment. Redis chỉ có thể là cache/lock trong tương lai; broker chỉ truyền event/asynchronous message nếu benchmark và use case chứng minh cần.

### 3.2. Modular monolith, không event sourcing

Các module được phân tách ở mức domain/application nhưng cùng dùng một relational database:

```text
Identity       users, roles, user_roles
Catalog        categories, menu_items, menu_item_prices
Dining         dining_areas, restaurant_tables, reservations,
               dining_sessions, table_assignments
Ordering       orders, order_items, order_item_modifiers
Kitchen        kitchen_stations, kitchen_tickets, kitchen_ticket_items
Payment        payments, payment_transactions, refunds
Audit          status_history tables, audit_logs
```

Không tạo microservice hoặc event store chỉ để chuẩn bị cho quy mô chưa được chứng minh.

### 3.3. Tách reservation, dining session và order

- `reservation`: yêu cầu đặt bàn theo thời gian.
- `dining_session`: một lượt khách thực tế sử dụng bàn.
- `order`: một giao dịch gọi món thuộc dining session.

Không gộp ba khái niệm này. Một reservation có thể không tạo session vì no-show/cancel; một session có thể có nhiều order; một order không nhất thiết phải bắt đầu từ reservation.

### 3.4. Table assignment là quan hệ có lịch sử

Không xem `orders.table_id` là nguồn duy nhất để biết bàn. `table_assignments` lưu việc bàn nào được gán cho session và thời gian gán.

Ở Project 3 có thể giới hạn business rule là một session chỉ có một bàn tại một thời điểm. Schema vẫn cho phép chuyển bàn hoặc nhiều bàn sau này mà không phải đổi cấu trúc order.

### 3.5. Giá trong order là snapshot

`order_items` phải lưu giá và thông tin hiển thị tại thời điểm thêm món:

- `unit_price`.
- `item_name_snapshot`.
- `tax_rate_snapshot` nếu có thuế áp dụng.
- `discount_amount` hoặc thông tin giảm giá đã được chốt nếu nghiệp vụ cần.

`menu_item_id` vẫn giữ để truy nguyên catalog, nhưng thay đổi menu sau này không được làm thay đổi lịch sử order/payment.

### 3.6. Payment là aggregate riêng

Không dùng một `payment_method` và `payment_time` đơn giản trên `orders` làm mô hình lâu dài. Tách:

- `payments`: ý định/số tiền thanh toán cho order.
- `payment_transactions`: từng lần thử hoặc giao dịch với provider.
- `refunds`: hoàn tiền nếu phát sinh.

Project 3 có thể chỉ triển khai một payment thành công cho một order, nhưng schema không khóa vào giả định đó.

### 3.7. Current status và history là hai lớp khác nhau

Mỗi aggregate cần có status hiện tại để query nhanh. Các thay đổi quan trọng được ghi append-only vào history:

- status cũ.
- status mới.
- actor/user thực hiện.
- thời điểm.
- lý do/ghi chú.
- request/correlation id nếu cần.

History không thay thế current state và current state không thay thế history.

## 4. Logical schema đề xuất

Tên dưới đây là tên logical; khi triển khai cần thống nhất naming convention của JPA/database, kiểu ID, timezone và migration tool.

### 4.1. Identity

#### `users`

- `id`.
- `username` hoặc `email` unique theo policy.
- `password_hash` nếu còn dùng local authentication.
- `display_name`.
- `phone` nullable.
- `status` (`ACTIVE`, `LOCKED`, `DISABLED`) nếu cần.
- `created_at`, `updated_at`.
- `deleted_at` nullable nếu chọn soft delete.

#### `roles`

- `id`.
- `code` unique: `CUSTOMER`, `STAFF`, `KITCHEN`, `CASHIER`, `ADMIN`.
- `name`.

#### `user_roles`

- `user_id`.
- `role_id`.
- unique `(user_id, role_id)`.

Việc dùng Keycloak sau này không yêu cầu thay đổi domain order/dining; chỉ cần thay hoặc bổ sung identity mapping.

### 4.2. Catalog

#### `categories`

- `id`.
- `name`.
- `description`.
- `display_order`.
- `is_active`.
- `created_at`, `updated_at`.

#### `menu_items`

- `id`.
- `category_id`.
- `code` unique trong phạm vi catalog.
- `name`.
- `description`.
- `image_url` nullable.
- `is_available`.
- `created_at`, `updated_at`.
- `deleted_at` hoặc `is_active` theo chiến lược lifecycle.

#### `menu_item_prices`

- `id`.
- `menu_item_id`.
- `amount`.
- `currency`.
- `valid_from`.
- `valid_to` nullable.
- `is_current` hoặc xác định current bằng thời gian.

Không cập nhật đè giá cũ nếu giá đó đã được dùng trong order. Có thể giữ `menu_items.current_price` ở giai đoạn đơn giản, nhưng bảng price history là thiết kế mục tiêu bền vững hơn.

### 4.3. Dining

#### `dining_areas`

- `id`.
- `name`.
- `description`.
- `is_active`.

Cho phép phân biệt trong nhà, ngoài trời, tầng, phòng riêng mà không nhét khu vực vào text của table.

#### `restaurant_tables`

- `id`.
- `area_id`.
- `table_number` hoặc `code` unique trong nhà hàng.
- `capacity`.
- `status` hiện tại: `AVAILABLE`, `OCCUPIED`, `RESERVED`.
- `is_active`.
- `version` cho optimistic locking nếu cần.

Các trạng thái `CLEANING`, `BLOCKED`, `OUT_OF_SERVICE` chỉ thêm khi khảo sát xác nhận quy trình.

#### `reservations`

- `id`.
- `reservation_code` unique public.
- `customer_user_id` nullable nếu khách không có tài khoản.
- `customer_name` snapshot.
- `customer_phone`.
- `customer_email` nullable.
- `guest_count`.
- `requested_start_at`.
- `requested_end_at` nullable hoặc suy ra từ duration policy.
- `status`: `PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`.
- `special_requests`.
- `created_at`, `updated_at`.
- `confirmed_by`, `confirmed_at` nullable.
- `cancelled_by`, `cancelled_at`, `cancellation_reason` nullable.

Reservation có thể tham chiếu table dự kiến bằng `reserved_table_id` nếu nghiệp vụ cần. Tuy nhiên assignment thực tế nên được ghi ở `table_assignments`, tránh nhầm giữa bàn được yêu cầu và bàn thực sự phục vụ.

#### `dining_sessions`

- `id`.
- `session_code` unique.
- `reservation_id` nullable.
- `guest_count`.
- `status`: đề xuất `OPEN`, `CLOSING`, `CLOSED`, `CANCELLED`.
- `started_at`.
- `closed_at` nullable.
- `opened_by` nullable.
- `closed_by` nullable.
- `note` nullable.

Một session là trung tâm của lượt phục vụ thực tế. Order nên tham chiếu session thay vì chỉ tham chiếu table.

#### `table_assignments`

- `id`.
- `dining_session_id`.
- `table_id`.
- `assigned_at`.
- `released_at` nullable.
- `assigned_by` nullable.
- `release_reason` nullable.

Ràng buộc nghiệp vụ cần có: không có hai assignment active xung đột cho cùng table; không có hai assignment active bất hợp lệ cho cùng session nếu Project 3 chưa hỗ trợ nhiều bàn.

### 4.4. Ordering

#### `orders`

- `id`.
- `order_number` unique.
- `dining_session_id` nullable nếu cho phép takeaway/public order.
- `order_type`: `DINE_IN`, `TAKEAWAY` hoặc giá trị đã chốt.
- `status`: `PENDING`, `PREPARING`, `SERVED`, `PAID`, `CANCELLED` ở phiên bản hiện tại.
- `created_by` nullable cho public/customer flow.
- `server_user_id` nullable.
- `subtotal_amount`.
- `discount_amount`.
- `tax_amount` nếu áp dụng.
- `total_amount`.
- `currency`.
- `note` nullable.
- `created_at`, `updated_at`.
- `paid_at` nullable.

`table_id` có thể giữ tạm thời trong migration tương thích, nhưng target model lấy table qua `dining_sessions → table_assignments`.

#### `order_items`

- `id`.
- `order_id`.
- `menu_item_id` nullable nếu món bị xóa khỏi catalog nhưng lịch sử phải giữ.
- `item_name_snapshot`.
- `unit_price`.
- `quantity` positive.
- `discount_amount` nullable/default zero.
- `tax_rate_snapshot` nullable.
- `status`: `QUEUED`, `COOKING`, `SERVED`; có thể bổ sung `READY`, `CANCELLED`, `REMAKE` sau khi chốt nghiệp vụ.
- `note` nullable.
- `created_at`, `updated_at`.
- `served_at` nullable.
- `cancelled_at` nullable.

Không xóa order item đã tham gia order/payment; dùng status hoặc cancellation record để bảo toàn lịch sử.

#### `order_item_modifiers` — extension

Dùng cho size, topping, độ cay, tùy chọn món.

- `id`.
- `order_item_id`.
- `modifier_group`.
- `modifier_name_snapshot`.
- `price_delta`.
- `quantity`.

Không thêm bảng này vào core nếu khảo sát chưa cần tùy chọn món.

### 4.5. Kitchen

#### `kitchen_stations` — extension có chuẩn bị trước

- `id`.
- `code` unique.
- `name`.
- `is_active`.

#### `menu_item_stations` — extension

- `menu_item_id`.
- `station_id`.
- `is_primary`.
- `display_order`.
- unique `(menu_item_id, station_id)`.

#### `kitchen_tickets` — Project 3 target nếu có Kitchen Display

- `id`.
- `ticket_number`.
- `order_id`.
- `status`: `OPEN`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.
- `created_at`.
- `started_at`, `completed_at` nullable.

#### `kitchen_ticket_items`

- `id`.
- `kitchen_ticket_id`.
- `order_item_id`.
- `station_id` nullable ban đầu.
- `status`.
- `queued_at`, `started_at`, `ready_at` nullable.
- `priority_score` nullable nếu có scheduler.
- `scheduler_version` nullable để biết thuật toán/phiên bản đề xuất.

Thuật toán scheduling chỉ nên đề xuất thứ tự hoặc score; trạng thái nghiệp vụ vẫn do workflow và actor cập nhật.

### 4.6. Payment

#### `payments`

- `id`.
- `order_id`.
- `amount`.
- `currency`.
- `status`: `PENDING`, `SUCCEEDED`, `FAILED`, `CANCELLED`, `REFUNDED`.
- `method`: `CASH`, `CARD`, `BANK_TRANSFER_QR` hoặc code mở rộng.
- `created_at`, `completed_at`.
- `created_by`.

#### `payment_transactions`

- `id`.
- `payment_id`.
- `provider` nullable.
- `provider_transaction_id` nullable.
- `idempotency_key` unique nếu có integration.
- `amount`.
- `status`.
- `request_payload_ref`/metadata hạn chế lưu dữ liệu nhạy cảm.
- `created_at`, `updated_at`.

#### `refunds` — extension

- `id`.
- `payment_id`.
- `amount`.
- `reason`.
- `status`.
- `created_by`.
- `created_at`, `completed_at`.

### 4.7. Audit và history

Có thể dùng bảng history riêng cho type safety, hoặc một bảng polymorphic có `aggregate_type`. Đề xuất giai đoạn đầu dùng bảng riêng cho các state machine quan trọng:

#### `order_status_history`

- `id`.
- `order_id`.
- `from_status` nullable.
- `to_status`.
- `actor_user_id` nullable.
- `occurred_at`.
- `reason` nullable.
- `request_id` nullable.

#### `order_item_status_history`

Cấu trúc tương tự, tham chiếu `order_item_id`.

#### `reservation_status_history`

Cấu trúc tương tự, tham chiếu `reservation_id`.

#### `audit_logs`

- `id`.
- `actor_user_id` nullable.
- `action`.
- `resource_type`.
- `resource_id`.
- `before_data`/`after_data` hoặc metadata dạng JSON có kiểm soát.
- `occurred_at`.
- `ip_address`/client metadata nếu cần và phù hợp.

Không dùng audit log để thay thế foreign key hoặc dữ liệu nghiệp vụ chính.

## 5. Quan hệ chính

```text
User ──< UserRole >── Role
Category ──< MenuItem ──< MenuItemPrice
DiningArea ──< RestaurantTable
Reservation ──0..1── DiningSession
DiningSession ──< TableAssignment >── RestaurantTable
DiningSession ──< Order ──< OrderItem >── MenuItem
Order ──< Payment ──< PaymentTransaction
Order ──< OrderStatusHistory
OrderItem ──< OrderItemStatusHistory
Order ──< KitchenTicket ──< KitchenTicketItem >── OrderItem
MenuItem >──< KitchenStation
```

## 6. Ràng buộc và invariant quan trọng

### Dữ liệu

- Số lượng món > 0.
- Giá tiền không âm và dùng `DECIMAL`, không dùng floating point.
- Currency có default rõ ràng.
- Mã public của reservation/order/session unique.
- Không để foreign key quan trọng tùy ý nullable nếu workflow yêu cầu bắt buộc.

### Order

- Không thêm item vào order `PAID` hoặc `CANCELLED`.
- Không thanh toán order đã `PAID` nếu không có idempotency/adjustment flow.
- Tổng tiền do server tính từ snapshot; client không được là nguồn tin cậy.
- Order item lịch sử không bị thay đổi khi menu đổi giá/tên.

### Table/session

- Không assign một bàn active cho hai session xung đột.
- Không release bàn nếu vẫn còn session/order active theo policy.
- Một reservation bị cancel không tự động được xem là completed.
- Chuyển bàn phải tạo assignment history, không ghi đè mất lịch sử.

### State transition

- Backend kiểm tra transition hợp lệ và quyền actor.
- Current status và history phải được cập nhật trong cùng transaction.
- Dùng optimistic locking hoặc cơ chế tương đương cho thao tác nhận bàn/thanh toán để tránh double action.

## 7. Chiến lược triển khai theo giai đoạn

### Phase 1 — Củng cố core

Triển khai:

```text
users, roles, user_roles
categories, menu_items
restaurant_tables, reservations
orders, order_items
```

Bổ sung snapshot price, validation, foreign key, unique/index và transition guard.

### Phase 2 — Tách dining/session và payment/history

Thêm:

```text
dining_areas, dining_sessions, table_assignments
payments, payment_transactions
reservation/order/order_item status history
audit_logs nếu cần cho Project 3
```

Có migration tương thích từ `orders.table_id` hiện tại sang session/assignment.

### Phase 3 — Kitchen workflow

Thêm Kitchen Display với `kitchen_tickets` và `kitchen_ticket_items` nếu workflow đã được khảo sát và UI/API được chốt.

### Phase 4 — Thesis extension

Chỉ khi có dữ liệu và câu hỏi nghiên cứu:

- kitchen stations.
- scheduler metadata/experiments.
- modifiers.
- refunds.
- inventory hoặc notification.
- Redis/broker với benchmark riêng.

## 8. Index và hiệu năng ban đầu

Chưa tối ưu sớm bằng cache. Cần index cho các truy vấn chính:

- `reservations(status, requested_start_at)`.
- `restaurant_tables(status, area_id)`.
- `table_assignments(table_id, released_at)`.
- `orders(order_number)` unique.
- `orders(dining_session_id, status)`.
- `order_items(order_id, status)`.
- `payments(order_id, status)`.
- history theo `(aggregate_id, occurred_at)`.
- kitchen queue theo `(status, queued_at)` nếu có kitchen ticket.

Index cuối cùng phải dựa trên query thực tế và execution plan, không tạo tất cả index dự đoán.

## 9. Các điểm cần xác nhận bằng khảo sát

- Nhà hàng có cho khách gọi trực tiếp hay mọi order đi qua staff?
- Một lượt khách có thể có nhiều order hay chỉ một order?
- Có tách bàn, ghép bàn hoặc chuyển bàn không?
- Có split bill hoặc thanh toán nhiều phương thức không?
- Reservation có đặt cọc không?
- Chính sách no-show và grace period là gì?
- Bếp có nhiều station không?
- Món có thể làm song song hay có dependency giữa các món không?
- Có modifier/topping/size không?
- Giá có thay đổi theo thời gian, khu vực hoặc giờ không?
- Có cần giữ dữ liệu khách không có tài khoản lâu dài không?
- Quyền của Staff, Cashier và Manager có tách thật trong vận hành không?

## 10. Kết luận thiết kế

Chọn relational modular schema với ba lớp quan trọng:

1. **Core entities:** reservation, dining session, table assignment, order, order item.
2. **Financial/history boundaries:** payment transaction, price snapshot, status history, audit.
3. **Optional extensions:** kitchen station/ticket, modifiers, refunds, inventory, asynchronous infrastructure.

Thiết kế này không cố hoàn thiện mọi tính năng tương lai ngay bây giờ. Nó đặt đúng các ranh giới khiến những mở rộng phổ biến trở thành việc thêm module/bảng mới thay vì sửa lại toàn bộ `orders`, `restaurant_tables` và `order_items`.

## 11. Quyết định cần được phê duyệt trước implementation

1. Dùng `dining_sessions` làm trung tâm của lượt phục vụ.
2. Dùng `table_assignments` thay cho việc phụ thuộc lâu dài vào `orders.table_id`.
3. Dùng price snapshot trong `order_items`.
4. Tách payment/payment transaction khỏi `orders`.
5. Ghi status history trong cùng transaction với current status.
6. Triển khai theo phase, không tạo toàn bộ extension schema ngay từ đầu.
7. Dùng relational database làm source of truth; Redis/broker chỉ là extension có điều kiện.
