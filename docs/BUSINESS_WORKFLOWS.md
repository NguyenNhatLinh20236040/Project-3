# Business Workflows — Quy trình nghiệp vụ

## 1. Luồng chính

```mermaid
flowchart TD
    A[Khách gửi yêu cầu đặt bàn] --> B[Nhân viên xem reservation]
    B --> C{Có thể phục vụ?}
    C -- Không --> D[Từ chối/đề xuất thời gian khác]
    C -- Có --> E[Xác nhận và gán bàn]
    E --> F{Khách đến?}
    F -- Không --> G[No-show/hủy theo chính sách]
    F -- Có --> H[Nhận bàn]
    H --> I[Tạo order/chọn món]
    I --> J[Gửi món xuống bếp]
    J --> K[Bếp tiếp nhận]
    K --> L[Chế biến]
    L --> M[Món sẵn sàng]
    M --> N[Phục vụ]
    N --> O{Khách gọi thêm?}
    O -- Có --> I
    O -- Không --> P[Kiểm tra hóa đơn]
    P --> Q[Thanh toán]
    Q --> R[Đóng order và giải phóng bàn]
```

Đây là workflow mục tiêu Project 3. Một số quy tắc phải được kiểm chứng ở nhà hàng thật.

## 2. Đặt bàn

### Luồng chính

1. Customer nhập tên, số điện thoại, số khách, thời gian, khu vực và ghi chú.
2. Hệ thống kiểm tra dữ liệu bắt buộc và tạo reservation `PENDING`.
3. Staff/Manager xem danh sách reservation.
4. Hệ thống hoặc nhân viên xác định bàn phù hợp.
5. Reservation chuyển `CONFIRMED` và có thể gắn bàn.
6. Khách nhận thông tin xác nhận.

### Ngoại lệ

- Thời gian đã có reservation xung đột.
- Không có bàn đủ sức chứa.
- Khách sửa/hủy reservation.
- Khách đến trễ hoặc không đến.
- Bàn được gán gặp sự cố.

**To validate:** thời gian giữ bàn, grace period, cách xử lý đặt cọc, quy tắc ghép bàn và ưu tiên khách VIP.

## 3. Khách nhận bàn

1. Staff tìm reservation theo mã/số điện thoại.
2. Xác nhận khách đã đến.
3. Gán hoặc xác nhận bàn thực tế.
4. Reservation chuyển sang trạng thái hoàn tất tiếp nhận theo state machine đã chốt.
5. Table chuyển sang trạng thái đang phục vụ.
6. Staff mở order cho bàn nếu chưa có order.

Không nên xem việc reservation được xác nhận là đồng nghĩa với khách đã nhận bàn. Hai sự kiện này có thời điểm và trách nhiệm khác nhau.

## 4. Gọi món và gửi bếp

1. Staff/Customer chọn món theo luồng được nhà hàng cho phép.
2. Hệ thống kiểm tra menu item còn bán và số lượng hợp lệ.
3. Tạo order item, lưu giá tại thời điểm đặt và ghi chú.
4. Order item bắt đầu ở trạng thái chờ bếp.
5. Staff gửi phần món mới xuống bếp.
6. Kitchen Display hiển thị món, order, bàn, số lượng, ghi chú và thời điểm đặt.

**To validate:** khách có được gọi trực tiếp không, món có cần staff duyệt trước khi gửi bếp không, và order có chia thành nhiều đợt gửi hay không.

## 5. Xử lý ở bếp

### Đang áp dụng (trang `/kitchen`)

1. Bếp thấy các món "Chờ nấu", món chờ lâu nhất ở trên. Có thể xếp theo bàn và ẩn danh mục không thuộc bếp, như đồ uống [1][2].
2. Bếp bấm "Bắt đầu nấu", rồi "Nấu xong". Món sang "Chờ bưng" [2].
3. Nhân viên thấy món "Chờ bưng" trên POS và trên cùng trang bếp, bưng ra rồi bấm "Đã ra món". Bếp cũng bấm được bước này [2][3].
4. Bấm nhầm thì hoàn tác một bước [4][5]. Chỉ bếp và admin đưa được món về "Chờ nấu".
5. Món báo "Trễ" khi thời gian từ lúc gọi vượt thời gian chế biến của món cộng 10 phút xếp hàng. Mốc 10 phút là lựa chọn của dự án.
6. Món bị hủy hẳn còn hiện gạch ngang 5 phút kèm người hủy và lý do.
7. Bếp báo hết món hoặc mở bán lại ngay trên thẻ món [2]. Khi không còn thẻ nào của món đó, quản lý mở bán lại ở trang Thực đơn. Món đang đợi không tự hủy, hệ thống nêu các bàn cần báo khách.

Màn hình tải lại mỗi 5 giây. Mỗi lần chuyển cả dòng món, chưa tách từng phần.

