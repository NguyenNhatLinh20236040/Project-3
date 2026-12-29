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

### Đang áp dụng

- Bàn còn đơn chưa thanh toán luôn ở `OCCUPIED`. Đổi tay sang trạng thái khác bị từ chối (HTTP 400).
- Đặt, duyệt hoặc hủy lịch hẹn không đổi trạng thái của bàn đang `OCCUPIED`, kể cả khi khách đã trả tiền.
- Bàn về `AVAILABLE` khi đơn mở cuối cùng được thanh toán hoặc hủy, trừ khi bàn còn món đã trả tiền chưa ra (trong 3 giờ gần đây). Khi đó nhân viên trả bàn bằng tay.

- Đổi bàn: bàn đích phải `AVAILABLE` và không có đơn mở, thành `OCCUPIED`; bàn cũ về `AVAILABLE`, trừ khi còn đơn mở khác hoặc món đã trả tiền chưa ra. Hai bàn được khóa theo thứ tự id tăng dần.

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

**Đang áp dụng:** backend không cho đổi trạng thái đơn đã `PAID` hoặc `CANCELLED`, chỉ chuyển sang `PAID` qua bước thu tiền, và không cho hủy cả đơn khi có món `COOKING`, `READY` hoặc `SERVED`.

Trạng thái đơn chưa trả đi theo các món còn lại (không tính món đã hủy): chưa món nào bắt đầu thì `PENDING`, mọi món đã ra thì `SERVED`, còn lại là `PREPARING`. Gọi thêm món sau khi đã ra hết thì đơn quay về `PREPARING`.

`PAID` và `CANCELLED` là terminal trong phiên bản cơ bản. Không chuyển ngược order đã đóng nếu không có flow điều chỉnh/hoàn tiền riêng.

Lưu ý: Order có thể chứa item ở các tiến độ khác nhau, do đó trạng thái order là trạng thái tổng hợp; không nên dùng nó để thay thế trạng thái từng item.

## 5. OrderItem

### Current states

`QUEUED`, `COOKING`, `READY` (nấu xong, chờ bưng), `SERVED`, `CANCELLED`.

### Đang áp dụng

```text
QUEUED → COOKING
QUEUED → CANCELLED       (hủy hết số phần, bắt buộc ghi lý do)
COOKING → READY
READY → SERVED
READY → COOKING          (hoàn tác)
COOKING → QUEUED         (hoàn tác, chỉ bếp và admin)
```

Backend từ chối mọi bước khác, kể cả nhảy từ `QUEUED` sang `SERVED`. Màn hình gửi kèm trạng thái đang hiện (`from`); trạng thái thật đã khác thì bị từ chối, để máy hiển thị cũ không vô tình hoàn tác việc của người khác. Nhân viên phục vụ không đưa được món về `QUEUED`, vì món `QUEUED` hủy được khỏi hóa đơn. Hủy một phần số lượng thì món vẫn ở `QUEUED` và lịch sử ghi "Giảm từ X còn Y". `SERVED` và `CANCELLED` là trạng thái kết thúc. Khi mọi món của đơn đều `CANCELLED`, đơn chuyển sang `CANCELLED`.

### Target transitions

```text
COOKING → FAILED/REMAKE  (nếu nghiệp vụ cần)
```

Hiện entity chưa có `FAILED`. Nếu cần trạng thái đó, phải cập nhật cả domain, API, UI và báo cáo; không chỉ đổi enum.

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
- Thu tiền khi còn món chưa ra: đơn `PAID` nhưng bàn vẫn `OCCUPIED`.
- Client gửi status không thuộc enum.

Các rule cuối cùng cần được cập nhật sau khảo sát nhà hàng.
