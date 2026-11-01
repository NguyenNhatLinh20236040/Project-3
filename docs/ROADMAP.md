# Roadmap Project 3 → Đồ án tốt nghiệp

## Nguyên tắc

Đây là roadmap cho một người thực hiện. Mỗi giai đoạn phải tạo ra giá trị độc lập và có thể dừng an toàn. Không thêm công nghệ chỉ để tăng số lượng thành phần.

## Giai đoạn 0 — Khảo sát và chốt nghiệp vụ

**Đầu ra:** actor/role, use case, workflow, state machine, quy tắc reservation/table/order/item, câu hỏi còn thiếu.

- Khảo sát ít nhất một mô hình nhà hàng phù hợp.
- Đối chiếu quy trình thực tế với [BUSINESS_WORKFLOWS.md](BUSINESS_WORKFLOWS.md).
- Ghi rõ điều gì là quan sát thực tế và điều gì là giả định.

## Giai đoạn 1 — Củng cố domain và database (Đã hoàn tất)

**Đầu ra:** entity/relationship nhất quán, Flyway migrations (`V1` $\rightarrow$ `V5`), price snapshot, dining session, table assignment, payment độc lập, audit log append-only và kitchen ticket schema. Chi tiết xem [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md).

- Chốt database triển khai: MySQL cho deployment target, H2 cho test/local.
- Chuyển toàn bộ database schema sang Flyway migration versioned, JPA ddl-auto validate.
- Tách rõ giá menu hiện tại và giá/tên snapshot bất biến trong `OrderItem`.
- Bổ sung `DiningSession` và `TableAssignment` theo hướng expand/contract tương thích ngược.
- Tách `Payment` và `PaymentTransaction` độc lập khỏi `Order`.
- Bổ sung `OrderStatusHistory` và `OrderItemStatusHistory` ghi log trong cùng transactional boundary.
- Bổ sung schema hiển thị bếp `KitchenTicket` và `KitchenTicketItem`.

## Giai đoạn 2 — Hoàn thiện Project 3 core workflow

**Đầu ra:** demo end-to-end:

```text
Reservation → Receive table → Order → Kitchen target → Serve → Payment
```

- Hoàn thiện Customer, Staff/POS, Kitchen và Admin ở mức cần thiết.
- Có lỗi/ngoại lệ chính.
- Hoàn thiện API documentation.
- Có test cho service và các security boundary quan trọng.

## Giai đoạn 3 — Authentication và authorization

**Đầu ra:** role matrix được thực thi ở backend.

- Đánh giá cấu hình JWT hiện tại.
- Tìm hiểu Keycloak.
- Chỉ tích hợp Keycloak nếu thời gian, môi trường và lợi ích bảo vệ rõ ràng.
- Dù dùng công nghệ nào, phải có test 401/403 và kiểm tra quyền theo use case.

## Giai đoạn 4 — Đóng gói Project 3

**Đầu ra:** báo cáo, sơ đồ, video/demo, test matrix, hướng dẫn cài đặt và danh sách gap trung thực.

- Căn chỉnh [BAO_CAO_PROJECT_3.md](BAO_CAO_PROJECT_3.md) với code thực tế.
- Không giữ các claim “đã hoàn thành” nếu chưa có bằng chứng.
- Chốt phần nào để dành cho ĐATN.

## Giai đoạn 5 — Chọn hướng ĐATN

**Đầu ra:** câu hỏi nghiên cứu, baseline, metric và kế hoạch thực nghiệm.

Ứng viên ưu tiên là điều phối món trong bếp vì sử dụng trực tiếp domain order/order item hiện có. Delivery/routing chỉ là phương án thay thế xa hơn.

## Giai đoạn 6 — Hạ tầng mở rộng có điều kiện

**Đầu ra:** chỉ triển khai công nghệ chứng minh được nhu cầu.

### Go/no-go cho Redis

Chỉ thêm nếu:

- Có dữ liệu đọc nhiều và ổn định như menu.
- Có mục tiêu cache cụ thể.
- Có benchmark trước/sau.
- Đã xác định invalidation/TTL và hành vi khi Redis lỗi.

### Go/no-go cho RabbitMQ/Kafka

Chỉ thêm một broker nếu:

- Kitchen/notification/reporting cần decouple hoặc bất đồng bộ.
- Có yêu cầu retry/ack/dead-letter hoặc event history cụ thể.
- Có thiết kế idempotency và xử lý message lỗi.
- Người thực hiện giải thích được vì sao broker phù hợp hơn gọi đồng bộ.

Không mặc định dùng RabbitMQ và Kafka đồng thời. Nếu không đạt các điều kiện trên, giữ workflow synchronous trong modular monolith là lựa chọn hợp lệ.

## Giai đoạn 7 — Thực nghiệm và đánh giá

- Mô phỏng nhiều order đến gần nhau.
- So sánh baseline và thuật toán đề xuất.
- Nếu thêm Redis/broker, đo tác động riêng, không gộp mọi thay đổi vào một thử nghiệm.
- Báo cáo giới hạn, failure mode và hướng phát triển.

## Tiêu chí dừng

Project được xem là đủ phạm vi khi:

- Core workflow chạy được và nhất quán.
- Role/permission có bằng chứng kiểm thử.
- Database/state model giải thích được.
- Có báo cáo trung thực về current và planned.
- Phần mở rộng có thể trình bày như kế hoạch, không cần giả vờ đã hoàn thiện.
