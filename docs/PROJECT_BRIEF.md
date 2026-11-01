# Hệ thống quản lý nhà hàng — Project Brief

## 1. Tóm tắt

Đây là project cá nhân xây dựng Web App quản lý nhà hàng, bắt đầu từ học phần Project 3 và có định hướng phát triển trực tiếp thành Đồ án tốt nghiệp.

Mục tiêu không chỉ là tạo các màn hình CRUD, mà là mô hình hóa đúng hoạt động nhà hàng: khách đặt bàn, nhân viên tiếp nhận, khách nhận bàn, gọi món, bếp xử lý món, phục vụ, thanh toán và giải phóng bàn. Giá trị chính của project nằm ở nghiệp vụ, mô hình dữ liệu, quy tắc chuyển trạng thái và khả năng giải thích/đánh giá thiết kế.

## 2. Bài toán

Nhà hàng cần phối hợp nhiều bộ phận và vai trò trong cùng một quy trình. Nếu đặt bàn, bàn ăn, order, món ăn và thanh toán không được đồng bộ, hệ thống dễ phát sinh đặt trùng, sai trạng thái bàn, thất lạc món, chậm phục vụ hoặc sai hóa đơn.

Project hướng tới một hệ thống web có các phân hệ Customer, POS/Staff, Kitchen và Admin/Manager, với backend Spring Boot và frontend ReactJS.

## 3. Luồng trung tâm

```text
Đặt bàn → Xác nhận/gán bàn → Khách nhận bàn → Gọi món
→ Đẩy món xuống bếp → Chế biến/phục vụ → Thanh toán → Giải phóng bàn
```

Chi tiết actor, ngoại lệ và câu hỏi khảo sát nằm trong [BUSINESS_WORKFLOWS.md](BUSINESS_WORKFLOWS.md).

## 4. Phạm vi theo giai đoạn

### Current — nền tảng hiện có

- ReactJS/Vite frontend.
- Spring Boot REST backend theo lớp Controller → Service → Repository.
- JPA entity/repository.
- Các domain chính: menu, category, bàn, reservation, order, order item, user.
- Các trang Customer, POS và Admin ở mức nền tảng.
- JWT/password authentication hiện có; cấu hình API hiện còn cần siết phân quyền.
- H2 là cấu hình mặc định; có cấu hình MySQL.

### Project 3 — mục tiêu gần

- Xác minh nghiệp vụ qua khảo sát nhà hàng.
- Hoàn thiện actor, role, use case và state transition.
- Hoàn thiện luồng reservation → table → order → kitchen → payment.
- Xây dựng Kitchen Display ở mức nghiệp vụ cần thiết.
- Thiết kế database và API nhất quán.
- Tích hợp/phân tích phân quyền phù hợp; Keycloak là hướng cần tìm hiểu, không mặc định là tính năng đã hoàn thành.
- Có kiểm thử các luồng quan trọng và tài liệu triển khai.

### Thesis extension — hướng mở rộng

- Đánh giá vận hành và khả năng chịu tải bằng số liệu.
- Cache với Redis hoặc xử lý bất đồng bộ bằng RabbitMQ/Kafka nếu có yêu cầu chứng minh.
- Audit log, lịch sử trạng thái, thông báo realtime.
- Thuật toán điều phối món trong bếp và thực nghiệm so sánh.

### Optional research

Bài toán điều phối thứ tự món giữa nhiều order đến gần nhau. Đây là điểm nhấn nâng cao, không phải điều kiện bắt buộc để hoàn thành Project 3.

## 5. Công nghệ và trạng thái quyết định

| Công nghệ | Trạng thái định hướng |
|---|---|
| Java Spring Boot | Trọng tâm Project 3 |
| ReactJS/JavaScript | Nền tảng frontend hiện tại |
| H2/MySQL | Persistence hiện tại/triển khai |
| Keycloak | Công nghệ cần tìm hiểu, cân nhắc theo phạm vi |
| Redis | Công nghệ cần tìm hiểu, chỉ thêm khi có nhu cầu cache/lock rõ |
| RabbitMQ/Kafka | Công nghệ cần tìm hiểu, chưa chọn và chưa bắt buộc |
| Next.js | Không thuộc mục tiêu hiện tại |

Không dùng đồng thời RabbitMQ và Kafka chỉ để làm project lớn hơn. Việc chọn broker, nếu có, phải dựa trên yêu cầu thực tế và benchmark.

## 6. Non-goals hiện tại

- Không làm delivery và tối ưu tuyến đường trong phạm vi hiện tại.
- Không làm đa chi nhánh.
- Không bắt buộc microservices.
- Không cam kết hệ thống phục vụ hàng nghìn người dùng khi chưa benchmark.
- Không xem báo cáo cũ là bằng chứng cho tính năng chưa có trong code.

## 7. Tiêu chí thành công

- Người đọc có thể hiểu hệ thống và luồng nghiệp vụ trong vài phút.
- Mỗi trạng thái và chuyển trạng thái quan trọng có lý do nghiệp vụ.
- Database phản ánh được quy trình thực tế.
- Role có quyền rõ ràng và được kiểm tra ở backend.
- Project 3 có phạm vi hoàn thành được bởi một người.
- Phần mở rộng ĐATN có câu hỏi nghiên cứu và cách đánh giá, không chỉ là thêm công nghệ.

## 8. Tài liệu liên quan

- [Requirements](REQUIREMENTS.md)
- [Business workflows](BUSINESS_WORKFLOWS.md)
- [Domain model](DOMAIN_MODEL.md)
- [State machines](STATE_MACHINES.md)
- [Architecture](ARCHITECTURE.md)
- [Role and access matrix](ROLE_AND_ACCESS_MATRIX.md)
- [Roadmap](ROADMAP.md)
- [Kitchen scheduling research](RESEARCH_ALGORITHM.md)
- [Báo cáo Project 3 hiện có](BAO_CAO_PROJECT_3.md)

> Các nội dung cần khảo sát thực tế được đánh dấu **To validate**. Các tài liệu mới không thay thế báo cáo cũ; chúng giúp căn chỉnh báo cáo với code và phạm vi thực tế.
