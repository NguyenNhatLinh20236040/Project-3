# Architecture và định hướng công nghệ

## 1. Kiến trúc hiện tại

```mermaid
flowchart LR
    React[ReactJS/Vite] --> API[REST API]
    API --> C[Spring Controllers]
    C --> S[Spring Services]
    S --> R[Spring Data Repositories]
    R --> JPA[JPA/Hibernate]
    JPA --> DB[(H2 mặc định / MySQL config)]
```

Repository hiện tại có backend Spring Boot theo layered architecture và frontend React/Vite. Các module chính xoay quanh auth, menu/category, table, reservation, order và statistics.

## 2. Kiến trúc mục tiêu cho Project 3

Giữ **modular monolith** thay vì bắt buộc tách microservice:

```text
React Customer / POS / Admin / Kitchen
                  ↓
       Spring Boot REST Backend
       ├── Auth & authorization
       ├── Menu/Category
       ├── Reservation/Table
       ├── Order/Payment
       ├── Kitchen workflow
       └── Statistics/Audit target
                  ↓
             Relational DB
```

Lý do: một người có thể phát triển, debug, test và bảo vệ modular monolith tốt hơn nhiều service rời. Ranh giới module vẫn cần rõ để sau này có thể tách nếu benchmark và nghiệp vụ chứng minh cần.

## 3. Công nghệ theo trạng thái

| Thành phần | Hiện tại | Định hướng |
|---|---|---|
| Backend | Spring Boot 3.3.5, Java 21 | Công nghệ trọng tâm cần làm chủ |
| Frontend | ReactJS/Vite/JavaScript | Giữ nguyên, không cần Next.js |
| Persistence | Flyway (V1–V5), JPA/Hibernate (validate), H2 test/local, MySQL deployment | Relational DB là Single Source of Truth; chi tiết xem [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) |
| Auth | JWT/password code hiện có | Tìm hiểu Keycloak; tích hợp khi phạm vi và thời gian cho phép |
| Cache | Chưa có Redis | Chỉ nghiên cứu/thêm khi có hot path hoặc benchmark cần |
| Messaging | Chưa có broker | Tìm hiểu RabbitMQ/Kafka; chưa chọn, chưa bắt buộc |

## 4. Keycloak

Keycloak là hướng tận dụng nền tảng có sẵn cho authentication và role management. Trước khi tích hợp cần chốt:

- Realm, client và role mapping.
- Backend nhận và kiểm tra JWT từ Keycloak.
- Mapping role sang use case.
- Cách giữ flow public cho Customer.
- Cách migrate tài khoản demo hiện tại.

**Không được mô tả Keycloak là đã tích hợp nếu repository chưa có cấu hình và test tương ứng.**

## 5. Redis và message broker — nghiên cứu sau

Redis, RabbitMQ và Kafka không thuộc kiến trúc bắt buộc của Project 3.

Chỉ đưa Redis vào khi có nhu cầu cụ thể như cache menu/trạng thái bàn, distributed lock hoặc số liệu dashboard và có cách đo trước/sau.

Chỉ đưa RabbitMQ hoặc Kafka vào khi cần xử lý bất đồng bộ, retry, decoupling hoặc event history. Không mặc định dùng cả hai. Việc chọn công nghệ phải dựa trên use case và năng lực giải thích khi bảo vệ.

## 6. Kitchen workflow

Màn hình bếp (`/kitchen`) nằm trong cùng Spring Boot app, đọc `order_items` qua `GET /api/kitchen/items` và tải lại mỗi 5 giây:

```text
Order/Item persisted
        ↓
Kitchen query/API
        ↓
Kitchen Display
        ↓
Bếp hoặc nhân viên đổi trạng thái món qua OrderService
```

Sau này, nếu cần asynchronous workflow, message broker có thể đứng giữa bước persist và kitchen processing. Thuật toán scheduling vẫn là logic ứng dụng riêng, không phải chức năng của broker.

## 7. Bảo mật và rủi ro hiện tại

- [SecurityConfig.java](../backend/src/main/java/com/restaurant/management/config/SecurityConfig.java) chặn mọi `/api/**` không nằm trong danh sách công khai; chi tiết xem [ROLE_AND_ACCESS_MATRIX.md](ROLE_AND_ACCESS_MATRIX.md).
- Khóa ký JWT không nằm trong code. Không đặt `APP_JWT_SECRET` thì mỗi lần chạy backend sinh một khóa mới.
- Token mang dấu của mật khẩu (`pwd`, một phần SHA-256 của mã băm). Đổi mật khẩu hoặc khóa tài khoản thì phiên cũ mất quyền ngay, không cần lưu phiên ở server.
- Chưa giới hạn số lần đăng nhập sai và chưa chặn mật khẩu phổ biến.
- H2 console chỉ trả lời máy đang chạy backend.
- CORS cho phép mọi origin và mật khẩu MySQL mẫu trong `application-mysql.properties` chỉ phù hợp local/demo.
- Lỗi 500 còn trả nguyên nội dung lỗi kỹ thuật cho client.

## 8. Đánh giá chịu tải

Câu “phục vụ hàng nghìn người dùng” là mục tiêu cần kiểm chứng, không phải năng lực hiện tại. Cần xác định:

- Concurrent users.
- Tỷ lệ request theo endpoint.
- Tải giờ cao điểm.
- Thời gian phản hồi percentile.
- Error rate.
- Database bottleneck.
- Hiệu quả cache/asynchronous processing nếu có.
