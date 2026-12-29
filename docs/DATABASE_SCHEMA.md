# Database Schema & Migration Guide

Tài liệu này mô tả chi tiết kiến trúc cơ sở dữ liệu quan hệ, các bảng, ràng buộc toàn vẹn, chính sách migration và hướng dẫn vận hành cho Hệ thống Quản lý Nhà hàng (Project 3 IT3940 HUST).

---

## 1. Nguyên tắc thiết kế cốt lõi

1. **Relational Database là Single Source of Truth**:
   - Mọi thực thể nghiệp vụ cốt lõi (`User`, `RestaurantTable`, `Reservation`, `DiningSession`, `Order`, `Payment`, `KitchenTicket`) đều được lưu trữ và đảm bảo tính nhất quán (ACID) qua hệ quản trị cơ sở dữ liệu quan hệ.
   - Không sử dụng Redis/Kafka/RabbitMQ làm nơi lưu trữ nguồn.
2. **Quản lý Schema bằng Flyway Migration Versioned**:
   - Tuyệt đối không dùng Hibernate `ddl-auto=create-drop` hoặc `update` cho môi trường production/deployment.
   - Schema được khởi tạo từ database rỗng hoàn toàn bằng các file migration tuần tự `V1` $\rightarrow$ `V5`.
   - Hibernate luôn hoạt động ở chế độ `ddl-auto=validate` để kiểm định tính tương thích giữa Java Entity và schema thực tế.
3. **Mô hình Expand/Contract & Tương thích ngược**:
   - Khi chuyển đổi từ quan hệ cũ `orders.table_id` sang `dining_sessions` và `table_assignments`, hệ thống giữ cả hai cột trong giai đoạn chuyển tiếp.
   - Dữ liệu lịch sử được tự động backfill mà không làm mất liên kết bàn.
4. **Bảo toàn Snapshot bất biến**:
   - `order_items` lưu trữ `item_name_snapshot` và `unit_price` cố định tại thời điểm đặt hàng. Lịch sử hóa đơn không bao giờ bị thay đổi khi thực đơn đổi giá hoặc đổi tên.
5. **Tách biệt Payment và Lịch sử Audit**:
   - Giao dịch thanh toán được tách thành bảng `payments` và `payment_transactions` độc lập khỏi trạng thái đơn hàng.
   - Lịch sử thay đổi trạng thái của `Order` và `OrderItem` được ghi theo mô hình append-only (`order_status_history`, `order_item_status_history`) trong cùng transaction với thay đổi trạng thái.

---

## 2. Sơ đồ thực thể quan hệ (ERD)

