# Quản lý danh mục Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Admin thêm, sửa, xóa danh mục món ngay trong trang Thực đơn mà không làm mất món.

**Architecture:** API danh mục đã có đủ thêm, sửa, xóa. Plan này sửa lỗi xóa lan sang món, chặn tên trùng, rồi thêm một hộp thoại vào trang Thực đơn.

**Tech Stack:** Spring Boot 3.3.5, JPA; React 19, Tailwind 4. Không thêm gì.

**Spec:** mục "Quyết định" bên dưới.

**Thứ tự:** làm thứ 4. Gần như không phụ thuộc ba plan kia, chỉ dùng chung một sửa nhỏ ở `axiosClient.js`. Nhánh `feat/quan-ly-danh-muc`.

## Quyết định (đề xuất, chờ duyệt)

| # | Quyết định | Căn cứ |
|---|---|---|
| C1 | Danh mục còn món thì không xóa được | [1], [2] |
| C2 | Muốn xóa thì chuyển món sang danh mục khác trước, bằng form sửa món hiện có | [2] |
| C3 | Tên không được trùng, không phân biệt hoa thường và khoảng trắng đầu cuối | Tự chọn |
| C4 | Đặt trong trang Thực đơn, không thêm trang riêng | Tự chọn: danh mục chỉ dùng cùng món |
| C5 | Sửa được tên và mô tả; `icon` giữ nguyên giá trị cũ | Không màn hình nào dùng `icon` |

## Lỗi hiện có được sửa kèm

`Category.menuItems` khai báo `cascade = CascadeType.ALL`, nên `DELETE /api/categories/{id}` xóa luôn mọi món bên trong. Món đã từng bán thì database chặn và trả lỗi 500; danh mục toàn món chưa bán thì **mất hết món mà không báo**. Hiện chưa màn hình nào gọi API này, nên phải sửa trước khi có nút Xóa.

## Global Constraints

- Không thêm thư viện, bảng, cột, migration.
- Thông báo tiếng Việt; giao diện theo phong cách trang Thực đơn (tím, `rounded-xl`).
- Commit ở máy, không push. Không commit `frontend/package-lock.json`. Không thêm dòng ghi công AI. Không sửa `docs/BAO_CAO_PROJECT_3.md`.

## Review Focus

1. Xóa danh mục toàn món chưa bán: bị từ chối, món còn nguyên. (Task 1)
2. Đổi tên chỉ khác hoa thường (`món chính` → `Món Chính`): được, không báo trùng với chính nó. (Task 1)
3. Xóa đúng danh mục đang lọc trên trang: bộ lọc về "Tất cả danh mục", không hiện danh sách trống khó hiểu. (Task 2)
4. Sửa tên: danh mục giữ nguyên `icon` và mô tả. (Task 2)
5. Đổi tên danh mục khi đang xem: cột danh mục của các món cập nhật theo. (Task 2)

---

### Task 1: Chặn xóa lan và tên trùng

**Files:**
- Modify: `backend/src/main/java/com/restaurant/management/entity/Category.java` (bỏ `cascade`), `service/CategoryService.java`, `repository/CategoryRepository.java`, `repository/MenuItemRepository.java`, `dto/CategoryDto.java`
- Test: Create `backend/src/test/java/com/restaurant/management/service/CategoryServiceTest.java`; Modify `config/SecurityRbacTest.java`

**Interfaces:**
- Produces: `long countByCategoryId(Long categoryId)`; `boolean existsByNameIgnoreCase(String name)`; `boolean existsByNameIgnoreCaseAndIdNot(String name, Long id)`. API giữ nguyên đường dẫn.

- [x] **Step 1: Viết test trượt.**

| Test | Khẳng định |
|---|---|
| `categoryWithDishesCannotBeDeleted` | `BadRequestException` có "còn 2 món"; hai món chưa bán vẫn còn trong database |
| `emptyCategoryCanBeDeleted` | danh mục mất, số món toàn hệ thống không đổi |
| `duplicateNameIsRejected` | có "Lẩu", tạo `" lẩu "` → `BadRequestException` |
| `renamingToItsOwnNameIsAllowed` | đổi "lẩu" thành "Lẩu" ở cùng danh mục → được |
| `onlyAdminChangesCategories` | POST, PUT, DELETE: chưa đăng nhập 401, nhân viên 403 |
| `tooLongCategoryNameIsABadRequest` | tên 101 ký tự → 400 |

