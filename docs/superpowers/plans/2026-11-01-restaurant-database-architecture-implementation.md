# Restaurant Database Architecture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Chuyển database của hệ thống nhà hàng từ schema tự tạo bằng Hibernate sang relational schema có migration version, giữ tương thích với workflow hiện tại và mở đường cho dining session, table assignment, payment, history và kitchen workflow.

**Architecture:** Giữ modular monolith Spring Boot với relational database là source of truth. Triển khai theo migration-first, trước hết bảo toàn core hiện tại, sau đó bổ sung `dining_sessions`, `table_assignments`, payment/history và cuối cùng mới thêm kitchen extension. Các thay đổi database phải được kiểm thử bằng context test và migration test trước khi thay đổi business service lớn.

**Tech Stack:** Spring Boot 3.3.5, Java 23, Spring Data JPA/Hibernate, MySQL, H2 cho test/local, Flyway migrations, Gradle, JUnit 5.

**Spec:** [2026-11-01-restaurant-database-architecture-design.md](../specs/2026-11-01-restaurant-database-architecture-design.md)

## Global Constraints

- Relational database là source of truth cho reservation, dining session, table, order, item và payment.
- Giữ modular monolith; không thêm microservice, event sourcing, Redis, RabbitMQ hoặc Kafka trong plan này.
- Không phá vỡ workflow hiện tại khi chuyển từ `orders.table_id` sang `dining_sessions` và `table_assignments`.
- `order_items` phải giữ price/name snapshot; lịch sử order không được thay đổi khi catalog đổi.
- Current status và status history là hai lớp khác nhau; thay đổi status và history phải cùng transaction.
- Migration phải có version; không tiếp tục dùng `spring.jpa.hibernate.ddl-auto=create-drop` cho schema triển khai.
- Extension schema chỉ được thêm sau khi core migration và compatibility test ổn định.
- Không tạo các bảng delivery, multi-branch, inventory đầy đủ hoặc loyalty khi chưa có use case được chốt.

## Review Focus

- Database mới phải khởi động được từ database rỗng bằng migrations, không phụ thuộc thứ tự entity scan.
- Dữ liệu hiện tại của `orders.table_id` phải migrate được sang session/assignment mà không mất quan hệ bàn.
- Giá và tên món trong order item phải giữ nguyên sau khi menu item hoặc giá catalog thay đổi.
- Double payment, thêm item vào order đã đóng và cập nhật status sai phải bị chặn ở service/database boundary phù hợp.
- Hai thao tác đồng thời nhận cùng bàn hoặc thanh toán cùng order không được tạo trạng thái không nhất quán.

---

### Task 1: Chọn migration runtime và tạo baseline schema

**Files:**
- Modify: `backend/build.gradle`
- Modify: `backend/src/main/resources/application.properties`
- Modify: `backend/src/main/resources/application-mysql.properties`
- Create: `backend/src/main/resources/db/migration/V1__baseline_core_schema.sql`
- Create: `backend/src/test/java/com/restaurant/management/database/DatabaseMigrationTest.java`

**Interfaces:**
- Consumes: các entity/table hiện tại `users`, `categories`, `menu_items`, `restaurant_tables`, `reservations`, `orders`, `order_items`.
- Produces: Flyway-managed schema version `V1`, dùng được cho các migration tiếp theo; application context không còn phụ thuộc vào Hibernate `create-drop`.

- [x] **Step 1: Viết migration test thất bại**

Tạo test chạy Spring context với profile test/database rỗng và assert các bảng core tồn tại qua `JdbcTemplate`: `users`, `roles` hoặc role representation hiện tại, `categories`, `menu_items`, `restaurant_tables`, `reservations`, `orders`, `order_items`, cùng Flyway schema history.

- [x] **Step 2: Chạy test để xác nhận baseline chưa tồn tại**

Run: `gradlew.bat test --tests com.restaurant.management.database.DatabaseMigrationTest`

Expected: FAIL vì Flyway chưa được cấu hình hoặc các bảng chưa được migration tạo.

- [x] **Step 3: Thêm Flyway và migration V1**

Thêm dependency Flyway phù hợp Spring Boot 3.3.5 vào `backend/build.gradle`. Tạo `V1__baseline_core_schema.sql` với khóa chính, foreign key, unique constraint, decimal money columns, timestamp columns và enum/status representation tương thích với entity hiện tại. Không dùng migration để thêm các extension chưa cần.

Cập nhật properties để Flyway chạy, chuyển `spring.jpa.hibernate.ddl-auto` sang `validate` cho profile database được quản lý bằng migration. H2 vẫn được dùng cho test; MySQL profile phải dùng cùng schema contract.

- [x] **Step 4: Chạy test để xác nhận migration pass**