```mermaid
erDiagram
    users {
        bigint id PK
        varchar username UK
        varchar password
        varchar full_name
        varchar phone
        varchar email
        varchar role
        boolean active
        timestamp created_at
    }

    categories {
        bigint id PK
        varchar name
        varchar description
        varchar icon
    }

    menu_items {
        bigint id PK
        varchar name
        varchar description
        decimal price
        varchar image_url
        bigint category_id FK
        boolean is_available
        boolean is_spicy
        boolean is_vegetarian
        int preparation_time_minutes
    }

    restaurant_tables {
        bigint id PK
        varchar table_number UK
        int capacity
        varchar zone
        varchar status
        varchar notes
    }

    reservations {
        bigint id PK
        varchar customer_name
        varchar customer_phone
        varchar customer_email
        int guest_count
        timestamp reservation_time
        bigint table_id FK
        varchar status
        varchar special_requests
        timestamp created_at
    }

    dining_sessions {
        bigint id PK
        varchar session_code UK
        bigint reservation_id FK
        int guest_count
        varchar status
        timestamp started_at
        timestamp closed_at
        varchar opened_by
        varchar closed_by
        varchar note
    }

    table_assignments {
        bigint id PK
        bigint dining_session_id FK
        bigint table_id FK
        timestamp assigned_at
        timestamp released_at
        varchar assigned_by
        varchar release_reason
    }

    orders {
        bigint id PK
        varchar order_number UK
        bigint table_id FK
        bigint dining_session_id FK
        varchar order_type
        varchar status
        decimal total_amount
        int discount_percent
        decimal final_amount
        varchar payment_method
        timestamp payment_time
        timestamp created_at
        varchar note
        varchar server_name
    }

    order_items {
        bigint id PK
        bigint order_id FK
        bigint menu_item_id FK
        varchar item_name_snapshot
        int quantity
        decimal price
        decimal unit_price
        varchar note
        varchar status
    }

    payments {
        bigint id PK
        bigint order_id FK
        decimal amount
        varchar currency
        varchar status
        varchar method
        timestamp created_at
        timestamp completed_at
        varchar created_by
        varchar note
    }

    payment_transactions {
        bigint id PK
        bigint payment_id FK
        varchar provider
        varchar provider_transaction_id
        varchar idempotency_key UK
        decimal amount
        varchar status
        varchar metadata
        timestamp created_at
        timestamp updated_at
    }

    order_status_history {
        bigint id PK
        bigint order_id FK
        varchar from_status
        varchar to_status
        varchar actor
        timestamp occurred_at
        varchar reason
    }

    order_item_status_history {
        bigint id PK
        bigint order_item_id FK
        varchar from_status
        varchar to_status
        varchar actor
        timestamp occurred_at
        varchar reason
    }

    kitchen_tickets {
        bigint id PK
        varchar ticket_number UK
        bigint order_id FK
        varchar status
        timestamp created_at
        timestamp started_at
        timestamp completed_at
        varchar note
    }

    kitchen_ticket_items {
        bigint id PK
        bigint kitchen_ticket_id FK
        bigint order_item_id UK
        bigint station_id
        varchar status
        timestamp queued_at
        timestamp started_at
        timestamp ready_at
        int priority_score
        varchar scheduler_version
    }

    categories ||--o{ menu_items : categorizes
    restaurant_tables ||--o{ reservations : requested_for
    restaurant_tables ||--o{ table_assignments : assigned_to
    dining_sessions ||--o{ table_assignments : contains
    dining_sessions ||--o{ orders : covers
    restaurant_tables ||--o{ orders : legacy_serves
    reservations ||--o| dining_sessions : converts_to
    orders ||--|{ order_items : contains
    menu_items ||--o{ order_items : references
    orders ||--o{ payments : settles
    payments ||--|{ payment_transactions : records
    orders ||--o{ order_status_history : audits
    order_items ||--o{ order_item_status_history : audits
    orders ||--o{ kitchen_tickets : routes_to
    kitchen_tickets ||--|{ kitchen_ticket_items : holds
    order_items ||--o| kitchen_ticket_items : preps
```

---

## 3. Danh sách bảng và chi tiết Schema

### 3.1. Bảng `users`
Tài khoản người dùng và phân quyền hệ thống.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã định danh người dùng |
| `username` | VARCHAR(50) | NOT NULL, UNIQUE | Tên đăng nhập |
| `password` | VARCHAR(255) | NOT NULL | Mật khẩu băm (BCrypt) |
| `full_name` | VARCHAR(100) | NOT NULL | Họ và tên |
| `phone` | VARCHAR(20) | NULL | Số điện thoại |
| `email` | VARCHAR(100) | NULL | Địa chỉ email |
| `role` | VARCHAR(20) | NOT NULL | ROLE_ADMIN, ROLE_STAFF, ROLE_KITCHEN, ROLE_CUSTOMER |
| `active` | BOOLEAN | NOT NULL, DEFAULT TRUE | Trạng thái kích hoạt |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Ngày tạo |

### 3.2. Bảng `categories`
Danh mục phân loại món ăn.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã danh mục |
| `name` | VARCHAR(100) | NOT NULL | Tên danh mục món ăn |
| `description` | VARCHAR(255) | NULL | Mô tả chi tiết |
| `icon` | VARCHAR(50) | NULL | Tên icon biểu thị |

### 3.3. Bảng `menu_items`
Thực đơn món ăn và đơn giá hiện tại.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã món |
| `name` | VARCHAR(150) | NOT NULL | Tên món ăn |
| `description` | VARCHAR(1000) | NULL | Mô tả nguyên liệu, chế biến |
| `price` | DECIMAL(12, 2) | NOT NULL | Giá catalog hiện hành (VND) |
| `image_url` | VARCHAR(500) | NULL | Link ảnh minh họa |
| `category_id` | BIGINT | NOT NULL, FK `categories(id)` | Thuộc danh mục |
| `is_available` | BOOLEAN | NOT NULL, DEFAULT TRUE | Còn phục vụ hay hết |
| `is_spicy` | BOOLEAN | DEFAULT FALSE | Món cay |
| `is_vegetarian`| BOOLEAN | DEFAULT FALSE | Món chay |
| `preparation_time_minutes` | INT | DEFAULT 15 | Thời gian chế biến ước tính (phút) |