- [x] **Step 2: Chạy `./gradlew test --tests "*CategoryServiceTest"`, xác nhận trượt.** Test đầu phải trượt vì món bị xóa thật. Nếu test dùng `@Transactional` thì phải `flush()` và `clear()` EntityManager sau khi tạo món; không làm vậy thì danh sách món trong bộ nhớ vẫn rỗng, cascade không chạy và test trượt sai lý do.
- [x] **Step 3: Sửa.**
  - Bỏ `cascade` là sửa gốc; kiểm tra trong `deleteCategory` để có thông báo rõ: "Danh mục còn {n} món, hãy chuyển món sang danh mục khác trước".
  - Cắt khoảng trắng tên khi tạo và sửa. Trùng: "Danh mục này đã có".
  - `CategoryDto`: `@Size` 100 cho tên, 255 cho mô tả.
- [x] **Step 4: Chạy toàn bộ `./gradlew test`.** Bỏ `cascade` không được làm hỏng dữ liệu mẫu.
- [x] **Step 5: Commit** `fix: stop category deletion from removing dishes`

---

### Task 2: Hộp thoại Danh mục

**Files:**
- Create: `frontend/src/components/CategoryModal.jsx`
- Modify: `frontend/src/api/menuApi.js` (`updateCategory(id, data)`), `frontend/src/pages/admin/MenuManagement.jsx`

**Interfaces:**
- Consumes: `axiosClient` đọc được lỗi dạng `{trường: lỗi}` (plan tài khoản, Task 3 Step 2). Làm plan này trước thì đưa bước đó sang đây.
- Produces: `CategoryModal({ categories, onClose, onChanged })`; `onChanged(deletedId?)` để trang tải lại danh mục và món

- [x] **Step 1: Hộp thoại**, mở bằng nút "Danh mục" cạnh "Thêm Món Ăn Mới".

```text
Danh mục món
Tên [____________]  Mô tả [____________]  [Thêm]
Món Khai Vị     3 món   Sửa   Xóa (khóa)
Món Chính       3 món   Sửa   Xóa (khóa)
Món Chay        0 món   Sửa   Xóa
Chỉ xóa được danh mục không còn món.
```

  - Sửa ngay trên dòng: Lưu và Bỏ. Khi lưu gửi kèm `icon` cũ.
  - Xóa phải xác nhận ngay trên dòng, nêu tên danh mục.
  - `required`, `maxLength` 100 và 255. Lỗi hiện trong hộp thoại, giữ chữ đã gõ.
  - Khóa nút khi đang gửi; Esc đóng; nút xóa có `aria-label` kèm tên.

- [x] **Step 2: `MenuManagement`.** Sau mỗi thay đổi tải lại danh mục và món. Danh mục đang lọc bị xóa thì về "Tất cả danh mục". Form thêm món không giữ `categoryId` đã xóa.

- [x] **Step 3: Build, lint, thử trên trình duyệt** ở 390, 768, 1024, 1366px:
  - Thêm danh mục → có ngay trong form thêm món, POS và trang thực đơn của khách.
  - Đổi tên → cột danh mục của món đổi theo.
  - Chuyển hết món khỏi một danh mục rồi xóa được.
  - Hai tab: tab B thêm món vào danh mục trống, tab A xóa → báo lỗi, món còn.
  - Dùng được bằng bàn phím.

- [x] **Step 4: Commit** `feat: manage categories from the menu page`

---

### Task 3: Tài liệu và kiểm tra cuối

- [x] Cập nhật `DOMAIN_MODEL.md` và phần nào nhắc quản lý danh mục; bản ở máy: kịch bản demo, sổ tay.
- [x] Chạy lại toàn bộ test, build, lint. Reviewer độc lập soát nhánh; sửa lỗi Critical và Important. Commit `docs: describe category management`

## Không làm

Sắp xếp thứ tự danh mục (cần cột mới), danh mục con, chọn icon, chuyển nhiều món một lúc, ẩn danh mục trống ở trang khách.

## Giới hạn

- Danh mục mới chưa có món vẫn hiện ở trang khách với số (0).
- Tên trùng chỉ được chặn trong code, hai admin tạo cùng lúc vẫn có thể trùng.
- Đổi tên danh mục đang bị ẩn trên màn hình bếp thì danh mục đó hiện lại, vì lựa chọn ẩn lưu theo tên.

## Nguồn

1. Zii, *How to delete categories*: https://support.ziicloud.com/knowledge-base/ziipsi-how-to-delete-categories/
2. Platter, *Managing categories*: https://intercom.help/platter-management-inc/en/articles/12972432-managing-categories

Hai nguồn là hãng phần mềm nhỏ. Chưa tìm được tài liệu của KiotViet hay CUKCUK về việc này.