Run: `gradlew.bat test --tests com.restaurant.management.database.DatabaseMigrationTest`

Expected: PASS; Flyway tạo schema từ database rỗng và Hibernate validate không báo thiếu bảng/cột cần thiết.

- [x] **Step 5: Chạy toàn bộ backend test**

Run: `gradlew.bat test`

Expected: PASS hoặc mọi failure được ghi nhận là compatibility issue riêng của baseline, không bỏ qua âm thầm.

- [x] **Step 6: Commit**

```text
git add backend/build.gradle backend/src/main/resources backend/src/test/java/com/restaurant/management/database
git commit -m "feat: manage core database schema with migrations"
```

### Task 2: Bảo toàn price snapshot và làm rõ core order constraints

**Files:**
- Modify: `backend/src/main/java/com/restaurant/management/entity/OrderItem.java`
- Modify: `backend/src/main/java/com/restaurant/management/entity/MenuItem.java`
- Modify: `backend/src/main/java/com/restaurant/management/service/OrderService.java`
- Modify: `backend/src/main/resources/db/migration/V1__baseline_core_schema.sql` only if Task 1 exposes a schema gap; otherwise Create: `backend/src/main/resources/db/migration/V2__order_item_snapshots_and_constraints.sql`
- Create: `backend/src/test/java/com/restaurant/management/service/OrderSnapshotTest.java`

**Interfaces:**
- Consumes: V1 schema and current `OrderService.createOrder`/`addItemsToOrder` flow.
- Produces: an order item stores immutable-at-order-time `item_name_snapshot` and `unit_price`; server calculates totals; closed orders reject new items.

- [x] **Step 1: Viết test đỏ cho snapshot và closed-order guard**

Test các trường hợp:

- Tạo order từ menu item tên/giá ban đầu thì order item lưu tên/giá đó.
- Đổi tên/giá menu item sau khi tạo order không làm thay đổi snapshot.
- Thêm item vào order `PAID` hoặc `CANCELLED` bị từ chối.
- Quantity bằng 0 hoặc âm bị từ chối.

- [x] **Step 2: Chạy test để xác nhận behavior hiện tại chưa đáp ứng đầy đủ**

Run: `gradlew.bat test --tests com.restaurant.management.service.OrderSnapshotTest`

Expected: FAIL ở các assertion về snapshot hoặc closed-order guard nếu source hiện tại chưa có behavior đó.

- [x] **Step 3: Implement snapshot fields, validation và service guard**

Bổ sung fields/mapping cần thiết với naming nhất quán giữa Java và migration. Khi thêm order item, lấy snapshot từ server-side menu item; không nhận price từ client như nguồn tin cậy. Giữ `menu_item_id` nullable về mặt lịch sử chỉ khi cần xử lý menu item bị xóa.

- [x] **Step 4: Tạo migration V2 và kiểm thử schema**

Migration phải thêm các cột snapshot, constraint quantity/amount phù hợp dialect đã chọn và index `order_items(order_id, status)`. Không dùng database trigger cho toàn bộ business workflow nếu service transaction có thể đảm bảo rõ ràng hơn.

- [x] **Step 5: Chạy test chuyên biệt và toàn bộ test**

Run: `gradlew.bat test --tests com.restaurant.management.service.OrderSnapshotTest`; sau đó `gradlew.bat test`.

Expected: PASS.

- [x] **Step 6: Commit**

```text
git add backend/src/main/java backend/src/main/resources/db/migration backend/src/test/java
 git commit -m "feat: preserve order item snapshots and closed order rules"
```

### Task 3: Thêm dining session và table assignment với migration tương thích

**Files:**
- Create: `backend/src/main/java/com/restaurant/management/entity/DiningSession.java`
- Create: `backend/src/main/java/com/restaurant/management/entity/DiningSessionStatus.java`
- Create: `backend/src/main/java/com/restaurant/management/entity/TableAssignment.java`
- Create: `backend/src/main/java/com/restaurant/management/repository/DiningSessionRepository.java`
- Create: `backend/src/main/java/com/restaurant/management/repository/TableAssignmentRepository.java`
- Modify: `backend/src/main/java/com/restaurant/management/entity/Order.java`
- Modify: `backend/src/main/java/com/restaurant/management/entity/Reservation.java`
- Modify: `backend/src/main/java/com/restaurant/management/entity/RestaurantTable.java`
- Create: `backend/src/main/resources/db/migration/V3__add_dining_sessions_and_table_assignments.sql`
- Create: `backend/src/test/java/com/restaurant/management/database/DiningSessionMigrationTest.java`

**Interfaces:**
- Consumes: V1/V2 core schema, current `orders.table_id`, `reservations`, `restaurant_tables`.
- Produces: `dining_sessions`, `table_assignments`, nullable `orders.dining_session_id`, and a compatibility path from legacy order-table relation to assignment history.

