# Quản lý tài khoản Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Admin tạo, sửa, khóa tài khoản nhân viên và đặt lại mật khẩu; khóa hoặc đổi mật khẩu có hiệu lực ngay; hóa đơn ghi đúng người mở và người thu.

**Architecture:** API mới `/api/users` chỉ cho admin, thay cho `/api/auth/register`. Mỗi request đã nạp tài khoản từ database, nên chỉ cần kiểm tra thêm trạng thái khóa và dấu mật khẩu trong token. Không cần cột mới.

**Tech Stack:** Spring Boot 3.3.5, Spring Security, jjwt; React 19, Tailwind 4. Không thêm gì.

**Spec:** mục "Quyết định" bên dưới.

**Thứ tự:** làm thứ 2, sau `2026-12-29-man-hinh-bep.md` vì cần `ROLE_KITCHEN` và `workspaceHome`. Nhánh `feat/quan-ly-tai-khoan` tách từ nhánh đó.

## Quyết định (đề xuất, chờ duyệt)

| # | Quyết định | Căn cứ |
|---|---|---|
| A1 | Chỉ admin quản lý tài khoản; tạo được Admin, Nhân viên, Bếp | [3] quyền tối thiểu |
| A2 | Khóa và mở khóa, không có xóa | [5] có bật/tắt tài khoản; tự chọn không xóa để giữ người thao tác trong lịch sử |
| A3 | Tài khoản bị khóa mất quyền ngay ở request kế tiếp | [3] kiểm tra quyền mỗi request |
| A4 | Đặt lại mật khẩu làm mọi phiên cũ hết hiệu lực | [2] nêu đây là một trong hai cách: hỏi người dùng hoặc tự cắt |
| A5 | Admin không tự khóa, không tự hạ quyền mình | Tự chọn, để luôn còn ít nhất một admin |
| A6 | Mật khẩu mới 8 đến 64 ký tự, không bắt chữ hoa hay ký tự đặc biệt | [1], [4]; **8 thấp hơn mức 15 mà hai nguồn yêu cầu khi không có xác thực hai lớp** |
| A9 | Người mở đơn, gọi thêm, thu tiền lấy từ tài khoản đăng nhập | `BUSINESS_WORKFLOWS.md` mục 7 yêu cầu ghi người thanh toán |
| A7 | Tên đăng nhập không đổi được sau khi tạo | Tự chọn: lịch sử lưu tên đăng nhập |
| A8 | Bỏ `POST /api/auth/register` | Trả token của tài khoản vừa tạo cho admin, không cần thiết |

A6 chọn 8 để nhân viên nhớ được, đây là chỗ chưa đạt chuẩn. Đổi thành 15 cũng chưa đủ theo NIST: còn cần chặn mật khẩu phổ biến và giới hạn số lần thử.

## Lỗi hiện có được sửa kèm

`JwtAuthenticationFilter` không kiểm tra tài khoản đã khóa. Người bị khóa dùng tiếp được tới khi token hết hạn sau 24 giờ. Nếu chỉ thêm kiểm tra khóa thì mở khóa lại sẽ làm token cũ sống lại; đặt lại mật khẩu (A4) là cách chấm dứt hẳn.

POS luôn gửi `serverName: "Nhân viên POS"`, và mở đơn, gọi thêm, thu tiền đều lấy tên này làm người thao tác. Hệ thống hiện không trả lời được "ai thu hóa đơn này".

## Global Constraints

- Không thêm thư viện, bảng, cột, migration.
- Không API nào trả mật khẩu hay mã băm; không ghi mật khẩu ra log.
- Thông báo tiếng Việt; giao diện theo mẫu `TableManagement.jsx`.
- Commit ở máy, không push. Không commit `frontend/package-lock.json`. Không thêm dòng ghi công AI. Không sửa `docs/BAO_CAO_PROJECT_3.md`.

## Review Focus

