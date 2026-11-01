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
| Đổi trạng thái món | - | U phục vụ | U chế biến | - | U |
| Giảm giá | - | -/theo policy | - | U | U |
| Thanh toán/đóng order | - | -/theo policy | - | C/U | C/U |
| CRUD menu/category | - | - | - | - | C/R/U/D |
| CRUD bàn/khu vực | - | - | - | - | C/R/U/D |
| Quản lý user/role | - | - | - | - | C/R/U/D |
| Xem báo cáo | - | R giới hạn | R bếp | R doanh thu cần thiết | R |
| Xem audit/history | - | R liên quan | R liên quan | R liên quan | R toàn bộ |

Ký hiệu: `C` = create/execute, `R` = read, `U` = update, `D` = delete/administrative action, `-` = không có quyền mặc định.

## 3. Customer public access

Customer có thể dùng các endpoint public được chốt riêng, nhưng không được mặc định truy cập toàn bộ API. Cần chống lộ dữ liệu của khách khác khi tra cứu bằng số điện thoại/mã đơn.

## 4. Current security status

Repository hiện có JWT provider/filter, password encoder và các role trong domain. Tuy nhiên [SecurityConfig.java:77-79](../backend/src/main/java/com/restaurant/management/config/SecurityConfig.java#L77-L79) có rule cho phép `/api/**`, nên ma trận trên là **target**, chưa phải bằng chứng current backend enforcement.

Trước khi hoàn thành Project 3 cần:

- Xác định endpoint public chính xác.
- Bảo vệ endpoint nội bộ theo role.
- Kiểm thử 401/403 cho role sai.
- Không tin role do frontend gửi.
- Kiểm tra IDOR khi truy cập order/reservation/table.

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

- Thay đổi role phải được audit.
- Admin không nên tự xóa tài khoản đang tạo lịch sử tài chính nếu cần bảo toàn audit.
- Permission kiểm tra ở backend trước thao tác ghi.
- Khi một actor thao tác thay mặt khách, cần lưu actor nội bộ và thông tin khách liên quan.
