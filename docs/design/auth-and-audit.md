# Thiết kế & Triển khai Tài khoản, Phân quyền và Nhật ký (Auth & Audit)

**Phụ trách:** Nguyễn Hoàng Nhật Huy  
**Căn cứ:** `US-01`, `US-02`, `US-03`, `NFR-001`, `NFR-002`, `NFR-005`, `NFR-007`, `docs/design/api.md` và các quyết định đã chốt với nhóm.

---

## 1. Thiết kế dữ liệu (`database/auth_audit.sql`)

Toàn bộ khóa chính (`id`) và khóa ngoại (`role_id`, `permission_id`, `actor_user_id`) sử dụng **`BIGINT UNSIGNED`** để khớp với 10 bảng nghiệp vụ H+T (`bluemoon_sql/01_bluemoon_schema.sql`). File đã bổ sung `CREATE DATABASE IF NOT EXISTS bluemoon` và `USE bluemoon;`.

| Bảng | Mục đích | Ràng buộc chính |
|---|---|---|
| `roles` | Danh mục vai trò nội bộ | `id` (`BIGINT UNSIGNED PK`), `code` (`UNIQUE`), `name` |
| `permissions` | Danh mục quyền thao tác chi tiết | `id` (`BIGINT UNSIGNED PK`), `code` (`UNIQUE`), `description` |
| `role_permissions` | Bảng nối nhiều–nhiều giữa vai trò và quyền | `PK (role_id, permission_id)`, FK tới `roles`, `permissions` |
| `users` | Tài khoản đăng nhập nội bộ của Ban quản trị | `id` (`BIGINT UNSIGNED PK`), `username` (`UNIQUE`), `password_hash`, `full_name`, `phone`, `role_id` (FK), `status` (`ACTIVE`/`LOCKED`) |
| `audit_logs` | Nhật ký thao tác quan trọng dùng chung toàn hệ thống | `id` (`BIGINT UNSIGNED PK`), `actor_user_id` (FK), `actor_username`, `action`, `entity_type`, `entity_id`, `summary`, `reason`, `details_json`, `created_at` |

### Ma trận vai trò và quyền đã chốt (3 vai trò – 9 mã quyền)

| Vai trò (`roles.code`) | Quyền được gán (`permissions.code`) |
|---|---|
| `ADMIN` | Toàn bộ 9 quyền (`USER_MANAGE`, `HOUSEHOLD_READ`, `HOUSEHOLD_WRITE`, `RESIDENT_CHANGE_WRITE`, `FEE_CONFIG`, `PAYMENT_RECORD`, `PAYMENT_CANCEL`, `REPORT_VIEW`, `AUDIT_LOG_VIEW`) |
| `RESIDENT_MANAGER` | `HOUSEHOLD_READ`, `HOUSEHOLD_WRITE`, `RESIDENT_CHANGE_WRITE` |
| `FEE_COLLECTOR` | `HOUSEHOLD_READ`, `FEE_CONFIG`, `PAYMENT_RECORD`, `PAYMENT_CANCEL`, `REPORT_VIEW` |

---

## 2. Hợp đồng API, Xác thực và Bảo mật đã triển khai

### 2.1. Danh sách API

| Phương thức | Đường dẫn | Quyền yêu cầu | Ghi chú |
|---|---|---|---|
| `GET` | `/api/health` | Công khai | Kiểm tra kết nối DB |
| `GET` | `/api/auth/csrf` | Công khai | Cấp CSRF token + set cookie `XSRF-TOKEN` |
| `POST` | `/api/auth/login` | Công khai (cần CSRF) | Đăng nhập bằng session + cookie `JSESSIONID` (`HttpOnly`) |
| `POST` | `/api/auth/logout` | Công khai (cần CSRF) | Hủy phiên hiện tại, xóa cookie `JSESSIONID`, xoay vòng CSRF |
| `GET` | `/api/users/me` | Đã đăng nhập | Trả `{ id, username, fullName, phone, role, permissions }` |
| `POST` | `/api/users` | `USER_MANAGE` (`ADMIN`) | Cấp tài khoản nội bộ (`201 Created`) + ghi `audit_logs` |
| `PUT` | `/api/users/me/password` | Đã đăng nhập | Đổi mật khẩu, ghi `audit_logs`, giữ phiên hiện tại & thu hồi phiên khác |
| `GET` | `/api/audit-logs` | `AUDIT_LOG_VIEW` (`ADMIN`) | Xem 50 bản ghi nhật ký mới nhất (chỉ đọc, không có API sửa/xóa) |

### 2.2. CSRF và trình tự gọi từ Frontend (React)

- Endpoint `GET /api/auth/csrf` mở công khai (gọi được trước khi đăng nhập, gửi kèm `credentials: 'include'`), set cookie `XSRF-TOKEN` (`HttpOnly=false`, `Path=/`, `SameSite=Lax`) và trả JSON:
  ```json
  {
    "headerName": "X-XSRF-TOKEN",
    "token": "<csrf-token-string>"
  }
  ```