1. Nhân viên đang mở POS thì bị khóa: thao tác kế tiếp về trang đăng nhập, đăng nhập lại thấy "đã bị khóa". (Task 1, 3)
2. Token phát hành trước khi nâng cấp không có dấu mật khẩu: bị từ chối gọn, không lỗi 500. (Task 1)
3. Tên đăng nhập trùng khác hoa thường hoặc có khoảng trắng đầu cuối; đăng nhập bằng "lan " vào tài khoản "Lan". (Task 2)
4. Admin hạ quyền người khác đang đăng nhập: quyền mới áp dụng ngay, menu cũ còn đến khi đăng nhập lại nhưng API trả 403. (Task 2)
5. Admin đặt lại mật khẩu của chính mình: bị đưa về đăng nhập, đăng nhập được bằng mật khẩu mới. (Task 3)

---

### Task 1: Khóa và đổi mật khẩu có hiệu lực ngay

**Files:**
- Modify: `backend/src/main/java/com/restaurant/management/config/JwtTokenProvider.java`, `config/JwtAuthenticationFilter.java`, `service/AuthService.java`
- Test: Create `backend/src/test/java/com/restaurant/management/config/AccountAccessTest.java`; Modify `config/JwtTokenProviderTest.java`

**Interfaces:**
- Produces: `generateToken(String username, String role, String passwordHash)`; `boolean matchesPassword(String token, String passwordHash)`

- [x] **Step 1: Viết `AccountAccessTest` trượt** (`@SpringBootTest`, MockMvc, đăng nhập thật qua `/api/auth/login`, không dùng `@WithMockUser` vì nó bỏ qua bộ lọc).

| Test | Khẳng định |
|---|---|
| `lockedAccountLosesAccessAtOnce` | token gọi `GET /api/reservations` 200; đặt `active=false` → 401 |
| `newPasswordEndsOldSessions` | đổi mã băm trong database → token cũ 401, token mới 200 |
| `unlockingAfterAPasswordResetKeepsTheOldTokenDead` | khóa, đổi mật khẩu, mở khóa → token cũ vẫn 401 |
| `roleChangeAppliesToTheNextRequest` | nhân viên đổi thành bếp → `GET /api/reservations` 403 |

Thêm vào `JwtTokenProviderTest`: token không có dấu mật khẩu → `matchesPassword` false, không ném lỗi.

- [x] **Step 2: Chạy, xác nhận trượt** ở hai test đầu.
- [x] **Step 3: Sửa.** Token thêm claim `pwd`: 16 ký tự hex đầu của SHA-256 trên mã băm mật khẩu. Không đưa mã băm vào token, vì ai cũng đọc được nội dung token. Bộ lọc chỉ nhận khi `userDetails.isEnabled()` và `matchesPassword(...)`; không đạt thì coi như chưa đăng nhập.
- [x] **Step 4: Chạy toàn bộ `./gradlew test`. Commit** `fix: end sessions of locked accounts and changed passwords`

---

### Task 2: API tài khoản

**Files:**
- Create: `dto/UserDto.java`, `dto/CreateUserRequest.java`, `dto/UpdateUserRequest.java`, `dto/PasswordRequest.java`, `service/UserService.java`, `controller/UserController.java`
- Modify: `repository/UserRepository.java`, `service/AuthService.java`, `controller/AuthController.java`, `config/SecurityConfig.java`
- Delete: `dto/RegisterRequest.java`, `AuthService.register`, `POST /api/auth/register`
- Test: Create `service/UserServiceTest.java`; Modify `config/SecurityRbacTest.java` (`onlyAdminCanCreateAccounts` chuyển sang `/api/users`)

**Interfaces:**
- Produces, đều chỉ admin (dòng `/api/**` hiện có đã chặn):
  - `GET /api/users` → `List<UserDto>`, xếp theo họ tên
  - `POST /api/users` `{username, password, fullName, phone, email, role}` → 201 `UserDto`
  - `PUT /api/users/{id}` `{fullName, phone, email, role}` → `UserDto`
  - `PATCH /api/users/{id}/active?active=true|false` → `UserDto`
  - `PUT /api/users/{id}/password` `{password}` → 204
  - `UserDto`: `id, username, fullName, phone, email, role, active, createdAt`

- [x] **Step 1: Viết test trượt.**