- [x] **Step 1: Viết migration/relationship test đỏ**

Test database rỗng có bảng mới và test migration data path: một order cũ gắn table có thể được liên kết tới một dining session/assignment hợp lệ mà không làm mất `table_id` legacy trước khi cleanup.

- [x] **Step 2: Chạy test để xác nhận bảng mới chưa tồn tại**

Run: `gradlew.bat test --tests com.restaurant.management.database.DiningSessionMigrationTest`

Expected: FAIL trước khi V3 được tạo.

- [x] **Step 3: Tạo entity và V3 migration theo expand/contract**

Migration theo thứ tự: tạo bảng `dining_sessions`, `table_assignments`; thêm FK nullable cho orders/reservations; backfill session/assignment cho dữ liệu legacy nếu database deployment có dữ liệu; chỉ sau khi application chuyển sang relation mới và verification pass mới lập kế hoạch xóa `orders.table_id` ở migration riêng.

Project 3 giới hạn một active table assignment/session nếu chưa có use case multi-table. Dùng `version`/optimistic locking cho table hoặc aggregate phù hợp.

- [x] **Step 4: Cập nhật order/reservation service ở mức compatibility**

Order mới phải tham chiếu dining session khi là dine-in. Luồng cũ lấy active order theo table phải truy qua active assignment/session hoặc có adapter tạm thời; không xóa endpoint hiện tại trong cùng task nếu frontend chưa chuyển.

- [x] **Step 5: Chạy migration, service và toàn bộ test**

Run: `gradlew.bat test --tests com.restaurant.management.database.DiningSessionMigrationTest`; sau đó `gradlew.bat test`.

Expected: PASS, không mất quan hệ order-table trong test migration.

- [x] **Step 6: Commit**

```text
git add backend/src/main/java backend/src/main/resources/db/migration backend/src/test/java
git commit -m "feat: model dining sessions and table assignments"
```

### Task 4: Tách payment và thêm status history/audit nền tảng

**Files:**
- Create: `backend/src/main/java/com/restaurant/management/entity/Payment.java`
- Create: `backend/src/main/java/com/restaurant/management/entity/PaymentTransaction.java`
- Create: `backend/src/main/java/com/restaurant/management/entity/OrderStatusHistory.java`
- Create: `backend/src/main/java/com/restaurant/management/entity/OrderItemStatusHistory.java`
- Create: repositories tương ứng dưới `backend/src/main/java/com/restaurant/management/repository/`
- Modify: `backend/src/main/java/com/restaurant/management/service/OrderService.java`
- Create: `backend/src/main/resources/db/migration/V4__add_payments_and_status_history.sql`
- Create: `backend/src/test/java/com/restaurant/management/service/PaymentAndHistoryTest.java`

**Interfaces:**
- Consumes: `Order`, `OrderItem`, current checkout flow, V3 dining session relation.
- Produces: payment records independent of order current status; append-only status history written in same service transaction as status changes.

- [x] **Step 1: Viết test đỏ**

Test:

- Checkout thành công tạo payment/payment transaction và chuyển order sang `PAID`.
- Checkout lặp lại không tạo payment thành công thứ hai.
- Order status change tạo history gồm from/to/actor/time.
- Item status change tạo item history.
- Lỗi giữa status update và history không được commit một nửa.

- [x] **Step 2: Chạy test xác nhận behavior chưa có**

Run: `gradlew.bat test --tests com.restaurant.management.service.PaymentAndHistoryTest`

Expected: FAIL vì payment/history entities và transaction behavior chưa tồn tại.

- [x] **Step 3: Implement entities, repositories và transactional service behavior**

Dùng `@Transactional` cho checkout/status transition. Dùng unique/idempotency rule phù hợp để chặn duplicate successful payment. Không lưu thông tin thẻ hoặc secret provider payload nhạy cảm trực tiếp trong database.

- [x] **Step 4: Tạo V4 migration**

Tạo `payments`, `payment_transactions`, `order_status_history`, `order_item_status_history` với FK, amount decimal, status, timestamps, indexes theo aggregate id/time và unique constraint cần cho idempotency.

- [x] **Step 5: Chạy test chuyên biệt và toàn bộ test**

Run: `gradlew.bat test --tests com.restaurant.management.service.PaymentAndHistoryTest`; sau đó `gradlew.bat test`.

Expected: PASS.

- [x] **Step 6: Commit**

```text
git add backend/src/main/java backend/src/main/resources/db/migration backend/src/test/java
git commit -m "feat: separate payments and record status history"
```

### Task 5: Kitchen schema tối thiểu cho workflow và extension scheduling