### 3.4. Bảng `restaurant_tables`
Bàn ăn tại các khu vực của nhà hàng.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã bàn |
| `table_number` | VARCHAR(20) | NOT NULL, UNIQUE | Tên/số hiệu bàn |
| `capacity` | INT | NOT NULL | Sức chứa tối đa (người) |
| `zone` | VARCHAR(50) | NOT NULL | Khu vực bàn (Tầng 1, Sân Vườn, VIP) |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'AVAILABLE' | AVAILABLE, OCCUPIED, RESERVED |
| `notes` | VARCHAR(255) | NULL | Ghi chú vị trí bàn |

### 3.5. Bảng `reservations`
Thông tin đặt bàn trước của khách hàng.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã yêu cầu đặt bàn |
| `customer_name` | VARCHAR(100) | NOT NULL | Tên khách |
| `customer_phone` | VARCHAR(20) | NOT NULL | Số điện thoại liên hệ |
| `customer_email` | VARCHAR(100) | NULL | Email |
| `guest_count` | INT | NOT NULL | Số lượng khách dự kiến |
| `reservation_time` | TIMESTAMP | NOT NULL | Thời gian khách đến |
| `table_id` | BIGINT | NULL, FK `restaurant_tables(id)` | Bàn dự kiến gán |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'PENDING' | PENDING, CONFIRMED, COMPLETED, CANCELLED |
| `special_requests` | VARCHAR(500) | NULL | Yêu cầu đặc biệt |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Thời điểm tạo |

### 3.6. Bảng `dining_sessions`
Phiên phục vụ thực tế của một lượt khách tại nhà hàng.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã phiên phục vụ |
| `session_code` | VARCHAR(50) | NOT NULL, UNIQUE | Mã phiên hiển thị (`SES-YYYYMMDD-XXXXXX`) |
| `reservation_id` | BIGINT | NULL, FK `reservations(id)` | Phiên mở từ đặt bàn trước (nếu có) |
| `guest_count` | INT | NOT NULL, DEFAULT 1 | Số khách thực tế |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'OPEN' | OPEN, CLOSING, CLOSED, CANCELLED |
| `started_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Thời điểm mở phiên |
| `closed_at` | TIMESTAMP | NULL | Thời điểm kết thúc phiên |
| `opened_by` | VARCHAR(50) | NULL | Nhân viên tiếp nhận |
| `closed_by` | VARCHAR(50) | NULL | Nhân viên chốt phiên |
| `note` | VARCHAR(500) | NULL | Ghi chú phiên phục vụ |

### 3.7. Bảng `table_assignments`
Lịch sử gán và giải phóng bàn của các phiên phục vụ (hỗ trợ chuyển bàn/ghép bàn).

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã lượt gán bàn |
| `dining_session_id` | BIGINT | NOT NULL, FK `dining_sessions(id)` | Thuộc phiên phục vụ |
| `table_id` | BIGINT | NOT NULL, FK `restaurant_tables(id)` | Bàn được gán |
| `assigned_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Thời điểm ngồi bàn |
| `released_at` | TIMESTAMP | NULL | Thời điểm rời bàn (NULL = đang ngồi) |
| `assigned_by` | VARCHAR(50) | NULL | Người thực hiện gán |
| `release_reason` | VARCHAR(255) | NULL | Lý do rời (Thanh toán, Chuyển bàn) |