| Test | Khẳng định |
|---|---|
| `createsAnAccountThatCanLogIn` | tạo xong đăng nhập được, đúng vai trò |
| `usernameIsUniqueIgnoringCaseAndSpaces` | có `lan`, tạo `" Lan "` → `BadRequestException` "Tên đăng nhập đã tồn tại" |
| `loginIgnoresCaseAndSpaces` | tài khoản `Lan`, đăng nhập `"lan "` → được |
| `customerRoleIsRejected` | `ROLE_CUSTOMER` hoặc null → `BadRequestException` |
| `adminCannotLockOrDemoteThemself` | cả hai → `BadRequestException`; tự sửa họ tên thì được |
| `resettingThePasswordReplacesIt` | mật khẩu cũ không đăng nhập được, mật khẩu mới được |
| `onlyAdminManagesAccounts` | cả 5 API: chưa đăng nhập 401, nhân viên và bếp 403 |
| `accountResponsesHideThePassword` | JSON không có `password` |
| `badAccountFieldsAreABadRequest` | mật khẩu 7 ký tự, 65 ký tự, tên đăng nhập 51 ký tự, họ tên trống → 400 |

- [x] **Step 2: Chạy, xác nhận trượt.**
- [x] **Step 3: Viết code.** Giới hạn theo cột: tên đăng nhập 50, họ tên 100, điện thoại 20, email 100. Cắt khoảng trắng đầu cuối của tên đăng nhập khi tạo và khi đăng nhập; tìm bằng `findByUsernameIgnoreCase`. Token vẫn mang tên đã lưu. Giới hạn trên của mật khẩu là 64 ký tự và 72 byte, vì BCrypt bỏ qua phần sau byte 72. Người thao tác lấy từ `Authentication`.
- [x] **Step 4: Xóa đường `register` cũ** cùng dòng phân quyền của nó và `authApi.register`. `grep -rn "auth/register" backend frontend/src` phải rỗng.
- [x] **Step 5: Chạy toàn bộ `./gradlew test`. Commit** `feat: add account management api`

---

### Task 3: Trang Tài khoản

**Files:**
- Create: `frontend/src/pages/admin/UserManagement.jsx`, `frontend/src/api/userApi.js`
- Modify: `frontend/src/App.jsx` (`/admin/users`, chỉ admin), `frontend/src/layouts/WorkspaceLayout.jsx` (mục "Tài Khoản Nhân Viên")

- [x] **Step 1: Bảng.**

```text
Tài Khoản Nhân Viên                         [+ Thêm tài khoản]
Họ tên          Tên đăng nhập  Vai trò     Trạng thái   Thao tác
Quản lý (bạn)   admin          Quản lý     Hoạt động    Sửa  Mật khẩu
Lan             lan            Nhân viên   Hoạt động    Sửa  Mật khẩu  Khóa
Bếp Trưởng      kitchen        Bếp         Đã khóa      Sửa  Mật khẩu  Mở khóa
```

  - Dòng của chính mình không có nút Khóa, ô vai trò bị khóa.
  - Khóa phải xác nhận: "Lan sẽ bị đăng xuất ngay". Mở khóa không cần.
  - Form ghi điều kiện mật khẩu ngay dưới ô nhập, có nút hiện mật khẩu, `autocomplete="new-password"`.
  - Hộp đặt lại mật khẩu nhắc: "Báo mật khẩu mới trực tiếp cho nhân viên. Các máy đang đăng nhập sẽ bị đăng xuất."
  - Lỗi hiện trong form và giữ dữ liệu đã nhập. Lỗi tải danh sách có nút thử lại.

- [x] **Step 2: Lỗi nhập liệu bằng tiếng Việt.** Backend trả lỗi dạng `{trường: lỗi}`, còn `axiosClient.js` chỉ đọc `message` nên người dùng thấy "Request failed with status code 400". Khi không có `message`, lấy lỗi đầu tiên trong đối tượng đó.

- [x] **Step 3: Build, lint, thử trên trình duyệt** ở 390, 768, 1024, 1366px:
  - Mật khẩu 7 ký tự: thấy lỗi tiếng Việt.
  - Tạo tài khoản bếp, đăng nhập ở cửa sổ khác, vào thẳng màn hình bếp.
  - Khóa tài khoản đó: màn hình bếp về trang đăng nhập trong 5 giây, đăng nhập lại thấy "đã bị khóa".
  - Đặt lại mật khẩu của chính admin: về đăng nhập, vào được bằng mật khẩu mới.
  - Nhân viên gõ `/admin/users`: bị đưa về sơ đồ bàn.
  - Dùng được bằng bàn phím; bảng không làm trang cuộn ngang.

