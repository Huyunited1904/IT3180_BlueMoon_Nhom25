# BlueMoon Backend (Spring Boot)

## 1. Công nghệ và yêu cầu môi trường
- **Java:** JDK 17+ (LTS)
- **Framework:** Spring Boot `4.1.2` (Spring Security, Spring Data JPA / Hibernate, Spring Web MVC, Validation)
- **Database:** MySQL 8.0.16+ (cài trực tiếp hoặc chạy qua Docker)
- **Công cụ build & test:** Maven Wrapper (`./mvnw` / `mvnw.cmd`) đi kèm trong thư mục `backend/`

## 2. Thứ tự chạy script SQL (theo Cách A đã thống nhất với nhóm)
1. Đảm bảo MySQL 8.0.16+ đang chạy (nếu dùng Docker: `docker start bluemoon-mysql`) và dùng database mới trống.
2. Khi chạy đầy đủ toàn bộ CSDL tích hợp Auth & Nghiệp vụ, chạy đúng thứ tự từ thư mục gốc repo:
   1. `database/auth_audit.sql`
   2. `bluemoon_sql/01_bluemoon_schema.sql`
   3. `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql`
   4. `bluemoon_sql/02_bluemoon_seed_mvp.sql`
   5. `bluemoon_sql/bluemoon_test.sql` *(chỉ chạy trên DB kiểm thử)*
   > Lưu ý: Không chạy lại `database/auth_audit.sql` trên DB đã có tài khoản vì script chèn `admin` với `id = 1` tường minh và cập nhật mật khẩu mẫu. Hướng dẫn sao lưu & phục hồi xem tại `docs/design/database-backup-restore.md`.

### Tài khoản mẫu kiểm thử nội bộ (mật khẩu chung: `BlueMoon@123`)
> Chỉ dùng cho môi trường dev/kiểm thử nội bộ, không dùng cho production.

| Username | Vai trò | Trạng thái | Mục đích kiểm thử |
|---|---|---|---|
| `admin` (`id = 1`) | `ADMIN` | `ACTIVE` | Đủ 9 quyền (cấp tài khoản, xem nhật ký, quản lý hồ sơ, thu phí...) |
| `qlcudan01` | `RESIDENT_MANAGER` | `ACTIVE` | Quyền `HOUSEHOLD_READ`, `HOUSEHOLD_WRITE`, `RESIDENT_CHANGE_WRITE` |
| `thuphi01` | `FEE_COLLECTOR` | `ACTIVE` | Quyền `HOUSEHOLD_READ`, thu phí; bị chặn `403` khi thêm/sửa hộ & cư dân |
| `locked01` | `RESIDENT_MANAGER` | `LOCKED` | Kiểm thử từ chối đăng nhập tài khoản bị khóa (`403 ACCOUNT_LOCKED`) |

## 3. Cấu hình kết nối trên máy cá nhân & MySQL kiểm thử riêng
1. Sao chép file mẫu:
   - Từ `src/main/resources/application-local.properties.example`
   - Thành `src/main/resources/application-local.properties`
2. Cập nhật `spring.datasource.url`, `username`, `password` theo MySQL trên máy bạn (hoặc trỏ sang cổng `3307` của container MySQL test riêng khi chạy `./mvnw test` để tách biệt hoàn toàn với DB dev).
   > File `application-local.properties` nằm trong `.gitignore`; tuyệt đối không commit mật khẩu thật lên Git.

## 4. Lệnh build, chạy và kiểm thử
Mở terminal tại thư mục `backend/`:

- **Chạy ứng dụng (cổng mặc định `8080`):**
  ```bash
  ./mvnw spring-boot:run
  ```
  *(Windows dùng `mvnw.cmd spring-boot:run`)*

- **Chạy toàn bộ kiểm thử tự động (yêu cầu MySQL test đã nạp đủ 4 script SQL Cách A):**
  ```bash
  ./mvnw test
  ```

