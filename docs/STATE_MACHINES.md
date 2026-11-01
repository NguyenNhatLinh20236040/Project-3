# State Machines và vòng đời nghiệp vụ

## 1. Phân biệt hiện trạng và mục tiêu

Các entity hiện có chứa enum trạng thái, nhưng service hiện tại còn cho phép cập nhật trạng thái khá tự do. Tài liệu này phân biệt:

- **Current enum:** giá trị đang có trong source code.
- **Target transition:** quy tắc nghiệp vụ nên áp dụng sau khi chốt với nhà hàng.

## 2. Reservation

### Current states

`PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`.

### Target transitions

```text
PENDING → CONFIRMED
PENDING → CANCELLED
CONFIRMED → COMPLETED
CONFIRMED → CANCELLED
```

`COMPLETED` và `CANCELLED` là trạng thái kết thúc trong phiên bản cơ bản. Việc mở lại cần quyền Manager và audit nếu nghiệp vụ thực tế yêu cầu.

**To validate:** có cần `NO_SHOW`, `ARRIVED`, `SEATED`, `EXPIRED` riêng hay không.

## 3. Table

### Current states

`AVAILABLE`, `OCCUPIED`, `RESERVED`.

### Target transitions

```text
AVAILABLE → RESERVED
RESERVED → OCCUPIED       (khách đến nhận bàn)
RESERVED → AVAILABLE      (hủy/no-show theo chính sách)
OCCUPIED → AVAILABLE      (đóng order/khách rời bàn)
OCCUPIED → OCCUPIED       (gọi thêm/chuyển trạng thái nội bộ)
```

Không nên cho client tự đặt bất kỳ status nào; backend cần kiểm tra transition và quyền.

**To validate:** thêm `CLEANING`, `BLOCKED`, `OUT_OF_SERVICE` hay không.

## 4. Order

### Current states

`PENDING`, `PREPARING`, `SERVED`, `PAID`, `CANCELLED`.

### Target transitions

```text
PENDING → PREPARING
PENDING → CANCELLED
PREPARING → SERVED
PREPARING → CANCELLED  (chỉ theo rule/quyền phù hợp)
SERVED → PAID
```

`PAID` và `CANCELLED` là terminal trong phiên bản cơ bản. Không chuyển ngược order đã đóng nếu không có flow điều chỉnh/hoàn tiền riêng.

Lưu ý: Order có thể chứa item ở các tiến độ khác nhau, do đó trạng thái order là trạng thái tổng hợp; không nên dùng nó để thay thế trạng thái từng item.

## 5. OrderItem

### Current states

`QUEUED`, `COOKING`, `SERVED`.

### Target transitions

```text
QUEUED → COOKING
QUEUED → CANCELLED       (nếu bổ sung state)
COOKING → SERVED
COOKING → FAILED/REMAKE  (nếu nghiệp vụ cần)
```

Hiện entity chưa có `CANCELLED`, `FAILED` hoặc `READY`. Nếu cần các trạng thái đó, phải cập nhật cả domain, API, UI và báo cáo; không chỉ đổi enum.

## 6. Transition guard

Mỗi transition cần kiểm tra:

- Actor/role có quyền không.
- Trạng thái hiện tại có cho phép chuyển không.
- Entity liên quan có nhất quán không.
- Order đã thanh toán/hủy chưa.
- Bàn có đang thuộc order/reservation khác không.
- Request có lặp lại do retry hay thao tác đồng thời không.

## 7. Lịch sử trạng thái

**Thesis extension:** ghi `fromStatus`, `toStatus`, actor, timestamp, reason và correlation/order id. Đây là nền tảng để đo thời gian chờ, audit và nghiên cứu điều phối bếp.

## 8. Các case phải kiểm thử

- Thanh toán order đã thanh toán lần nữa.
- Thêm món vào order đã đóng.
- Chuyển reservation đã hủy sang confirmed.
- Giải phóng bàn khi order bị hủy.
- Hai nhân viên cùng nhận một bàn.
- Món bị chuyển thẳng từ queued sang served.
- Client gửi status không thuộc enum.

Các rule cuối cùng cần được cập nhật sau khảo sát nhà hàng.
