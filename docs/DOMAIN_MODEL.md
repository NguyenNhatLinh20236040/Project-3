# Domain Model và Database

Chi tiết toàn bộ schema các bảng, ràng buộc khóa ngoại, kiểu dữ liệu và chính sách migration xem tại [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md).

## 1. Nguyên tắc

Domain model hiện tại được đối chiếu trực tiếp từ các entity trong `backend/src/main/java/com/restaurant/management/entity/` và được quản lý tuần tự qua các bản Flyway migration versioned (`V1` $\rightarrow$ `V5`).

## 2. Các thực thể cốt lõi (Current Entities)

### User
Đại diện tài khoản nội bộ và phân quyền: username, password (BCrypt), họ tên, thông tin liên hệ, Role (`ROLE_ADMIN`, `ROLE_STAFF`, `ROLE_KITCHEN`, `ROLE_CUSTOMER`) và trạng thái hoạt động.

### Category & MenuItem
- **Category**: Nhóm phân loại thực đơn. Tên không trùng (không phân biệt hoa thường). Còn món thì không xóa được, phải chuyển món sang danh mục khác trước.
- **MenuItem**: Món ăn trong thực đơn kèm giá catalog hiện hành. Khi món được gọi vào hóa đơn, đơn giá và tên món tại thời điểm đặt hàng được sao chép sang `OrderItem` dưới dạng snapshot bất biến.

### RestaurantTable & Reservation
- **RestaurantTable**: Bàn ăn gồm số hiệu bàn, sức chứa, khu vực (zone) và trạng thái (`AVAILABLE`, `OCCUPIED`, `RESERVED`).
- **Reservation**: Yêu cầu đặt bàn trước của khách hàng với thời gian hẹn, số lượng khách và bàn dự kiến gán.

### DiningSession & TableAssignment
- **DiningSession**: Quản lý phiên phục vụ thực tế của một lượt khách tại nhà hàng (`OPEN`, `CLOSING`, `CLOSED`, `CANCELLED`). Đóng vai trò là trung tâm kết nối giữa lượt khách, bàn ăn và các hóa đơn gọi món.
- **TableAssignment**: Lịch sử gán và giải phóng bàn cho phiên ăn (hỗ trợ chuyển bàn, ghép bàn mà không làm thay đổi cấu trúc đơn hàng).

### Order & OrderItem
- **Order**: Hóa đơn gọi món. Tham chiếu phiên ăn (`dining_session_id`) và duy trì `table_id` để tương thích ngược. Trạng thái gồm `PENDING`, `PREPARING`, `SERVED`, `PAID`, `CANCELLED`.
- **OrderItem**: Chi tiết món đã gọi. Lưu trữ snapshot `item_name_snapshot` và `unit_price` cố định tại thời điểm đặt; ràng buộc `quantity > 0` và `price >= 0`.

### Payment & PaymentTransaction
- **Payment**: Bản ghi thanh toán độc lập của đơn hàng với số tiền, loại tiền tệ, phương thức thanh toán và trạng thái hoàn tất.
- **PaymentTransaction**: Bản ghi từng lần giao dịch với mã `idempotency_key` duy nhất để ngăn chặn thanh toán trùng lặp.

### OrderStatusHistory & OrderItemStatusHistory
Lưu vết biến động trạng thái append-only cho Order và OrderItem (từ trạng thái nào sang trạng thái nào, ai thực hiện, thời điểm và lý do) trong cùng transaction với thay đổi nghiệp vụ.

### KitchenTicket & KitchenTicketItem
- **KitchenTicket**: Vé bếp đại diện cho lượt gửi chế biến của đơn hàng.
- **KitchenTicketItem**: Từng dòng món gửi vào bếp liên kết 1-1 với `OrderItem`, hỗ trợ quản lý hàng đợi chế biến theo thời gian (`queued_at`) và trạng thái (`QUEUED`, `COOKING`, `READY`, `CANCELLED`). Màn hình bếp hiện đọc thẳng `OrderItem`; hai bảng phiếu bếp để dành cho bài toán điều phối món.

## 3. Sơ đồ quan hệ tổng quan

```mermaid
erDiagram
    CATEGORY ||--o{ MENU_ITEM : contains
    RESTAURANT_TABLE ||--o{ RESERVATION : assigned_to
    RESTAURANT_TABLE ||--o{ TABLE_ASSIGNMENT : assigned_to
    DINING_SESSION ||--o{ TABLE_ASSIGNMENT : contains
    DINING_SESSION ||--o{ ORDER : covers
    ORDER ||--|{ ORDER_ITEM : contains
    MENU_ITEM ||--o{ ORDER_ITEM : selected_as
    ORDER ||--o{ PAYMENT : settles
    PAYMENT ||--|{ PAYMENT_TRANSACTION : records
    ORDER ||--o{ ORDER_STATUS_HISTORY : audits
    ORDER_ITEM ||--o{ ORDER_ITEM_STATUS_HISTORY : audits
    ORDER ||--o{ KITCHEN_TICKET : routes_to
    KITCHEN_TICKET ||--|{ KITCHEN_TICKET_ITEM : holds
    ORDER_ITEM ||--o| KITCHEN_TICKET_ITEM : preps
```

## 4. Quy tắc nghiệp vụ bắt buộc

- `OrderItem.price` và `OrderItem.unit_price` là giá snapshot tại thời điểm đặt, không bị ảnh hưởng khi thực đơn đổi giá.
- `quantity` phải là số nguyên dương (> 0).
- Order đã chuyển sang `PAID` hoặc `CANCELLED` bị từ chối thêm món mới.
- Mỗi bàn có một Order đang mở; gọi thêm thì món vào Order đó. Mọi thay đổi trên hóa đơn đều khóa dòng bàn trước, nên hai máy thao tác cùng lúc không tạo ra hai hóa đơn hay hai lần thanh toán.
- Món hết hàng (`is_available = false`) không gọi được.
- Nhân viên và admin hủy hoặc giảm số phần của món `QUEUED`, bắt buộc ghi lý do. Dòng `order_items` không bị xóa mà chuyển sang `CANCELLED` và không tính vào tổng tiền.
- Checkout thanh toán thành công sẽ tự động tạo `Payment`, `PaymentTransaction`, ghi nhận `OrderStatusHistory`, đóng `DiningSession` và giải phóng toàn bộ `TableAssignment` của bàn tương ứng.
- Không sử dụng Redis/Kafka làm nguồn dữ liệu chính; relational database là nguồn sự thật duy nhất (Single Source of Truth).