## 5. Cách thử nhanh API bằng `curl`
```bash
# 1. Lấy CSRF token và lưu cookie vào /tmp/bm.cookies
TOKEN=$(curl -s -c /tmp/bm.cookies http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 2. Đăng nhập bằng qlcudan01
curl -i -b /tmp/bm.cookies -c /tmp/bm.cookies \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: $TOKEN" \
  -d '{"username":"qlcudan01","password":"BlueMoon@123"}' \
  http://localhost:8080/api/auth/login

# 3. Lấy CSRF token mới sau khi đăng nhập
TOKEN2=$(curl -s -b /tmp/bm.cookies -c /tmp/bm.cookies http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 4. Tra cứu danh sách hộ gia đình đang hoạt động (US-15)
curl -i -b /tmp/bm.cookies "http://localhost:8080/api/households?status=DANG_HOAT_DONG&page=0&size=20"

# 5. Tạo mới hồ sơ hộ gia đình (US-04)
curl -i -b /tmp/bm.cookies \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: $TOKEN2" \
  -d '{"householdCode":"HD099","apartmentCode":"B-909","contactPhone":"0909123456","area":72.5}' \
  http://localhost:8080/api/households

# 6. Tra cứu danh sách cư dân (bao gồm cả cư dân chưa có hộ chính) (US-15)
curl -i -b /tmp/bm.cookies "http://localhost:8080/api/residents?page=0&size=20"
```

## 6. Hiện trạng chức năng & Kết quả kiểm thử
- **Đã triển khai và chạy kiểm thử tích hợp thành công (`./mvnw test` PASS toàn bộ):**
  - **Hạ tầng & Xác thực (US-01, US-02, US-03):** `GET /api/health`, `GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/users/me`, `POST /api/users`, `PUT /api/users/me/password`, `GET /api/audit-logs`, bảo vệ CSRF (`403 CSRF_INVALID`), chuẩn lỗi JSON tiếng Việt `{ code, message, fieldErrors }`.
  - **Hộ gia đình & Cư dân (US-04, US-05):**
    - `POST /api/households`, `PUT /api/households/{householdId}` (phân quyền `HOUSEHOLD_WRITE`, giữ mã hộ và căn hộ cố định, đổi diện tích căn hộ không làm đổi snapshot khoản phải thu kỳ cũ, ghi `audit_logs` trong cùng transaction).
    - `POST /api/residents`, `PUT /api/residents/{residentId}` (phân quyền `HOUSEHOLD_WRITE`, hỗ trợ hồ sơ chưa có hộ chính `null/null`, yêu cầu `moveInDate` khi gắn hộ ban đầu, đổi quan hệ thông thường truyền `@bluemoon_actor_id` cho trigger `trg_doi_quan_he_au` tự ghi `lich_su_doi_quan_he` & `audit_logs` không trùng lặp).
  - **Tra cứu hồ sơ & Lịch sử biến động (US-15):**
    - `GET /api/households`, `GET /api/households/{householdId}`, `GET /api/residents`, `GET /api/residents/{residentId}` (phân quyền `HOUSEHOLD_READ`, lọc `keyword`, `apartmentCode`, `status`, `householdId`, phân trang tại CSDL, suy ra chủ hộ hiện tại theo ngày hiệu lực múi giờ `Asia/Ho_Chi_Minh`).
    - `GET /api/residents/{residentId}/residence-history`, `GET /api/households/{householdId}/residence-history` (hợp nhất `UNION ALL` và phân trang tại CSDL).
  - **Biến động cư trú (US-06, US-07):**
    - `POST /api/residents/{residentId}/move-ins`, `POST /api/residents/{residentId}/move-outs`.
    - `POST /api/temporary-residences`, `GET /api/temporary-residences`, `GET /api/temporary-residences/{registrationId}`, `PUT /api/temporary-residences/{registrationId}`.
  - **Các bộ Integration Test đã chạy xanh trên MySQL 8 kiểm thử riêng:**
    - `BluemoonBackendApplicationTests`
    - `AuthAndAuditIntegrationTest`
    - `HouseholdAndResidentIntegrationTest`
    - `ResidenceMovementIntegrationTest`
    - `TemporaryResidenceIntegrationTest`
    - `ResidenceHistoryIntegrationTest`
- **Đồng bộ thực thể dùng chung:** `Apartment` (`code`, `area`), `Household` (`code`, `apartment`, `contactPhone`, `contactEmail`, `status` kiểu `String`), `Resident` và `ResidenceHistory` đã thống nhất giữa các nhánh Hộ/Cư dân, Biến động cư trú (`a9bc867`) và Khoản phải thu (`feature/receivables`).