**Nguồn:** [1] [VTOS nghề Phục vụ nhà hàng](https://images.vietnamtourism.gov.vn/vn/dmdocuments/VTOS2013FoodandBeverageServiceVN.pdf), đơn vị FBS1.4, tr. 33 (chuyển món cho bếp, đồ uống cho bộ phận pha chế). [2] [KiotViet: Màn hình bếp](https://www.kiotviet.vn/huong-dan-su-dung-kiotviet/fnb-che-bien/man-hinh-bep/). [3] [CUKCUK: Trả món đã chế biến xong](https://helpv2.cukcuk.vn/vi/kb/xem_danh_sach_mon_da_che_bien_xong_de_tra_mon). [4] [Oracle Simphony KDS](https://docs.oracle.com/cd/F32325_01/doc.192/f32331.pdf). [5] [Toast: Recall và unfulfill](https://doc.toasttab.com/doc/platformguide/adminRedisplayingTickets.html). Nguồn 2–5 là tài liệu hãng phần mềm, chưa thay được khảo sát nhà hàng thật.

### Hướng nâng cao

Khi có nhiều order đến gần nhau, hệ thống có thể dùng một scheduler để đề xuất thứ tự món. Đây là **Optional research**; không được xem là yêu cầu bắt buộc trước khi có baseline vận hành.

## 6. Gọi thêm/hủy món

### Đang áp dụng

- Mỗi bàn có một hóa đơn đang mở. Khách hoặc nhân viên gọi thêm thì món vào thẳng hóa đơn đó.
- Món chưa gửi bếp: nhân viên sửa số lượng, ghi chú hoặc bỏ món ngay trên POS.
- Món "Chờ nấu": nhân viên và admin hủy hẳn hoặc giảm số phần, bắt buộc ghi lý do. Lịch sử lưu người hủy, thời điểm và lý do.
- Món "Đang nấu", "Chờ bưng" hoặc "Đã ra món": không hủy được.
- Hủy hết món thì đơn bị hủy và bàn về Trống, trừ khi bàn còn món đã trả tiền chưa ra.
- Còn món chưa gửi bếp thì POS khóa thu tiền. Hóa đơn thay đổi đúng lúc thu tiền thì hệ thống từ chối và tải lại số mới.

**Đổi bàn:** nhân viên hoặc admin chuyển cả hóa đơn đang mở sang một bàn Trống, từ Sơ đồ bàn. Bàn mới thành Có khách, màn hình bếp hiện bàn mới. Bàn cũ về Trống, trừ khi còn hóa đơn khác hoặc còn món đã trả tiền chưa ra; món đó vẫn ghi bàn cũ và nhân viên được nhắc. Hệ thống lưu ai đổi, lúc nào, từ bàn nào sang bàn nào. Máy POS còn mở bàn cũ được báo hóa đơn không còn ở bàn này, và chỉ gửi món tiếp khi nhân viên xác nhận gọi cho bàn đó. Khách phải quét lại mã QR ở bàn mới.

### Chưa làm

- Gộp bàn, tách hóa đơn, chuyển một phần món.
- Món đang chế biến: việc hủy cần nhân viên bếp/manager xác nhận.
- Món đã phục vụ: không xóa lịch sử; xử lý bằng điều chỉnh/complaint/refund nếu nghiệp vụ yêu cầu.

**To validate:** có tính phí món đã bắt đầu chế biến hay không.

## 7. Thanh toán và đóng bàn

1. Cashier mở order đang phục vụ.
2. Kiểm tra item, số lượng, giảm giá và tổng tiền.
3. Chọn phương thức thanh toán.
4. Xác nhận thanh toán thành công.
5. Order chuyển `PAID`.
6. Ghi nhận thời điểm và người thanh toán (tài khoản đang đăng nhập, lưu ở `payments.created_by`).
7. Table chuyển về trạng thái có thể phục vụ khách mới.

**Khách trả tiền khi món chưa ra hết:** vẫn thu được, POS nêu tên từng món chưa ra. Món ở lại màn hình bếp với nhãn "Đã thanh toán" (tối đa 3 giờ), bàn giữ "Có khách" đến khi nhân viên bấm Bàn Trống. Món đã trả tiền không hủy hay hoàn tiền trong hệ thống được.

VietQR hiện chỉ được mô tả là phương thức hiển thị/chọn thanh toán. Gateway callback, đối soát và hoàn tiền là phạm vi cần xác minh sau.

## 8. Khảo sát nhà hàng — checklist

- Ai nhận điện thoại/đặt bàn và ai có quyền xác nhận?
- Một reservation giữ bàn trong bao lâu?
- Có đặt cọc không?
- Bàn được gán khi xác nhận hay khi khách đến?
- Có ghép bàn/tách bàn/chuyển bàn không?
- Order được tạo theo bàn, theo đoàn hay theo khách?
- Có nhiều đợt gửi món xuống bếp không?
- Bếp chia station theo nhóm món không?
- Ai được hủy món và sửa giá?
- Món hết nguyên liệu được xử lý thế nào?
- Khi nào bàn được coi là rảnh?
- Có tách/gộp hóa đơn không?
- Có thanh toán một phần, hoàn tiền hoặc giảm giá theo quyền không?
- Nhà hàng cần xem KPI thời gian chờ nào?

Các câu trả lời khảo sát sẽ là đầu vào để cập nhật [DOMAIN_MODEL.md](DOMAIN_MODEL.md) và [STATE_MACHINES.md](STATE_MACHINES.md).