- [x] **Step 4: Commit** `feat: add the staff accounts page`

---

### Task 4: Ghi đúng người mở đơn và người thu tiền

**Files:**
- Modify: `service/OrderService.java`, `controller/OrderController.java`, `frontend/src/pages/pos/OrderPosPage.jsx` (bỏ `serverName`)
- Test: `service/PaymentAndHistoryTest.java`; cập nhật lời gọi ở các test khác

**Interfaces:**
- Produces: `createOrder(CreateOrderRequest, String actor)`, `addItemsToOrder(Long, List<AddOrderItemRequest>, String actor)`, `checkout(Long, CheckoutRequest, String actor)`, `updateOrderStatus(Long, OrderStatus, String actor)`. Controller truyền `authentication.getName()`; khách tự gọi thì actor là "Đặt món trực tuyến".

- [x] **Step 1: Viết test trượt.** `cashierIsRecordedNotTheWaiter`: `lan` mở đơn, `minh` gọi thêm, `thu` thu tiền → `order.serverName` là `lan`; lịch sử món gọi thêm ghi `minh`; `payment.createdBy`, lịch sử `PAID` và `diningSession.closedBy` ghi `thu`.
- [x] **Step 2: Test qua API.** Gửi `serverName: "Người khác"` với tài khoản `staff` → đơn vẫn ghi `staff`.
- [x] **Step 3: Sửa, chạy toàn bộ test.** `grep -n "getServerName()" OrderService.java` chỉ còn ở phần dựng `OrderDto`.
- [x] **Step 4: Commit** `fix: record who opened and who settled each bill`

---

### Task 5: Tài liệu và kiểm tra cuối

- [x] Cập nhật `ROLE_AND_ACCESS_MATRIX.md`, `ARCHITECTURE.md`, `README.md`; bản ở máy: kịch bản demo, sổ tay. Tìm chỗ còn nhắc `auth/register`.
- [x] Chạy lại toàn bộ test, build, lint và một lượt demo.
- [x] Reviewer độc lập soát nhánh, tập trung vào phân quyền; sửa lỗi Critical và Important. Commit `docs: describe account management`

## Không làm

Màn hình xem người thu và lịch sử (dữ liệu đã có trong database), nhân viên tự đổi mật khẩu, quên mật khẩu qua email, xác thực hai lớp, khóa sau nhiều lần đăng nhập sai, danh sách mật khẩu cấm, lịch sử đổi quyền (cần bảng mới), Keycloak.

## Giới hạn

- Sau khi nâng cấp, mọi người phải đăng nhập lại một lần.
- Hai admin hạ quyền lẫn nhau đúng cùng lúc thì có thể không còn admin nào. Hiếm, chấp nhận.
- Ba tài khoản mẫu vẫn dùng mật khẩu ngắn, chỉ dành cho demo.
- Tài khoản tạo bằng API `register` cũ mà tên có khoảng trắng đầu hoặc cuối sẽ không đăng nhập được nữa. Kiểm tra bảng `users` một lần trên MySQL.

## Thay đổi khi làm

- Thiếu quyền trả 403 kèm lời giải thích. Trước đây trả 401 nên giao diện tự đăng xuất người bị hạ quyền.
- `PUT /api/users/{id}` không gửi `role` thì giữ vai trò hiện tại, để form mở từ trước không trả lại quyền đã thu.
- Bỏ hẳn `serverName` khỏi yêu cầu gọi món.

## Nguồn

1. OWASP, *Authentication Cheat Sheet*: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
2. OWASP, *Forgot Password Cheat Sheet*, mục người dùng đặt lại mật khẩu: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
3. OWASP, *Authorization Cheat Sheet*: https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html
4. NIST, *SP 800-63B-4*, mục 3.1.1.2: https://pages.nist.gov/800-63-4/sp800-63b/authenticators
5. Sapo FnB, *Quản lý trạng thái tài khoản nhân viên*: https://www.sapo.vn/cap-nhat-tinh-nang/quan-ly-trang-thai-tai-khoan-nhan-vien

OWASP không nói thẳng rằng khóa tài khoản phải cắt phiên đang mở; A3 là suy ra từ nguyên tắc kiểm tra quyền mỗi request.
