# Yêu cầu hệ thống

## 1. Phạm vi và quy ước

Tài liệu này mô tả yêu cầu cho project cá nhân quản lý nhà hàng. Mỗi mục được phân loại:

- **Current:** đã có dấu hiệu trong repository.
- **Project 3:** mục tiêu nên hoàn thiện trong học phần.
- **Thesis extension:** phần mở rộng sau Project 3.
- **Optional research:** hướng nâng cao, chỉ làm khi còn phù hợp.
- **To validate:** cần khảo sát nhà hàng hoặc xác nhận lại.

## 2. Actor

| Actor | Vai trò |
|---|---|
| Customer | Xem menu, đặt bàn, theo dõi đặt bàn/order, yêu cầu gọi món |
| Staff/Waiter | Tiếp nhận khách, quản lý bàn, tạo/cập nhật order, phục vụ |
| Kitchen Staff | Nhận món cần chế biến và cập nhật tiến độ món |
| Cashier | Kiểm tra hóa đơn và thực hiện thanh toán |
| Admin/Manager | Quản trị menu, bàn, tài khoản, cấu hình và báo cáo |

**To validate:** Nhà hàng thực tế có thể gộp Staff và Cashier, hoặc tách thêm Host/Receptionist, Bartender, Runner, Manager và Inventory Staff.

## 3. Use case catalogue

### Customer

- Xem và tìm kiếm menu — **Current/Project 3**.
- Chọn món vào giỏ — **Current/Project 3**.
- Đặt bàn theo thời gian, số người, khu vực — **Current/Project 3**.
- Tra cứu đặt bàn/order — **Current/Project 3**.
- Xác nhận hoặc hủy yêu cầu theo chính sách nhà hàng — **Project 3/To validate**.

### Staff/Waiter

- Xem sơ đồ và trạng thái bàn — **Current/Project 3**.
- Xác nhận khách đến nhận bàn — **Project 3**.
- Gán bàn hoặc đổi bàn — **Project 3/To validate**.
- Tạo order tại bàn — **Current/Project 3**.
- Thêm món vào order đang phục vụ — **Current/Project 3**.
- Theo dõi món đã sẵn sàng — **Project 3**.
- Chuyển bàn/tách/gộp order — **Thesis extension/To validate**.

### Kitchen Staff

- Xem món đang chờ — **Project 3**.
- Nhận món và chuyển trạng thái chế biến — **Project 3**.
- Đánh dấu món sẵn sàng/phục vụ — **Project 3**.
- Ghi nhận món lỗi, hết nguyên liệu hoặc bị hủy — **Project 3/To validate**.
- Xem thứ tự điều phối do thuật toán đề xuất — **Optional research**.

### Cashier

- Xem order và tổng tiền — **Current/Project 3**.
- Áp dụng giảm giá theo chính sách — **Current/To validate**.
- Chọn phương thức thanh toán — **Current/Project 3**.
- Xác nhận thanh toán và đóng order — **Current/Project 3**.
- Xử lý hoàn tiền/hủy thanh toán — **Thesis extension/To validate**.

### Admin/Manager

- CRUD category/menu item — **Current/Project 3**.
- CRUD bàn/khu vực — **Current/Project 3**.
- Duyệt/điều chỉnh reservation — **Current/Project 3**.
- Quản lý user/role — **Project 3**.
- Xem doanh thu và món bán chạy — **Current/Project 3**.
- Xem lịch sử thao tác và hiệu suất bếp — **Thesis extension**.

## 4. Functional requirements

### FR-01 — Menu

Hệ thống phải cho phép xem menu, category, giá, trạng thái còn/hết và thông tin món phù hợp với phạm vi nhà hàng. **Current/Project 3.**

### FR-02 — Reservation

Khách có thể gửi reservation gồm thông tin liên hệ, số người, thời gian và yêu cầu đặc biệt. Nhân viên có thể xem và cập nhật trạng thái. **Current/Project 3.**

### FR-03 — Table reception

Nhân viên có thể xác nhận khách đến, gán hoặc xác nhận bàn, và cập nhật trạng thái bàn. Quy tắc gán bàn theo sức chứa/khu vực cần khảo sát. **Project 3/To validate.**

### FR-04 — Order

Nhân viên hoặc luồng khách được phép tạo order theo mô hình được chốt, thêm món, ghi chú, lưu giá tại thời điểm đặt và xem tổng tiền. **Current/Project 3.**

### FR-05 — Kitchen

Món của order đã gửi phải xuất hiện trong giao diện bếp cùng thông tin order, bàn, món, số lượng và thời điểm tạo. Bếp có thể cập nhật tiến độ món. **Project 3.**

### FR-06 — Payment

Cashier có thể kiểm tra tổng tiền, giảm giá nếu được phép, chọn phương thức thanh toán và đóng order. VietQR hiện được mô tả là phương thức/hiển thị thanh toán; tích hợp gateway và xác thực giao dịch tự động là **To validate/Thesis extension**.

### FR-07 — Reporting

Admin/Manager có thể xem số liệu doanh thu, order và món bán chạy ở mức phù hợp với dữ liệu thực tế. **Current/Project 3.**

### FR-08 — Authorization

Các thao tác quản trị và nghiệp vụ nội bộ phải được giới hạn theo role ở backend. Đây là mục tiêu Project 3; cấu hình hiện tại cần được siết lại trước khi tuyên bố hoàn thành.

### FR-09 — Audit/state history

Các thay đổi quan trọng về trạng thái nên có người thao tác và thời điểm. **Thesis extension**, trừ khi khảo sát cho thấy bắt buộc sớm.

## 5. Non-functional requirements

- **NFR-01 Maintainability:** backend giữ cấu trúc Spring Boot theo module/layer rõ ràng.
- **NFR-02 Security:** mật khẩu không lưu plaintext; endpoint nội bộ phải có authorization thực tế.
- **NFR-03 Consistency:** trạng thái order, item, table và reservation không được chuyển tùy ý.
- **NFR-04 Usability:** POS và kitchen thao tác nhanh, phù hợp desktop/tablet.
- **NFR-05 Observability:** lỗi nghiệp vụ và thay đổi quan trọng có log đủ để chẩn đoán.
- **NFR-06 Performance:** chỉ đặt mục tiêu số cụ thể sau khi có kịch bản benchmark; không mặc định cam kết `<200ms` hoặc hàng nghìn người dùng.
- **NFR-07 Availability:** Redis/message broker chỉ được thêm nếu có yêu cầu và cách đo chứng minh lợi ích.

## 6. Không thuộc phạm vi hiện tại

- Delivery, lập lịch shipper, tối ưu tuyến đường.
- Đa chi nhánh.
- Microservices bắt buộc.
- RabbitMQ và Kafka đồng thời.
- Redis như database chính.
- Next.js.