### 3.8. Bảng `orders`
Hóa đơn / Đơn đặt món.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã đơn hàng |
| `order_number` | VARCHAR(50) | NOT NULL, UNIQUE | Mã đơn hiển thị (`ORD-YYYYMMDD-XXXXXX`) |
| `table_id` | BIGINT | NULL, FK `restaurant_tables(id)` | Bàn (cột legacy tương thích ngược) |
| `dining_session_id` | BIGINT | NULL, FK `dining_sessions(id)` | Phiên phục vụ liên kết |
| `order_type` | VARCHAR(20) | NOT NULL, DEFAULT 'DINE_IN' | DINE_IN, TAKEAWAY |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'PENDING' | PENDING, PREPARING, SERVED, PAID, CANCELLED |
| `total_amount` | DECIMAL(12, 2) | NOT NULL, DEFAULT 0.00 | Tổng tiền món chưa giảm |
| `discount_percent` | INT | NOT NULL, DEFAULT 0 | Tỷ lệ chiết khấu (%) |
| `final_amount` | DECIMAL(12, 2) | NOT NULL, DEFAULT 0.00 | Số tiền thanh toán cuối cùng |
| `payment_method` | VARCHAR(30) | NULL | Phương thức (cột legacy) |
| `payment_time` | TIMESTAMP | NULL | Thời điểm thanh toán (cột legacy) |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Thời gian tạo đơn |
| `note` | VARCHAR(500) | NULL | Ghi chú đơn |
| `server_name` | VARCHAR(100) | NULL | Nhân viên phục vụ phụ trách |

### 3.9. Bảng `order_items`
Chi tiết từng món trong đơn kèm giá và tên snapshot bất biến.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, AUTO_INCREMENT | Mã chi tiết món |
| `order_id` | BIGINT | NOT NULL, FK `orders(id)` | Thuộc đơn hàng |
| `menu_item_id` | BIGINT | NULL, FK `menu_items(id)` | Trỏ catalog (NULL nếu món bị xóa) |
| `item_name_snapshot` | VARCHAR(150) | NULL | **Tên món snapshot** tại lúc đặt |
| `quantity` | INT | NOT NULL, DEFAULT 1, CHECK > 0 | Số lượng |
| `price` | DECIMAL(12, 2) | NOT NULL, CHECK >= 0 | Đơn giá ghi nhận |
| `unit_price` | DECIMAL(12, 2) | NULL | **Đơn giá snapshot** chuẩn |
| `note` | VARCHAR(255) | NULL | Yêu cầu riêng cho món |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT 'QUEUED' | QUEUED, COOKING, READY, SERVED, CANCELLED |

### 3.10. Bảng `payments` & `payment_transactions`
Quản lý thanh toán độc lập và chi tiết giao dịch.

- **`payments`**: `id`, `order_id` (FK), `amount` (DECIMAL 12,2), `currency`, `status` (`SUCCEEDED`, `FAILED`, `CANCELLED`), `method` (`CASH`, `BANK_TRANSFER_QR`, `CARD`), `created_at`, `completed_at`, `created_by`, `note`.
- **`payment_transactions`**: `id`, `payment_id` (FK), `provider`, `provider_transaction_id`, `idempotency_key` (UNIQUE, giá trị `IDEMP-{orderId}` nên mỗi đơn chỉ có một giao dịch), `amount`, `status`, `metadata`, `created_at`, `updated_at`.

### 3.11. Bảng `order_status_history` & `order_item_status_history`
Lưu vết chuyển đổi trạng thái append-only cho mục đích audit và đo lường SLA phục vụ.

- **`order_status_history`**: `id`, `order_id` (FK), `from_status`, `to_status`, `actor`, `occurred_at`, `reason`.
- **`order_item_status_history`**: `id`, `order_item_id` (FK), `from_status`, `to_status`, `actor`, `occurred_at`, `reason`.

### 3.12. Bảng `kitchen_tickets` & `kitchen_ticket_items`
Dành cho bài toán điều phối món trong bếp. Màn hình bếp hiện đọc thẳng `order_items` và `order_item_status_history`, chưa ghi vào hai bảng này.

