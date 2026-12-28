# BÁO CÁO ĐỒ ÁN PROJECT 3 (IT3940)
## ĐỀ TÀI: THIẾT KẾ VÀ XÂY DỰNG ỨNG DỤNG QUẢN LÝ NHÀ HÀNG
**Mã học phần:** IT3940 - Project III  
**Trường Công nghệ Thông tin và Truyền thông - Đại học Bách Khoa Hà Nội**  

---

## MỤC LỤC
- [CHƯƠNG 1. XÁC ĐỊNH BÀI TOÁN NGHIÊN CỨU VÀ ỨNG DỤNG](#chương-1-xác-định-bài-toán-nghiên-cứu-và-ứng-dụng)
  - [1.1 Đề xuất ý tưởng](#11-đề-xuất-ý-tưởng)
  - [1.2 Phân tích nhu cầu, ứng dụng và tầm ảnh hưởng](#12-phân-tích-nhu-cầu-ứng-dụng-và-tầm-ảnh-hưởng)
  - [1.3 Định nghĩa và xác định phạm vi bài toán](#13-định-nghĩa-và-xác-định-phạm-vi-bài-toán)
  - [1.4 Kế hoạch thực hiện đồ án](#14-kế-hoạch-thực-hiện-đồ-án)
- [CHƯƠNG 2. NGHIÊN CỨU TÀI LIỆU VÀ CÔNG NGHỆ](#chương-2-nghiên-cứu-tài-liệu-và-công-nghệ)
  - [2.1 Nghiên cứu tài liệu các hệ thống quản trị nhà hàng (F&B)](#21-nghiên-cứu-tài-liệu-các-hệ-thống-quản-trị-nhà-hàng-fb)
  - [2.2 Nghiên cứu tài liệu kỹ thuật nền tảng](#22-nghiên-cứu-tài-liệu-kỹ-thuật-nền-tảng)
- [CHƯƠNG 3. ĐỀ XUẤT VÀ LỰA CHỌN GIẢI PHÁP](#chương-3-đề-xuất-và-lựa-chọn-giải-pháp)
  - [3.1 So sánh và lựa chọn công nghệ](#31-so-sánh-và-lựa-chọn-công-nghệ)
  - [3.2 Kiến trúc tổng thể của hệ thống](#32-kiến-trúc-tổng-thể-của-hệ-thống)
- [CHƯƠNG 4. PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG](#chương-4-phân-tích-và-thiết-kế-hệ-thống)
  - [4.1 Phân tích yêu cầu chức năng và phi chức năng](#41-phân-tích-yêu-cầu-chức-năng-và-phi-chức-năng)
  - [4.2 Mô hình Use Case](#42-mô-hình-use-case)
  - [4.3 Thiết kế Cơ sở dữ liệu (ERD & Data Dictionary)](#43-thiết-kế-cơ-sở-dữ-liệu-erd--data-dictionary)
  - [4.4 Thiết kế Sơ đồ tuần tự (Sequence Diagram)](#44-thiết-kế-sơ-đồ-tuần-tự-sequence-diagram)
  - [4.5 Thiết kế giao diện người dùng (UI/UX) và RESTful API](#45-thiết-kế-giao-diện-người-dùng-uiux-và-restful-api)
- [CHƯƠNG 5. CÀI ĐẶT VÀ ĐÁNH GIÁ KẾT QUẢ](#chương-5-cài-đặt-và-đánh-giá-kết-quả)
  - [5.1 Hiện thực hóa giải pháp (Implementation)](#51-hiện-thực-hóa-giải-pháp-implementation)
  - [5.2 Kịch bản kiểm thử (Test Cases Matrix)](#52-kịch-bản-kiểm-thử-test-cases-matrix)
  - [5.3 Đánh giá kết quả và hướng phát triển](#53-đánh-giá-kết-quả-và-hướng-phát-triển)

---

## CHƯƠNG 1. XÁC ĐỊNH BÀI TOÁN NGHIÊN CỨU VÀ ỨNG DỤNG

### 1.1 Đề xuất ý tưởng
Ngành kinh doanh dịch vụ ăn uống (F&B) tại Việt Nam đang chứng kiến sự tăng trưởng vượt bậc nhưng đồng thời phải đối mặt với áp lực tối ưu hóa chi phí vận hành và nâng cao trải nghiệm khách hàng. Trong mô hình nhà hàng truyền thống, các công việc như ghi chép thực đơn trên giấy, nhân viên chạy bàn thủ công vào bếp báo món, tính tiền bằng máy tính bỏ túi thường xuyên dẫn đến các sai sót: nhầm món, trễ đơn, thất thoát doanh thu và khó kiểm soát công suất bàn ăn vào các khung giờ cao điểm.

Đề tài **"Thiết kế và xây dựng ứng dụng quản lý nhà hàng"** ra đời nhằm số hóa toàn diện quy trình vận hành nhà hàng thông qua mô hình ứng dụng web hiện đại chia tách phân hệ khách hàng và phân hệ nghiệp vụ nội bộ (POS / Thu ngân / Quản trị viên).

### 1.2 Phân tích nhu cầu, ứng dụng và tầm ảnh hưởng
- **Nhu cầu của Khách hàng:** Cần xem thực đơn trực quan với hình ảnh món ăn chất lượng cao, phân loại món theo chế độ ăn (món chay, món cay), chủ động đặt bàn trước theo khung giờ và khu vực mong muốn, tra cứu đơn hàng minh bạch mà không phải chờ đợi nhân viên.
- **Nhu cầu của Nhân viên phục vụ / Thu ngân:** Cần sơ đồ bàn trực quan theo thời gian thực (bàn nào trống, bàn nào đang có khách, bàn nào đã được đặt trước), công cụ POS gọi món nhanh tại bàn bằng vài cú click chuột, tự động tính tổng tiền kèm chiết khấu và hỗ trợ chuyển khoản VietQR tự động.
- **Nhu cầu của Nhà quản lý:** Cần Dashboard thống kê tổng quan doanh thu tức thời trong ngày, biểu đồ xu hướng doanh thu 7 ngày qua, danh sách top 5 món bán chạy nhất để lập kế hoạch nhập nguyên liệu, dễ dàng cập nhật giá và tình trạng món ăn.

### 1.3 Định nghĩa và xác định phạm vi bài toán
Hệ thống được giới hạn trong phạm vi quản lý hoạt động nội bộ và tương tác khách hàng của một nhà hàng quy mô vừa và lớn với các phân hệ:
1. **Phân hệ Khách hàng (Customer Portal - Web Public):** Khám phá thực đơn, giỏ hàng trực tuyến, đặt bàn theo khu vực (Sân vườn, Máy lạnh, VIP), tra cứu lịch sử và trạng thái bằng SĐT hoặc mã đơn.
2. **Phân hệ Phục vụ & Thu ngân (Staff / POS Portal):** Sơ đồ bàn tương tác trực quan, mở bàn gọi món, gửi đơn sang bếp, cập nhật trạng thái món ăn, xuất hóa đơn tạm tính và thanh toán.
3. **Phân hệ Quản trị viên (Admin Portal):** Quản lý thực đơn (CRUD món ăn, danh mục, hình ảnh), quản lý bàn ăn & sức chứa, quản lý duyệt đặt bàn, thống kê doanh thu và báo cáo biểu đồ.

### 1.4 Kế hoạch thực hiện đồ án
| Tuần | Nội dung công việc | Đầu ra (Deliverables) |
| :--- | :--- | :--- |
| **Tuần 1 - 3** | Khảo sát bài toán, xác định yêu cầu chức năng & phi chức năng, lập đề cương chi tiết | Đặc tả yêu cầu phần mềm (SRS) |
| **Tuần 4 - 6** | Thiết kế kiến trúc, mô hình Use Case, Class Diagram, thiết kế CSDL (ERD) và API Endpoints | Bản thiết kế hệ thống, Mockup UI |
| **Tuần 7 - 11** | Cài đặt Backend: Spring Boot 3, Spring Security, JPA/Hibernate, CSDL H2 & MySQL, REST APIs | Backend services, Swagger Docs |
| **Tuần 12 - 14**| Cài đặt Frontend: ReactJS, Vite, Tailwind CSS, kết nối API qua Axios, State Management | Frontend web application |
| **Tuần 15 - 16**| Kiểm thử tích hợp (Integration Test), kiểm thử kịch bản người dùng (Test Cases), tinh chỉnh UI | Bảng kết quả kiểm thử, hoàn thiện mã nguồn |
| **Tuần 17 - 18**| Viết báo cáo đồ án Project 3, chuẩn bị slide trình bày và video demo nộp hội đồng | Báo cáo hoàn chỉnh, Slide thuyết trình |

---

## CHƯƠNG 2. NGHIÊN CỨU TÀI LIỆU VÀ CÔNG NGHỆ

### 2.1 Nghiên cứu tài liệu các hệ thống quản trị nhà hàng (F&B)
Hệ thống nghiên cứu các giải pháp thương mại tiêu biểu trên thị trường như KiotViet, CukCuk (MISA), Ocha POS để rút ra các ưu điểm và tối ưu hóa cho đồ án:
- Điểm mạnh cần kế thừa: Quản lý theo sơ đồ bàn ăn trực quan; Phân loại nhóm món ăn rõ ràng; Hỗ trợ thanh toán mã QR chuyển khoản nhanh (VietQR chuẩn NAPAS).
- Điểm cải tiến trong đồ án: Tích hợp cổng đặt bàn trực tuyến kết hợp chọn bàn theo khu vực dành cho khách hàng bên ngoài mà không cần cài ứng dụng di động; kiến trúc Web hiện đại Single Page Application (SPA) phản hồi tức thì.

### 2.2 Nghiên cứu tài liệu kỹ thuật nền tảng
- **Kiến trúc RESTful API:** Tuân thủ các nguyên tắc thiết kế REST (Representational State Transfer), chuẩn hóa định dạng dữ liệu trao đổi bằng JSON, sử dụng các mã HTTP Status codes (200 OK, 201 Created, 400 Bad Request, 401 Unauthorized, 404 Not Found, 500 Internal Server Error).
- **Cơ chế xác thực phân quyền stateless với JSON Web Token (JWT):** Token được ký bằng thuật toán HMAC-SHA256, chứa thông tin Subject (username), Role (`ROLE_ADMIN`, `ROLE_STAFF`, `ROLE_CUSTOMER`), thời hạn hiệu lực (TTL) giúp hệ thống mở rộng linh hoạt mà không cần lưu phiên tại Server Session.
- **Spring Data JPA & Hibernate:** ORM hàng đầu của Java, tự động ánh xạ quan hệ thực thể, tối ưu truy vấn thông qua JPQL/HQL và phân trang dữ liệu (Pagination).

---

## CHƯƠNG 3. ĐỀ XUẤT VÀ LỰA CHỌN GIẢI PHÁP

### 3.1 So sánh và lựa chọn công nghệ
#### Frontend: ReactJS kết hợp Vite và Tailwind CSS
- **Lý do lựa chọn ReactJS:** Thư viện giao diện người dùng phổ biến nhất thế giới với hệ sinh thái component khổng lồ, Virtual DOM tối ưu hiệu năng hiển thị sơ đồ bàn ăn và giỏ hàng.
- **Vite:** Công cụ đóng gói (bundler) thế hệ mới siêu nhanh dựa trên ES Modules bản địa của trình duyệt, tốc độ HMR (Hot Module Replacement) dưới 50ms so với Create React App (Webpack) chậm chạp.
- **Tailwind CSS v4:** Utility-first CSS framework giúp xây dựng giao diện hiện đại, responsive, thẩm mỹ cao mà không cần viết các file CSS rườm rà.

#### Backend: Java Spring Boot 3 & Spring Security 6
- **Lý do lựa chọn Java Spring Boot 3:** Framework doanh nghiệp mạnh mẽ, độ ổn định và an toàn bảo mật cao, hệ sinh thái dependency injection (IoC), transaction management tự động và cộng đồng hỗ trợ lớn.
- **Spring Security + JWT:** Đảm bảo bảo vệ tài nguyên API chặt chẽ, hỗ trợ phân quyền theo phương thức HTTP và vai trò người dùng (Role-Based Access Control).

#### Cơ sở dữ liệu: Flyway Migration (V1–V5) với H2 Database & MySQL Profile
- **Flyway Versioned Migration & Hibernate Validate:** Toàn bộ 15 bảng cơ sở dữ liệu được quản lý phiên bản nghiêm ngặt thông qua 5 bản migration (`V1` $\rightarrow$ `V5`) tại `db/migration/`, kết hợp cấu hình `spring.jpa.hibernate.ddl-auto=validate` đảm bảo tính toàn vẹn giữa Entity và Schema.
- **H2 In-Memory Database:** Được cấu hình làm môi trường chạy mặc định và kiểm thử tự động, khởi chạy tức thì và nạp sẵn dữ liệu mẫu qua `DataInitializer`.
- **MySQL Profile:** Cung cấp sẵn file `application-mysql.properties` chuẩn cho phép chuyển đổi sang MySQL Server khi triển khai thực tế chỉ bằng tham số cấu hình (`--spring.profiles.active=mysql`).

### 3.2 Kiến trúc tổng thể của hệ thống
Hệ thống được xây dựng theo mô hình **Client-Server kiến trúc 3 lớp (3-Tier Layered Architecture)**:

```mermaid
graph TD
    subgraph ClientLayer ["Client Layer (Trình duyệt Người dùng)"]
        UI_Customer["Khách Hàng (Customer Portal)"]
        UI_POS["Phục Vụ / Thu Ngân (Staff POS)"]
        UI_Admin["Quản Trị Viên (Admin Dashboard)"]
    end

    subgraph APIGateway ["Giao tiếp Mạng & Bảo mật"]
        Proxy["Vite Dev Proxy / Reverse Proxy"]
        JWT_Filter["JwtAuthenticationFilter & Spring Security"]
    end

    subgraph BackendLayer ["Backend Layer (Java Spring Boot 3)"]
        Controllers["REST Controllers (Auth, Menu, Table, Order, Stats)"]
        Services["Service Layer (Nghiệp vụ tính toán, POS, Checkout)"]
        Repositories["Spring Data JPA Repositories"]
    end

    subgraph DataLayer ["Data Persistence Layer"]
        DB["H2 Database (In-Memory) / MySQL Server"]
    end

    UI_Customer -->|HTTP / JSON| Proxy
    UI_POS -->|HTTP / JSON| Proxy
    UI_Admin -->|HTTP / JSON| Proxy

    Proxy --> JWT_Filter
    JWT_Filter --> Controllers
    Controllers --> Services
    Services --> Repositories
    Repositories --> DB
```

---

## CHƯƠNG 4. PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG

### 4.1 Phân tích yêu cầu chức năng và phi chức năng
#### Yêu cầu chức năng:
1. **Quản lý Thực đơn (Menu Management):** Xem danh sách món ăn, lọc theo danh mục, tìm kiếm theo tên món, xem chi tiết thuộc tính (chay, cay, thời gian chế biến), thêm/sửa/xóa món ăn, bật/tắt trạng thái còn món.
2. **Quản lý Bàn ăn (Table Management):** Xem sơ đồ bàn trực quan theo khu vực, hiển thị trạng thái bàn ăn (Trống, Có khách, Đã đặt), thêm/sửa/xóa thông tin bàn ăn và sức chứa.
3. **Quản lý Đặt bàn (Reservation Management):** Khách hàng đặt bàn trực tuyến chọn ngày, giờ, số người, khu vực; Nhân viên duyệt đặt bàn, gán số bàn cụ thể, tiếp đón khách hoặc hủy đơn.
4. **Quản lý Đơn hàng & POS (Order & POS Management):** Tạo đơn gọi món tại bàn, thêm món vào đơn hiện tại, cập nhật trạng thái chế biến món ăn, áp dụng mã giảm giá / chiết khấu, thanh toán bằng Tiền mặt, Quẹt thẻ POS hoặc Chuyển khoản VietQR.
5. **Báo cáo Thống kê (Dashboard & Analytics):** Thống kê doanh thu ngày hôm nay, số đơn đang phục vụ, tỷ lệ bàn có khách, biểu đồ doanh thu 7 ngày qua, top 5 món ăn bán chạy nhất.

#### Yêu cầu phi chức năng:
- **Thời gian phản hồi:** Thời gian xử lý API < 200ms.
- **Tính tiện dụng (Usability):** Giao diện tương thích cả máy tính và máy tính bảng, thao tác POS nhanh chóng dưới 3 click.
- **Bảo mật:** Mật khẩu được mã hóa bằng thuật toán BCrypt một chiều, API được bảo vệ bằng JWT token.

### 4.2 Mô hình Use Case
```mermaid
flowchart LR
    Customer((Khách hàng))
    Staff((Nhân viên phục vụ))
    Cashier((Thu ngân))
    Admin((Quản trị viên))

    subgraph RestaurantSystem ["Hệ Thống Quản Lý Nhà Hàng Golden Spoon"]
        UC1[Xem Thực Đơn & Tìm Kiếm]
        UC2[Đặt Bàn Trực Tuyến]
        UC3[Tự Đặt Món Vào Giỏ]
        UC4[Tra Cứu Đơn & Bàn Bằng SĐT]
        
        UC5[Xem Sơ Đồ Bàn Trực Quan]
        UC6[Mở Bàn & Gọi Món Tại Chỗ]
        UC7[Cập Nhật Trạng Thái Món Ăn]
        
        UC8[Thanh Toán Hóa Đơn & VietQR]
        UC9[In Hóa Đơn Cho Khách]
        
        UC10[Quản Trị Thực Đơn & Danh Mục]
        UC11[Quản Trị Bàn Ăn & Khu Vực]
        UC12[Duyệt Yêu Cầu Đặt Bàn]
        UC13[Xem Dashboard Thống Kê Doanh Thu]
    end

    Customer --> UC1
    Customer --> UC2
    Customer --> UC3
    Customer --> UC4

    Staff --> UC5
    Staff --> UC6
    Staff --> UC7
    Staff --> UC8

    Cashier --> UC8
    Cashier --> UC9

    Admin --> UC10
    Admin --> UC11
    Admin --> UC12
    Admin --> UC13
    Admin --> UC5
```

### 4.3 Thiết kế Cơ sở dữ liệu (ERD & Data Dictionary)
Hệ thống quản lý schema thông qua **Flyway Migration (`V1` $\rightarrow$ `V5`)** với **15 bảng chuẩn hóa** (chi tiết đặc tả tại [`DATABASE_SCHEMA.md`](DATABASE_SCHEMA.md)):
- **Bảo toàn Snapshot bất biến (`V2`):** Bảng `order_items` lưu trữ `item_name_snapshot` và `unit_price` tại thời điểm đặt món để lịch sử hóa đơn không bị biến đổi khi thực đơn thay đổi giá/tên.
- **Mô hình hóa Phiên phục vụ & Gán bàn (`V3`):** Tách `dining_sessions` và `table_assignments` theo hướng Expand/Contract tương thích ngược với `orders.table_id`.
- **Tách biệt Thanh toán & Lịch sử Audit (`V4`):** Lưu trữ giao dịch độc lập tại `payments`, `payment_transactions` (kèm `idempotency_key`) và ghi vết trạng thái append-only tại `order_status_history`, `order_item_status_history`.
- **Schema Điều phối Bếp KDS (`V5`):** Bổ sung `kitchen_tickets` và `kitchen_ticket_items` phục vụ hàng đợi chế biến tại bếp.

#### Sơ đồ Quan hệ Thực thể (ERD):
```mermaid
erDiagram
    CATEGORIES ||--o{ MENU_ITEMS : "chứa"
    RESTAURANT_TABLES ||--o{ RESERVATIONS : "được yêu cầu"
    RESTAURANT_TABLES ||--o{ TABLE_ASSIGNMENTS : "được gán vào"
    RESERVATIONS ||--o| DINING_SESSIONS : "mở phiên"
    DINING_SESSIONS ||--o{ TABLE_ASSIGNMENTS : "sử dụng bàn"
    DINING_SESSIONS ||--o{ ORDERS : "bao gồm"
    RESTAURANT_TABLES ||--o{ ORDERS : "phục vụ tại (legacy)"
    ORDERS ||--|{ ORDER_ITEMS : "chi tiết món"
    MENU_ITEMS ||--o{ ORDER_ITEMS : "tham chiếu"
    ORDERS ||--o{ PAYMENTS : "thanh toán"
    PAYMENTS ||--|{ PAYMENT_TRANSACTIONS : "giao dịch"
    ORDERS ||--o{ ORDER_STATUS_HISTORY : "lịch sử đơn"
    ORDER_ITEMS ||--o{ ORDER_ITEM_STATUS_HISTORY : "lịch sử món"
    ORDERS ||--o{ KITCHEN_TICKETS : "điều phối bếp"
    KITCHEN_TICKETS ||--|{ KITCHEN_TICKET_ITEMS : "chứa món bếp"
    ORDER_ITEMS ||--o| KITCHEN_TICKET_ITEMS : "chế biến"

    USERS {
        bigint id PK
        varchar username UK
        varchar password
        varchar full_name
        varchar role
        varchar phone
        varchar email
        boolean active
        timestamp created_at
    }

    CATEGORIES {
        bigint id PK
        varchar name
        varchar description
        varchar icon
    }

    MENU_ITEMS {
        bigint id PK
        varchar name
        varchar description
        decimal price
        varchar image_url
        bigint category_id FK
        boolean is_available
        boolean is_spicy
        boolean is_vegetarian
        int preparation_time_minutes
    }

    RESTAURANT_TABLES {
        bigint id PK
        varchar table_number UK
        int capacity
        varchar zone
        varchar status
        varchar notes
    }

    RESERVATIONS {
        bigint id PK
        varchar customer_name
        varchar customer_phone
        varchar customer_email
        int guest_count
        timestamp reservation_time
        bigint table_id FK
        varchar status
        varchar special_requests
        timestamp created_at
    }

    DINING_SESSIONS {
        bigint id PK
        varchar session_code UK
        bigint reservation_id FK
        int guest_count
        varchar status
        timestamp started_at
        timestamp closed_at
        varchar opened_by
        varchar closed_by
    }

    TABLE_ASSIGNMENTS {
        bigint id PK
        bigint dining_session_id FK
        bigint table_id FK
        timestamp assigned_at
        timestamp released_at
        varchar assigned_by
        varchar release_reason
    }

    ORDERS {
        bigint id PK
        varchar order_number UK
        bigint table_id FK
        bigint dining_session_id FK
        varchar order_type
        varchar status
        decimal total_amount
        int discount_percent
        decimal final_amount
        varchar payment_method
        timestamp payment_time
        timestamp created_at
        varchar note
        varchar server_name
    }

    ORDER_ITEMS {
        bigint id PK
        bigint order_id FK
        bigint menu_item_id FK
        varchar item_name_snapshot
        int quantity
        decimal price
        decimal unit_price
        varchar note
        varchar status
    }

    PAYMENTS {
        bigint id PK
        bigint order_id FK
        decimal amount
        varchar currency
        varchar status
        varchar method
        timestamp created_at
        timestamp completed_at
        varchar created_by
    }

    PAYMENT_TRANSACTIONS {
        bigint id PK
        bigint payment_id FK
        varchar provider
        varchar provider_transaction_id
        varchar idempotency_key UK
        decimal amount
        varchar status
        timestamp created_at
    }

    ORDER_STATUS_HISTORY {
        bigint id PK
        bigint order_id FK
        varchar from_status
        varchar to_status
        varchar actor
        timestamp occurred_at
        varchar reason
    }

    ORDER_ITEM_STATUS_HISTORY {
        bigint id PK
        bigint order_item_id FK
        varchar from_status
        varchar to_status
        varchar actor
        timestamp occurred_at
        varchar reason
    }

    KITCHEN_TICKETS {
        bigint id PK
        varchar ticket_number UK
        bigint order_id FK
        varchar status
        timestamp created_at
        timestamp started_at
        timestamp completed_at
    }

    KITCHEN_TICKET_ITEMS {
        bigint id PK
        bigint kitchen_ticket_id FK
        bigint order_item_id UK
        bigint station_id
        varchar status
        timestamp queued_at
        timestamp started_at
        timestamp ready_at
        int priority_score
    }
```

### 4.4 Thiết kế Sơ đồ tuần tự (Sequence Diagram)
#### Quy trình Gọi món tại bàn và Thanh toán POS:
```mermaid
sequenceDiagram
    autonumber
    actor NhânViên as Nhân viên / Thu ngân
    participant POS as Frontend (POS Order)
    participant OrderCtrl as OrderController
    participant OrderSvc as OrderService
    participant SessionRepo as DiningSession & TableAssignment
    participant OrderRepo as Order & StatusHistory
    participant PaymentRepo as Payment & Transaction

    NhânViên ->> POS: Chọn bàn trên sơ đồ và chọn các món ăn
    NhânViên ->> POS: Nhấn [Gửi Bếp & Lưu]
    POS ->> OrderCtrl: POST /api/orders (tableId, items[])
    OrderCtrl ->> OrderSvc: createOrder(request)
    OrderSvc ->> SessionRepo: Mở DiningSession (OPEN), tạo TableAssignment & đổi bàn = OCCUPIED
    OrderSvc ->> OrderRepo: Lưu Order, OrderItems (snapshot tên & giá) + ghi OrderStatusHistory
    OrderSvc -->> POS: Trả về OrderDto (orderNumber: ORD-..., sessionCode: SES-...)
    POS -->> NhânViên: Thông báo tạo đơn thành công, bàn chuyển sang màu Đỏ

    Note over NhânViên,POS: Khi khách kết thúc bữa ăn và yêu cầu thanh toán
    NhânViên ->> POS: Chọn hình thức thanh toán (VietQR / Tiền mặt / Thẻ)
    POS ->> OrderCtrl: POST /api/orders/{id}/checkout (discountPercent, paymentMethod, expectedTotal)
    OrderCtrl ->> OrderSvc: checkout(id, request)
    OrderSvc ->> PaymentRepo: Tạo Payment (SUCCEEDED) & PaymentTransaction (idempotencyKey)
    OrderSvc ->> SessionRepo: Đóng DiningSession (CLOSED), giải phóng TableAssignment & bàn = AVAILABLE
    OrderSvc ->> OrderRepo: Cập nhật Order status = PAID + ghi OrderStatusHistory
    OrderSvc -->> POS: Trả về hóa đơn đã thanh toán thành công
    POS -->> NhânViên: Hiển thị hóa đơn hoàn tất, in phiếu thanh toán
```

### 4.5 Thiết kế giao diện người dùng (UI/UX) và RESTful API
Danh sách các Endpoints chính được phân quyền chặt chẽ qua `SecurityConfig` (Public cho khách hàng, `ROLE_STAFF` / `ROLE_ADMIN` cho nghiệp vụ POS và `ROLE_ADMIN` cho quản trị hệ thống):
| Phương thức | URI Endpoint | Mô tả chức năng | Quyền hạn thực thi |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Đăng nhập hệ thống, sinh JWT Token | Public |
| `POST` | `/api/auth/register` | Tạo tài khoản mới | ROLE_ADMIN |
| `GET` | `/api/categories` | Lấy danh sách tất cả các danh mục | Public |
| `GET` | `/api/menu` | Tìm kiếm, lọc danh sách món ăn theo tiêu chí | Public |
| `POST` | `/api/menu` | Thêm món ăn mới vào thực đơn | ROLE_ADMIN |
| `PATCH` | `/api/menu/{id}/toggle-availability` | Bật/Tắt tình trạng còn món | Staff, Admin |
| `GET` | `/api/tables` | Lấy danh sách sơ đồ bàn ăn theo khu vực | Public |
| `POST` | `/api/reservations` | Khách hàng tạo yêu cầu đặt bàn trực tuyến | Public |
| `GET` | `/api/reservations/lookup` | Khách hàng tra cứu đặt bàn theo số điện thoại | Public |
| `PATCH` | `/api/reservations/{id}/status`| Duyệt, tiếp đón hoặc hủy đơn đặt bàn | Staff, Admin |
| `POST` | `/api/orders/customer` | Khách hàng tự đặt món trực tuyến / tại bàn | Public |
| `POST` | `/api/orders` | Nhân viên POS gọi món; bàn đang có hóa đơn mở thì món vào hóa đơn đó | Staff, Admin |
| `POST` | `/api/orders/{id}/items` | Thêm món vào đơn đang phục vụ của bàn | Staff, Admin |
| `PATCH` | `/api/orders/items/{itemId}/status` | Chuyển trạng thái món từng bước: chờ nấu, đang nấu, đã ra món | Staff, Admin |
| `POST` | `/api/orders/items/{itemId}/cancel` | Hủy hoặc giảm số phần của món đang chờ nấu, bắt buộc ghi lý do | Staff, Admin |
| `POST` | `/api/orders/{id}/checkout` | Thanh toán hóa đơn, lưu giao dịch và giải phóng bàn ăn | Staff, Admin |
| `GET` | `/api/statistics/dashboard` | Thống kê doanh thu, tỷ lệ bàn, top 5 món | ROLE_ADMIN |

---

## CHƯƠNG 5. CÀI ĐẶT VÀ ĐÁNH GIÁ KẾT QUẢ

### 5.1 Hiện thực hóa giải pháp (Implementation)
- **Backend:** Xây dựng bằng Java 21 / Spring Boot 3.3.5 với **14 JPA Entities, 14 Spring Data JPA Repositories, 7 Services, 7 REST Controllers**, phân quyền RBAC 3 tầng (`SecurityConfig`), Global Exception Handler và **5 kịch bản Flyway Migration (`V1`–`V5`)** cho 15 bảng cơ sở dữ liệu. Khởi chạy ổn định tại cổng `8080`.
- **Frontend:** Xây dựng bằng React 19 + Vite + Tailwind CSS v4, bọc bởi `AuthProvider`, `CartProvider`, `ToastProvider` và bảo vệ bởi `ProtectedRoute`, gồm các phân hệ Khách hàng (`/`, `/menu`, `/reservation`, `/tracking`), Đăng nhập (`/login`), POS (`/pos/tables`, `/pos/order`, `/pos/reservations`) và Quản trị (`/admin/dashboard`, `/admin/menu`, `/admin/tables`, `/admin/orders`). Khởi chạy tại cổng `5173`.
- **Cơ chế nạp dữ liệu tự động (`DataInitializer`):** Tự động tạo 2 tài khoản mẫu (`admin`/`staff`), 6 danh mục ẩm thực, 13 món ăn (với tài nguyên ảnh tĩnh nội bộ `/images/menu/*.jpg`), 12 bàn ăn tại 3 khu vực, đơn đặt bàn mẫu và 7 ngày lịch sử hóa đơn đã thanh toán (hóa đơn mẫu không có phiên phục vụ và giao dịch thanh toán đi kèm).

### 5.2 Kịch bản kiểm thử (Test Cases Matrix & Automated Tests)
#### A. Kiểm thử tự động Backend & Database (JUnit 5 / SpringBootTest):
- [`DatabaseMigrationTest`](../backend/src/test/java/com/restaurant/management/database/DatabaseMigrationTest.java): Kiểm định thực thi đầy đủ Flyway `V1` $\rightarrow$ `V5` và sự tồn tại của toàn bộ 15 bảng.
- [`SchemaIntegrityTest`](../backend/src/test/java/com/restaurant/management/database/SchemaIntegrityTest.java): Kiểm định khóa ngoại (FK), ràng buộc duy nhất (Unique) và chống dữ liệu mồ côi.
- [`OrderSnapshotTest`](../backend/src/test/java/com/restaurant/management/service/OrderSnapshotTest.java): Đảm bảo đổi giá/tên trên `MenuItem` không làm sai lệch hóa đơn cũ và chặn thêm món vào đơn đã `PAID`/`CANCELLED`.
- [`DiningSessionMigrationTest`](../backend/src/test/java/com/restaurant/management/database/DiningSessionMigrationTest.java): Kiểm định mở/đóng `DiningSession` và giải phóng `TableAssignment` khi thanh toán hoặc hủy đơn.
- [`PaymentAndHistoryTest`](../backend/src/test/java/com/restaurant/management/service/PaymentAndHistoryTest.java): Kiểm định sinh bản ghi `Payment`, `PaymentTransaction`, chặn thanh toán trùng (idempotency) và ghi vết `OrderStatusHistory` / `OrderItemStatusHistory`.
- [`KitchenSchemaTest`](../backend/src/test/java/com/restaurant/management/database/KitchenSchemaTest.java): Kiểm định ràng buộc toàn vẹn của `KitchenTicket` và `KitchenTicketItem`.
- [`SecurityRbacTest`](../backend/src/test/java/com/restaurant/management/config/SecurityRbacTest.java): Kiểm định phân quyền truy cập API theo 3 vai trò (Guest, `ROLE_STAFF`, `ROLE_ADMIN`), chặn truy cập trái phép vào các API nội bộ và quản trị; dữ liệu gọi món sai định dạng trả HTTP 400.
- [`TableBillingTest`](../backend/src/test/java/com/restaurant/management/service/TableBillingTest.java): Kiểm định mỗi bàn một hóa đơn mở, hủy món có lý do, trạng thái bàn khi còn đơn, và hai máy thao tác cùng lúc không tạo hai hóa đơn hay hai giao dịch.
- [`JwtTokenProviderTest`](../backend/src/test/java/com/restaurant/management/config/JwtTokenProviderTest.java): Kiểm định khóa ký JWT tự sinh khi không cấu hình và giữ nguyên phiên khi có cấu hình.

#### B. Kịch bản kiểm thử chức năng (Functional Test Cases):
| Mã TC | Tên Kịch Bản Kiểm Thử | Dữ Liệu Đầu Vào | Kết Quả Mong Đợi | Kết Quả Thực Tế | Trạng Thái |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **TC01** | Khách hàng xem danh mục và tìm kiếm món ăn | Từ khóa "Bò", lọc "Món Chính" | Danh sách trả về chính xác món Bò Bít Tết Sốt Tiêu | Hiển thị đúng món và đơn giá | **PASSED** |
| **TC02** | Khách hàng đặt bàn trực tuyến | Họ tên, SĐT, Ngày/Giờ, Số người, Khu vực | Tạo đơn trạng thái `PENDING`, trả về mã `RES-...` | Lưu vào CSDL, hiển thị màn hình chúc mừng | **PASSED** |
| **TC03** | Khách hàng tra cứu đặt bàn bằng SĐT | Nhập SĐT "0912345678" | Tìm thấy thông tin đặt bàn của Trần Hoàng Nam | Hiển thị chi tiết ngày giờ và bàn được xếp | **PASSED** |
| **TC04** | Đăng nhập tài khoản Admin | Username: `admin`, Password: `123456` | Trả về JWT Token hợp lệ, mở menu Quản trị | Đăng nhập thành công, mở khóa tính năng Admin | **PASSED** |
| **TC05** | Nhân viên xem sơ đồ bàn và mở đơn gọi món | Chọn Bàn 01 (Trống) -> Thêm món vào bàn | Mở `DiningSession`, bàn chuyển `OCCUPIED`, sinh mã `ORD-...` | Sơ đồ bàn đổi sang màu Đỏ, đơn & lịch sử được lưu | **PASSED** |
| **TC06** | Thu ngân thanh toán hóa đơn bằng VietQR | Bấm [VietQR CK] -> Chọn giảm giá 10% | Lưu `Payment` + `PaymentTransaction`, đóng `DiningSession` | Bàn được giải phóng về `AVAILABLE` (Trống) | **PASSED** |
| **TC07** | Admin xem biểu đồ doanh thu và top món | Truy cập Dashboard | Hiển thị doanh thu hôm nay, biểu đồ cột 7 ngày và top 5 món | Dữ liệu trực quan chính xác | **PASSED** |

#### C. Kiểm toán Giao diện & Trải nghiệm người dùng (UI/UX Audit):
Đã thực hiện kiểm thử tự động trên 11 routes $\times$ 3 kích thước màn hình (`1440x900`, `768x900`, `390x900`) bằng Playwright, axe-core 4.14.0 và Lighthouse 13.6.0 (lưu trữ hơn 40 ảnh chụp thực tế tại [`audit/screenshots/`](../audit/screenshots/) và báo cáo chi tiết tại [`audit/report.md`](../audit/report.md)).

### 5.3 Đánh giá kết quả, hạn chế hiện tại và hướng phát triển
- **Kết quả đã đạt được:**
  - Hoàn thiện kiến trúc Full-Stack (Spring Boot 3 + React 19) với các màn hình nghiệp vụ chạy xuyên suốt từ Đặt bàn $\rightarrow$ Mở bàn/Gọi món $\rightarrow$ Thanh toán $\rightarrow$ Thống kê.
  - Hoàn thiện cơ chế phân quyền bảo mật RBAC đa tầng trên cả Backend (`SecurityConfig` + `SecurityRbacTest`) lẫn Frontend (`ProtectedRoute` + `WorkspaceLayout`).
  - Chuẩn hóa toàn bộ tầng cơ sở dữ liệu với 15 bảng qua Flyway Migration (`V1`–`V5`), bảo toàn snapshot giá/tên món, quản lý phiên ăn (`DiningSession`), tách bạch giao dịch thanh toán và lưu vết lịch sử trạng thái (Audit Trail) có kiểm thử tự động bảo vệ.
  - Hoàn thiện bộ tài liệu đặc tả kiến trúc, nghiệp vụ, sổ tay giải trình codebase và kiểm toán UI/UX.
- **Các hạn chế hiện tại:**
  - **Giao diện Bếp (KDS):** Nhân viên cập nhật trạng thái món ngay trên POS; tầng DB đã có `kitchen_tickets` nhưng chưa có màn hình Kitchen Display (KDS) riêng trên Frontend.
  - **Đồng bộ thời gian thực:** Sơ đồ bàn hiện sử dụng cơ chế polling định kỳ 10 giây (tự động tạm dừng khi ẩn tab), chưa chuyển sang cơ chế đẩy sự kiện qua WebSocket.
- **Hướng phát triển lên Đồ án Tốt nghiệp:**
  - Nghiên cứu và thực nghiệm thuật toán điều phối thứ tự chế biến món trong bếp (Kitchen Scheduling) khi nhiều đơn đến đồng thời (chi tiết tại [`RESEARCH_ALGORITHM.md`](RESEARCH_ALGORITHM.md)).
  - Tích hợp đồng bộ thời gian thực (WebSocket STOMP) cho sơ đồ bàn và màn hình bếp (KDS), kết hợp đánh giá hiệu năng chịu tải thực nghiệm (Redis cache / Message Broker khi có benchmark chứng minh).
