# Role và Access Matrix

## 1. Nguyên tắc

Role trong tài liệu là role nghiệp vụ. Việc ánh xạ sang JWT hoặc Keycloak realm/client role là quyết định kỹ thuật cần kiểm thử. Backend phải là nơi thực thi quyền; frontend chỉ ẩn/hiện giao diện để hỗ trợ trải nghiệm.

## 2. Ma trận quyền mục tiêu

| Use case | Customer | Staff | Kitchen Staff | Cashier | Admin/Manager |
|---|---:|---:|---:|---:|---:|
| Xem menu công khai | R | R | R | R | R/W |
| Tạo reservation | C | C thay khách | - | - | C |
| Duyệt/gán reservation | - | U | - | - | U/D |
| Xem sơ đồ bàn | R khu công khai | R/W | R | R | R/W |
| Nhận bàn/chuyển bàn | - | U | - | - | U |
| Tạo order | C giới hạn | C | - | C theo policy | C |
| Thêm món | C theo policy | C/U | - | C theo policy | C/U |
| Xem hàng đợi bếp | - | R trạng thái | R | R giới hạn | R |
| Đổi trạng thái món | - | U, trừ đưa về chờ nấu | U | - | U |
| Báo hết món | - | U | U | - | U |
| Giảm giá | - | -/theo policy | - | U | U |
| Thanh toán/đóng order | - | -/theo policy | - | C/U | C/U |
| CRUD menu/category | - | - | - | - | C/R/U/D |
| CRUD bàn/khu vực | - | - | - | - | C/R/U/D |
| Quản lý user/role | - | - | - | - | C/R/U, khóa thay cho xóa |
| Xem báo cáo | - | R giới hạn | R bếp | R doanh thu cần thiết | R |
| Xem audit/history | - | R liên quan | R liên quan | R liên quan | R toàn bộ |

Ký hiệu: `C` = create/execute, `R` = read, `U` = update, `D` = delete/administrative action, `-` = không có quyền mặc định.

## 3. Customer public access

Customer có thể dùng các endpoint public được chốt riêng, nhưng không được mặc định truy cập toàn bộ API. Cần chống lộ dữ liệu của khách khác khi tra cứu bằng số điện thoại/mã đơn.

## 4. Current security status

Backend phân quyền theo bốn nhóm trong [SecurityConfig.java](../backend/src/main/java/com/restaurant/management/config/SecurityConfig.java), và [SecurityRbacTest.java](../backend/src/test/java/com/restaurant/management/config/SecurityRbacTest.java) kiểm thử 401/403:

- **Công khai:** đăng nhập, xem thực đơn, danh mục và bàn, tạo và tra cứu đặt bàn, khách tự gọi món (`POST /api/orders/customer`).
- **Bếp, nhân viên và admin:** xem màn hình bếp, đổi trạng thái món, báo hết món (`/api/kitchen/**`, `PATCH /api/orders/items/{id}/status`). Nhân viên không đưa được món về chờ nấu.
- **Nhân viên và admin:** gọi món, đổi bàn (`POST /api/orders/{id}/move`), hủy món, thanh toán, duyệt đặt bàn, đổi trạng thái bàn, báo hết món.
- **Chỉ admin:** các API còn lại, gồm quản lý tài khoản (`/api/users`), quản lý thực đơn và bàn, lịch sử đơn, thống kê.

**Tài khoản nội bộ:** khóa tài khoản, đổi vai trò hoặc đặt lại mật khẩu có hiệu lực ngay ở request kế tiếp, kể cả với phiên đang mở. Mỗi request nạp lại tài khoản từ database, và token mang dấu của mật khẩu lúc đăng nhập. Admin không tự khóa hay tự đổi vai trò của mình. Mật khẩu từ 8 đến 64 ký tự; NIST SP 800-63B yêu cầu 15 khi không có xác thực hai lớp, đây là điểm chưa đạt.

**Người thao tác:** người mở đơn, gọi thêm, hủy món và thu tiền lấy từ tài khoản đăng nhập, không lấy từ dữ liệu client gửi lên.

Role Cashier trong ma trận trên vẫn là **target**; hiện code có `ROLE_KITCHEN`, `ROLE_STAFF`, `ROLE_ADMIN` và `ROLE_CUSTOMER`.

API khách tự gọi món chỉ trả mã đơn, số bàn và khu vực, không trả hóa đơn hay ghi chú của khách khác cùng bàn. Ai có link thực đơn vẫn gọi được món vào bàn đang có khách; nhân viên hủy bằng tay nếu gọi nhầm.

## 5. Keycloak target mapping

Nếu chọn tích hợp Keycloak sau khi tìm hiểu:

```text
Keycloak realm/client roles
        ↓
Spring Security authorities
        ↓
Controller/method authorization
        ↓
Use-case permission
```

Tên role cần thống nhất, ví dụ `CUSTOMER`, `STAFF`, `KITCHEN`, `CASHIER`, `ADMIN`. Đây là đề xuất; tên cuối cùng phải khớp cấu hình và báo cáo.

## 6. Quy tắc thay đổi quyền

- Thay đổi role phải được audit. **Chưa làm:** cần bảng lịch sử riêng.
- Admin không nên tự xóa tài khoản đang tạo lịch sử tài chính nếu cần bảo toàn audit.
- Permission kiểm tra ở backend trước thao tác ghi.
- Khi một actor thao tác thay mặt khách, cần lưu actor nội bộ và thông tin khách liên quan.
