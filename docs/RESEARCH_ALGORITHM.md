# Nghiên cứu tùy chọn: điều phối món trong bếp

## 1. Vị trí của hướng nghiên cứu

Đây là **Optional research**, không phải yêu cầu bắt buộc của Project 3. Nếu không làm thuật toán, hệ thống vẫn cần đủ chiều sâu nghiệp vụ và use case. Nếu làm, thuật toán có thể trở thành điểm nhấn để phát triển lên ĐATN.

## 2. Bài toán

Khi nhiều đoàn khách gửi order gần nhau, xử lý toàn bộ order đầu tiên rồi mới đến order tiếp theo có thể khiến đoàn đến sau chờ quá lâu. Hệ thống cần đề xuất thứ tự lấy món để cân bằng:

- Thời gian chờ của từng order.
- Thời điểm order được tạo.
- Thời gian chế biến dự kiến.
- Số món còn lại.
- Độ ưu tiên hoặc deadline phục vụ.
- Khả năng gom món theo kitchen station.

Ví dụ:

```text
FIFO:       A1 A2 A3 A4 A5 B1 B2 B3 B4 B5
Xen kẽ:     A1 B1 A2 B2 A3 B3 A4 B4 A5 B5
```

Xen kẽ không phải lúc nào cũng tối ưu; món lâu, món gấp và station khác nhau cần được cân nhắc.

## 3. Phạm vi phiên bản đầu

Chỉ xử lý món `QUEUED` của các order đang mở trong một kitchen queue. Scheduler trả về thứ tự đề xuất, không tự quyết định thanh toán hay thay đổi dữ liệu tài chính.

Input tối thiểu:

- `orderId`, `orderCreatedAt`.
- `orderItemId`, món, số lượng.
- `queuedAt`.
- `estimatedPreparationTime` nếu domain có dữ liệu đáng tin.
- `priority` nếu nhà hàng có quy tắc.
- `station` nếu khảo sát xác nhận nhiều station.

Output tối thiểu:

- Danh sách item theo thứ tự ưu tiên.
- Điểm/giải thích ngắn cho thứ tự nếu cần bảo vệ.
- Thời gian dự kiến hoặc metric mô phỏng, không cam kết tuyệt đối.

## 4. Baseline và ứng viên

### Baseline 1 — FIFO

Sắp theo `queuedAt` hoặc thời điểm order được gửi bếp. Dễ hiểu và dùng làm mốc so sánh.

### Baseline 2 — Round-robin

Lấy lần lượt một item từ mỗi order còn item chờ, bỏ qua order đã hết item. Đây là phiên bản đơn giản của ý tưởng xen kẽ.

### Ứng viên — Weighted priority

Tính điểm dựa trên các thành phần đã chuẩn hóa:

```text
score =
    w_wait * waitingTime
  + w_age * orderAge
  + w_priority * businessPriority
  - w_remaining * remainingItems
  + w_deadline * deadlineUrgency
```

Trọng số không được chọn tùy tiện trong báo cáo; cần nêu nguồn gốc, giả định và phân tích độ nhạy. Nếu chưa có dữ liệu thật, dùng scenario mô phỏng và ghi rõ giới hạn.

## 5. Metric

- Average order waiting time.
- Maximum order waiting time.
- Item waiting time percentile.
- Order completion time.
- Tỷ lệ order đạt SLA giả định.
- Fairness giữa các order.
- Số lần chuyển station hoặc chuyển loại món.
- Throughput trong một khoảng thời gian.

Mục tiêu không nhất thiết là tối ưu một metric duy nhất; cần mô tả trade-off giữa tốc độ, fairness và hiệu quả bếp.

## 6. Kế hoạch thực nghiệm

1. Tạo các scenario 2, 5, 10 và nhiều order đến sát nhau.
2. Gán số item, thời gian chế biến và thời điểm đến theo cấu hình minh bạch.
3. Chạy FIFO, round-robin và weighted priority trên cùng input.
4. Thu metric và lặp lại với nhiều seed/scenario.
5. Phân tích khi thuật toán tốt/xấu.
6. Ghi rõ kết quả mô phỏng không thay thế đo đạc tại nhà hàng thật.

## 7. Quan hệ với RabbitMQ/Kafka/Redis

Thuật toán có thể chạy hoàn toàn trong Spring Boot mà không cần broker hoặc Redis. Hạ tầng và thuật toán là hai lớp khác nhau:

```text
Order/Item data → Scheduling algorithm → Kitchen display order
```

Nếu sau này cần xử lý bất đồng bộ, RabbitMQ hoặc Kafka có thể truyền event. Redis có thể hỗ trợ cache/lock nếu benchmark chứng minh cần. Không dùng broker/cache để thay thế logic scheduling hoặc database chính.

## 8. Câu hỏi nghiên cứu có thể dùng

> Trong các kịch bản nhiều order đến gần nhau, round-robin hoặc weighted scheduling có giảm thời gian chờ tối đa và vẫn giữ fairness tốt hơn FIFO không?

Câu hỏi này cần được điều chỉnh sau khi khảo sát station, thời gian chế biến và SLA thực tế.

## 9. Rủi ro

- Dữ liệu preparation time không chính xác.
- Bếp có ưu tiên không thể biểu diễn bằng một score đơn giản.
- Nhiều món được làm song song, khiến mô hình single queue sai.
- Món trong cùng order có phụ thuộc lẫn nhau.
- Thuật toán tối ưu mô phỏng nhưng không phù hợp thao tác thực tế.

Vì vậy cần làm prototype/simulation trước khi gắn scheduler vào workflow production.