- **Trình tự gọi:**
  1. Khi khởi động app (hoặc trước thao tác ghi đầu tiên): gọi `GET /api/auth/csrf`.
  2. Gắn header `X-XSRF-TOKEN: <token>` cho mọi request ghi (`POST`, `PUT`, `DELETE`, bao gồm `/api/auth/login` và `/api/auth/logout`).
  3. Ngay sau khi đăng nhập hoặc đăng xuất thành công (backend đã xoay vòng CSRF token): gọi lại `GET /api/auth/csrf` để lấy token mới trước thao tác ghi tiếp theo.
- Thiếu hoặc sai CSRF token → trả `403 Forbidden` với `code: "CSRF_INVALID"`.
- CORS bật `allowCredentials = true` cho `http://localhost:5173`, `http://localhost:4173` và `http://localhost:3000`.

### 2.3. Quản lý phiên và thu hồi phiên khi đổi mật khẩu

- Cookie phiên `JSESSIONID` bật `HttpOnly = true`, `SameSite = Lax`, hết hạn sau 30 phút không hoạt động.
- Đăng nhập thành công gọi `request.changeSessionId()` chống session fixation, lưu `SecurityContext` qua `HttpSessionSecurityContextRepository` và đăng ký phiên vào `UserSessionRegistry`.
- `PUT /api/users/me/password` lưu mật khẩu băm BCrypt và ghi `audit_logs` trong cùng `@Transactional`; **chỉ sau khi transaction CSDL commit thành công** mới thu hồi tất cả các phiên khác của cùng `userId` qua `UserSessionRegistry.revokeOtherSessions(...)` và giữ nguyên phiên hiện tại.
- *(Lưu ý phạm vi triển khai: `UserSessionRegistry` lưu ánh xạ phiên trên bộ nhớ ứng dụng, phù hợp mô hình 1 instance backend của v1.0; khi mở rộng nhiều instance cần chuyển sang Spring Session JDBC/Redis).*

### 2.4. Cấp tài khoản nội bộ (`POST /api/users`)

- Không có đăng ký công khai; chỉ tài khoản có quyền `USER_MANAGE` (`ADMIN`) được gọi.
- Request nhận: `username` (3–50 ký tự, `A-Za-z0-9._`, trim, kiểm tra trùng không phân biệt hoa/thường), `password` (≥ 8 ký tự, không trim), `role` (thuộc 3 vai trò đã chốt), `fullName` (bắt buộc, không rỗng sau trim, tối đa 100 ký tự), `phone` (tùy chọn, tối đa 20 ký tự, rỗng chuẩn hóa thành `null`). Không nhận danh sách `permissions` tùy ý.

---

## 3. Dịch vụ Nhật ký dùng chung (`AuditLogService`)

- Các module nghiệp vụ inject `AuditLogService` và gọi `record(...)` hoặc `recordCancellation(...)` **bên trong method `@Transactional`**.
- `AuditLogService` dùng `@Transactional(propagation = Propagation.MANDATORY)` để đảm bảo thao tác nghiệp vụ và bản ghi `audit_logs` commit/rollback cùng nhau.
- Người thực hiện (`actor_user_id`, `actor_username`) luôn lấy từ `SecurityContextHolder` (phiên đăng nhập hiện tại), không nhận actor tùy ý từ frontend.
- Hủy giao dịch (`PAYMENT_CANCEL`) bắt buộc có `reason` không rỗng.
- Tự động lọc bỏ mọi trường nhạy cảm (`password`, `passwd`, `hash`, `secret`, `token`, `session`, `cookie`) trước khi lưu vào `details_json`. Không cung cấp API sửa/xóa nhật ký.

---

## 4. Trạng thái triển khai

- **Đã hoàn thành và kiểm thử tự động (`./mvnw test` pass):**
  - Chuẩn hóa `database/auth_audit.sql` sang `BIGINT UNSIGNED`, thêm `USE bluemoon;`, 4 tài khoản mẫu dùng BCrypt thật (`admin`, `qlcudan01`, `thuphi01`, `locked01`).
  - Triển khai Entity, Repository, `SecurityConfig` (`@EnableMethodSecurity`, CSRF, CORS `5173`/`4173`/`3000`, chuẩn lỗi JSON `{ code, message, fieldErrors }`), `UserSessionRegistry`, `AuditLogService`, `AuthService`, `UserService`, `AuthController`, `UserController`, `AuditLogController`.
  - Kiểm thử tích hợp toàn bộ luồng (`AuthAndAuditIntegrationTest`): chưa đăng nhập `401`, thiếu CSRF `403 CSRF_INVALID`, sai mật khẩu `401`, tài khoản khóa `403 ACCOUNT_LOCKED`, đăng nhập đúng + cookie `HttpOnly` + `permissions`, cấp tài khoản `201`/trùng `409`, chặn quyền `403`, đổi mật khẩu + thu hồi phiên khác, đăng xuất, xem nhật ký không lộ mật khẩu và CORS `4173`.
- **Tích hợp CSDL với nhóm (Cách A):**
  - Đã đồng bộ `database/auth_audit.sql` khớp với nhánh `feature/database` (`admin` chèn tường minh `id = 1`, toàn bộ 5 cột actor và bảng `lich_su_doi_quan_he` trên `feature/database` đã nối FK tới `users(id)` và `audit_logs(id)`).
  - Thứ tự chạy bộ SQL đầy đủ: `database/auth_audit.sql` → `bluemoon_sql/01_bluemoon_schema.sql` → `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql` → `bluemoon_sql/02_bluemoon_seed_mvp.sql`.