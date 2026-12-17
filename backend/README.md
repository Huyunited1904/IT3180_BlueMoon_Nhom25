# BlueMoon Backend (Spring Boot)

## 1. Công nghệ và yêu cầu môi trường
- **Java:** JDK 17 (LTS)
- **Framework:** Spring Boot `4.1.2` (Spring Security, Spring Data JPA / Hibernate, Spring Web MVC, Validation)
- **Database:** MySQL 8.0 (cài trực tiếp hoặc chạy qua Docker)
- **Công cụ build & test:** Maven Wrapper (`./mvnw` / `mvnw.cmd`) đi kèm trong thư mục `backend/`

## 2. Thứ tự chạy script SQL (theo Cách A đã thống nhất với nhóm)
1. Đảm bảo MySQL 8.0.16+ đang chạy (nếu dùng Docker: `docker start bluemoon-mysql`) và dùng database mới trống.
2. Nếu chỉ chạy/kiểm thử riêng module Auth & Audit, nạp script `../database/auth_audit.sql`:
   ```bash
   mysql -u root -p --default-character-set=utf8mb4 < ../database/auth_audit.sql
   ```
3. Khi chạy đầy đủ toàn bộ CSDL ghép với nhánh `feature/database` (H+T đã nối FK tới `users(id)` và `audit_logs(id)`), chạy đúng thứ tự từ thư mục gốc repo:
   1. `database/auth_audit.sql`
   2. `bluemoon_sql/01_bluemoon_schema.sql`
   3. `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql`
   4. `bluemoon_sql/02_bluemoon_seed_mvp.sql`
   5. `bluemoon_sql/bluemoon_test.sql` *(chỉ chạy trên DB kiểm thử)*
   > Lưu ý: Không chạy lại `database/auth_audit.sql` trên DB đã có tài khoản vì script chèn `admin` với `id = 1` tường minh và cập nhật mật khẩu mẫu.

### Tài khoản mẫu kiểm thử nội bộ (mật khẩu chung: `BlueMoon@123`)
> Chỉ dùng cho môi trường dev/kiểm thử nội bộ, không dùng cho production.

| Username | Vai trò | Trạng thái | Mục đích kiểm thử |
|---|---|---|---|
| `admin` (`id = 1`) | `ADMIN` | `ACTIVE` | Đủ 9 quyền (cấp tài khoản, xem nhật ký...) |
| `qlcudan01` | `RESIDENT_MANAGER` | `ACTIVE` | Quyền cư dân; bị chặn `403` ở API quản trị/thu phí |
| `thuphi01` | `FEE_COLLECTOR` | `ACTIVE` | Quyền thu phí; bị chặn `403` ở API quản trị tài khoản |
| `locked01` | `RESIDENT_MANAGER` | `LOCKED` | Kiểm thử từ chối đăng nhập tài khoản bị khóa (`403 ACCOUNT_LOCKED`) |

## 3. Cấu hình kết nối trên máy cá nhân
1. Sao chép file mẫu:
   - Từ `src/main/resources/application-local.properties.example`
   - Thành `src/main/resources/application-local.properties`
2. Cập nhật `spring.datasource.url`, `username`, `password` theo MySQL trên máy bạn.
   > File `application-local.properties` nằm trong `.gitignore`; tuyệt đối không commit mật khẩu thật lên Git.

## 4. Lệnh build, chạy và kiểm thử
Mở terminal tại thư mục `backend/`:

- **Chạy ứng dụng (cổng mặc định `8080`):**
  ```bash
  ./mvnw spring-boot:run
  ```
  *(Windows dùng `mvnw.cmd spring-boot:run`)*

- **Chạy toàn bộ kiểm thử tự động (yêu cầu MySQL đang chạy và đã nạp `auth_audit.sql`):**
  ```bash
  ./mvnw test
  ```

## 5. Cách thử nhanh API bằng `curl`
```bash
# 1. Lấy CSRF token và lưu cookie vào /tmp/bm.cookies
TOKEN=$(curl -s -c /tmp/bm.cookies http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 2. Đăng nhập (trả cookie JSESSIONID HttpOnly và đối tượng user kèm permissions)
curl -i -b /tmp/bm.cookies -c /tmp/bm.cookies \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: $TOKEN" \
  -d '{"username":"admin","password":"BlueMoon@123"}' \
  http://localhost:8080/api/auth/login

# 3. Xem thông tin tài khoản hiện tại
curl -i -b /tmp/bm.cookies http://localhost:8080/api/users/me

# 4. Lấy lại CSRF token mới sau khi đăng nhập (dùng cho POST /api/users, PUT /api/users/me/password, POST /api/auth/logout)
TOKEN2=$(curl -s -b /tmp/bm.cookies -c /tmp/bm.cookies http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 5. Xem nhật ký thao tác (chỉ tài khoản có quyền AUDIT_LOG_VIEW)
curl -i -b /tmp/bm.cookies http://localhost:8080/api/audit-logs
```

## 6. Hiện trạng chức năng
- **Đã triển khai và chạy kiểm thử thành công:**
  - `GET /api/health`
  - `GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/users/me`
  - `POST /api/users` (phân quyền `USER_MANAGE`), `PUT /api/users/me/password` (thu hồi các phiên khác, giữ phiên hiện tại)
  - `GET /api/audit-logs` (chỉ đọc, phân quyền `AUDIT_LOG_VIEW`) và `AuditLogService` dùng chung trong cùng transaction
  - `POST /api/residents/{residentId}/move-ins` và `POST /api/residents/{residentId}/move-outs` (US-06, phân quyền `RESIDENT_CHANGE_WRITE`, khóa `PESSIMISTIC_WRITE` và ghi audit trong cùng transaction; xem chi tiết tại `docs/residency/residence-movements-handover.md`)
  - `POST /api/temporary-residences`, `GET /api/temporary-residences`, `GET /api/temporary-residences/{registrationId}`, `PUT /api/temporary-residences/{registrationId}` (US-07, phân quyền `HOUSEHOLD_READ` / `RESIDENT_CHANGE_WRITE`, khóa đồng thời + kiểm soát `version` nguyên tử và ghi audit `before`/`after`; xem chi tiết tại `docs/residency/temporary-residences-handover.md`)
  - `GET /api/residents/{residentId}/residence-history` và `GET /api/households/{householdId}/residence-history` (US-15, chỉ đọc, phân quyền `HOUSEHOLD_READ`, hợp nhất `UNION ALL` và phân trang tại DB, đúng DTO 9 trường mục 7.7 `api-search.md`; xem chi tiết tại `docs/residency/residence-history-handover.md`)
  - Bảo vệ CSRF (`403 CSRF_INVALID`), chuẩn lỗi JSON tiếng Việt `{ code, message, fieldErrors }`, CORS cho `localhost:5173`, `localhost:4173`, `localhost:3000`
  - Bộ test tích hợp `AuthAndAuditIntegrationTest`, `ResidenceMovementIntegrationTest`, `TemporaryResidenceIntegrationTest`, `ResidenceHistoryIntegrationTest` (chạy bằng `./mvnw test`)
- **Chưa triển khai / chờ tích hợp nhánh:**
  - Phần nối 5 khóa ngoại (`FOREIGN KEY`) từ các bảng H+T sang `users(id)` và `audit_logs(id)` đã được ghép theo Cách A trên nhánh `feature/database` (cần gộp chung với nhánh `feature/auth-and-audit` khi tích hợp MVP).
  - Các module nghiệp vụ hộ gia đình, cư dân, biến động cư trú, khoản thu, thu tiền, chứng từ và thống kê (do các thành viên khác phụ trách).