- **`kitchen_tickets`**: `id`, `ticket_number` (UNIQUE), `order_id` (FK), `status` (`OPEN`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`), `created_at`, `started_at`, `completed_at`, `note`.
- **`kitchen_ticket_items`**: `id`, `kitchen_ticket_id` (FK), `order_item_id` (UNIQUE FK), `station_id` (NULLable), `status` (`QUEUED`, `COOKING`, `READY`, `CANCELLED`), `queued_at`, `started_at`, `ready_at`, `priority_score`, `scheduler_version`.

---

## 4. Danh sách các bản Migration Flyway

Tất cả migration được đặt tại `backend/src/main/resources/db/migration/`:

1. [`V1__baseline_core_schema.sql`](file:///d:/HaiAnh-HUST/Code/Project-3/backend/src/main/resources/db/migration/V1__baseline_core_schema.sql): Khởi tạo 7 bảng nghiệp vụ nền tảng (`users`, `categories`, `menu_items`, `restaurant_tables`, `reservations`, `orders`, `order_items`) kèm Primary Key, Foreign Key, Unique Constraints và Indexes.
2. [`V2__order_item_snapshots_and_constraints.sql`](file:///d:/HaiAnh-HUST/Code/Project-3/backend/src/main/resources/db/migration/V2__order_item_snapshots_and_constraints.sql): Bổ sung `item_name_snapshot`, `unit_price`, ràng buộc kiểm tra số lượng `CHECK (quantity > 0)` và backfill dữ liệu cũ.
3. [`V3__add_dining_sessions_and_table_assignments.sql`](file:///d:/HaiAnh-HUST/Code/Project-3/backend/src/main/resources/db/migration/V3__add_dining_sessions_and_table_assignments.sql): Tạo bảng `dining_sessions`, `table_assignments`, mở rộng cột `orders.dining_session_id` và backfill phiên ăn cho dữ liệu đơn hàng cũ.
4. [`V4__add_payments_and_status_history.sql`](file:///d:/HaiAnh-HUST/Code/Project-3/backend/src/main/resources/db/migration/V4__add_payments_and_status_history.sql): Tách bảng thanh toán độc lập `payments`, `payment_transactions` và 2 bảng lịch sử trạng thái `order_status_history`, `order_item_status_history`.
5. [`V5__add_kitchen_ticket_schema.sql`](file:///d:/HaiAnh-HUST/Code/Project-3/backend/src/main/resources/db/migration/V5__add_kitchen_ticket_schema.sql): Bổ sung schema hiển thị bếp quan hệ `kitchen_tickets`, `kitchen_ticket_items` và chỉ mục hàng đợi.

---

## 5. Hướng dẫn vận hành & Thêm mới Migration

### 5.1. Khởi chạy ứng dụng với Profile Cơ sở dữ liệu

- **Mặc định (H2 In-Memory / Test)**:
  ```bash
  cd backend
  ./gradlew bootRun
  ```
  Flyway sẽ tự động chạy toàn bộ migration từ V1 đến V5 trên database H2, khởi tạo schema chuẩn và Hibernate validate schema.
  Console H2 khả dụng tại: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:restaurantdb`).

- **Môi trường MySQL (Deployment / Production)**:
  Đảm bảo dịch vụ MySQL đang chạy trên port `3306` (database `restaurant_db`), sau đó chạy:
  ```bash
  cd backend
  ./gradlew bootRun --args='--spring.profiles.active=mysql'
  ```

### 5.2. Quy tắc thêm Migration mới

Khi cần thay đổi cấu trúc bảng hoặc thêm bảng mới:
1. Đặt tên file theo cú pháp: `V<next_number>__<short_description>.sql` (lưu ý có **2 dấu gạch dưới** sau version).
2. Viết câu lệnh DDL tương thích kép với cả H2 và MySQL (sử dụng ANSI SQL chuẩn: `BIGINT`, `TIMESTAMP`, `DECIMAL(12, 2)`, `VARCHAR(n)`, `CONSTRAINT`).
3. Luôn viết migration theo hướng **Expand/Contract** (thêm cột mới nullable trước, backfill dữ liệu, chuyển ứng dụng sang dùng trường mới, sau cùng mới lập migration drop trường cũ).
4. Không sửa đổi nội dung các file migration đã commit (`V1` $\rightarrow$ `V5`).

### 5.3. Sao lưu và Phục hồi tối thiểu (MySQL)

- **Sao lưu (Backup)**:
  ```bash
  mysqldump -u root -p restaurant_db > restaurant_db_backup_$(date +%Y%m%d).sql
  ```
- **Phục hồi (Restore)**:
  ```bash
  mysql -u root -p restaurant_db < restaurant_db_backup_20261102.sql
  ```