**Files:**
- Create: `backend/src/main/java/com/restaurant/management/entity/KitchenTicket.java`
- Create: `backend/src/main/java/com/restaurant/management/entity/KitchenTicketItem.java`
- Create: repositories tương ứng.
- Create: `backend/src/main/resources/db/migration/V5__add_kitchen_ticket_schema.sql`
- Create: `backend/src/test/java/com/restaurant/management/database/KitchenSchemaTest.java`

**Interfaces:**
- Consumes: `Order`/`OrderItem` và V4 history boundaries.
- Produces: kitchen ticket/item relation có queued/started/ready timestamps, không biến broker hoặc scheduling algorithm thành source of truth.

- [x] **Step 1: Viết test đỏ cho kitchen schema**

Assert mỗi kitchen ticket item liên kết đúng một order item, có thể query queue theo status/queued time, và không có kitchen ticket item trỏ sang order item thuộc order khác.

- [x] **Step 2: Chạy test xác nhận schema chưa có**

Run: `gradlew.bat test --tests com.restaurant.management.database.KitchenSchemaTest`

Expected: FAIL trước V5.

- [x] **Step 3: Tạo V5 migration và entity mapping**

Tạo `kitchen_tickets`, `kitchen_ticket_items`; giữ station/priority/scheduler metadata nullable hoặc để extension migration sau khi khảo sát xác nhận nhiều station. Không thêm Redis/Kafka/RabbitMQ dependency.

- [x] **Step 4: Chạy test chuyên biệt và toàn bộ test**

Run: `gradlew.bat test --tests com.restaurant.management.database.KitchenSchemaTest`; sau đó `gradlew.bat test`.

Expected: PASS.

- [x] **Step 5: Commit**

```text
git add backend/src/main/java backend/src/main/resources/db/migration backend/src/test/java
git commit -m "feat: add relational kitchen ticket schema"
```

### Task 6: Migration verification, documentation và schema handoff

**Files:**
- Create: `backend/src/test/java/com/restaurant/management/database/SchemaIntegrityTest.java`
- Modify: `docs/DOMAIN_MODEL.md`
- Modify: `docs/ARCHITECTURE.md`
- Modify: `docs/ROADMAP.md`
- Create: `docs/DATABASE_SCHEMA.md`
- Modify: `README.md` if setup instructions change.

**Interfaces:**
- Consumes: V1–V5 migrations and all entity mappings.
- Produces: documented schema contract, reproducible local setup, and regression coverage for migration ordering/constraints.

- [ ] **Step 1: Viết schema integrity tests**

Test database rỗng chạy toàn bộ migration; assert Flyway version, FK quan trọng, unique order/reservation/session code, decimal money columns, indexes chính và `ddl-auto=validate`.

- [ ] **Step 2: Chạy test để kiểm tra các gap**

Run: `gradlew.bat test --tests com.restaurant.management.database.SchemaIntegrityTest`

Expected: PASS nếu các task trước hoàn tất; nếu fail phải sửa migration/entity contract, không tắt validation.

- [ ] **Step 3: Cập nhật tài liệu**

Bổ sung vào `DATABASE_SCHEMA.md`: module, bảng, quan hệ, lifecycle, migration policy, backup/restore tối thiểu, local H2/MySQL profile và cách thêm migration. Cập nhật domain/architecture/roadmap để phản ánh current implementation, không mô tả kitchen/payment/history là current trước khi task tương ứng đã hoàn tất.

- [ ] **Step 4: Chạy verification cuối**

Run: `gradlew.bat clean test`; kiểm tra `git diff --check`; kiểm tra mọi relative Markdown link trong docs.

Expected: test pass, không có whitespace error, không có link nội bộ hỏng.

- [ ] **Step 5: Commit**

```text
git add backend README.md docs
git commit -m "docs: document database schema and migration policy"
```

## Gaps cần chốt trước hoặc trong implementation

1. Database triển khai chính là MySQL hay PostgreSQL; plan hiện tại giữ MySQL vì repository đã có connector/config.
2. Có cần giữ H2 cho runtime demo hay chỉ dùng H2 cho test.
3. Java enum sẽ lưu dạng `VARCHAR` hay bảng lookup; plan mặc định dùng `VARCHAR` ổn định với migration.
4. Một order có bắt buộc `dining_session` không, hay cho phép null cho public/takeaway.
5. Chính sách soft delete cho menu/table/user.
6. Có cần audit log full payload hay chỉ status history cho Project 3.
7. Migration dữ liệu hiện tại chỉ cần cho local/demo hay phải hỗ trợ database đã có dữ liệu thật.

Nếu chưa có quyết định khác, implementer dùng các default sau: MySQL là deployment target, H2 chỉ cho test/local, status lưu `VARCHAR`, `dining_session_id` nullable cho backward compatibility, và chỉ giữ history của các aggregate có workflow thực sự cần audit.
