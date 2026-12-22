# Hướng dẫn bàn giao API Chuyển đến / Chuyển đi (US-06)

- **Nhánh:** `feature/residence-movements`
- **Phụ trách:** Nguyễn Hoàng Nhật Huy (`202416521`)
- **Hợp đồng tham chiếu:** `docs/design/api-residence-movements.md` (nhánh `docs/api`, bản chốt `v1.0` commit `1dff5bd`)
- **Schema:** Không thay đổi schema; dùng trực tiếp `lich_su_cu_tru`, `cu_dan`, `ho_gia_dinh`, `dang_ky_tam_tru_tam_vang` và `audit_logs`.

## 1. Cách chuẩn bị & chạy Backend

1. Chạy MySQL 8.0 và nạp đúng thứ tự 4 file SQL Cách A trên database `bluemoon` trống:
   - `database/auth_audit.sql`
   - `bluemoon_sql/01_bluemoon_schema.sql`
   - `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql`
   - `bluemoon_sql/02_bluemoon_seed_mvp.sql`
2. Tạo `backend/src/main/resources/application-local.properties` từ file mẫu `.example`.
3. Chạy backend tại `backend/`:
   ```bash
   ./mvnw spring-boot:run
   ```
   *(Cổng mặc định `8080`, đã mở CORS `allowCredentials = true` cho `http://localhost:5173`, `http://localhost:4173`, `http://localhost:3000`).*

## 2. Xác thực & phân quyền

- Bắt buộc đăng nhập (cookie phiên `JSESSIONID` `HttpOnly`).
- Bắt buộc gửi header `X-XSRF-TOKEN` (lấy lại từ `GET /api/auth/csrf` sau khi đăng nhập).
- Bắt buộc có quyền **`RESIDENT_CHANGE_WRITE`**:
  - Tài khoản mẫu dùng được (mật khẩu `BlueMoon@123`): `admin` (`ADMIN`), `qlcudan01` (`RESIDENT_MANAGER`).
  - Tài khoản bị chặn `403 FORBIDDEN`: `thuphi01` (`FEE_COLLECTOR`).

## 3. Danh sách Endpoint

### 3.1. Ghi nhận chuyển đến — `POST /api/residents/{residentId}/move-ins`

- **Request body:**
  ```json
  {
    "householdId": 3,
    "effectiveDate": "2026-12-10",
    "relationshipToHead": "CON",
    "note": "Chuyển đến sinh sống cùng gia đình."
  }
  ```
  - `relationshipToHead` (enum bắt buộc): `CHU_HO`, `VO_CHONG`, `CON`, `CHA_ME`, `ANH_CHI_EM`, `KHAC`.
  - `effectiveDate`: `YYYY-MM-DD`, không ở tương lai (múi giờ `Asia/Ho_Chi_Minh`).
  - `note`: tùy chọn, trim khoảng trắng (rỗng → `null`), tối đa 255 ký tự. Lưu trong `audit_logs.details_json` và trả lại ở response.

- **Response thành công (`201 Created`):**
  ```json
  {
    "eventId": 7,
    "eventType": "MOVE_IN",
    "residentId": 3,
    "householdId": 3,
    "effectiveDate": "2026-12-10",
    "relationshipToHead": "CON",
    "note": "Chuyển đến sinh sống cùng gia đình."
  }
  ```

### 3.2. Ghi nhận chuyển đi — `POST /api/residents/{residentId}/move-outs`

- **Request body:**
  ```json
  {
    "householdId": 1,
    "effectiveDate": "2026-12-10",
    "note": "Chuyển sang hộ khác."
  }
  ```
  - `householdId`: phải khớp hộ hiện tại của cư dân.
  - `effectiveDate`: phải **lớn hơn** ngày chuyển đến của cùng lượt (`ngay_chuyen_di > ngay_chuyen_den`), không ở tương lai.
  - `note`: tùy chọn, trim khoảng trắng (rỗng → `null`), tối đa 255 ký tự. Lưu vào `ly_do_chuyen_di` và `audit_logs`.
  - Cho phép rời hộ A và đến hộ B **cùng ngày** (2 request độc lập: `move-out` trước, `move-in` sau) nếu lượt ở A bắt đầu trước ngày đó.

- **Response thành công (`201 Created`):**
  ```json
  {
    "eventId": 2,
    "eventType": "MOVE_OUT",
    "residentId": 2,
    "householdId": 1,
    "effectiveDate": "2026-12-10",
    "note": "Chuyển sang hộ khác."
  }
  ```
  *(Lưu ý: `MOVE_IN` và `MOVE_OUT` của cùng lượt cư trú dùng chung `eventId` = `id_lich_su`, phân biệt bằng `eventType`.)*

## 4. Bảng mã lỗi (định dạng `{ code, message, fieldErrors }`)

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, ID ≤ 0 hoặc sai kiểu, sai định dạng ngày, ngày tương lai, enum sai, `note` > 255 ký tự |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ đích không tồn tại (`move-ins`) |
| `401` | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên hết hạn |
| `403` | `CSRF_INVALID` | Thiếu hoặc sai `X-XSRF-TOKEN` |
| `403` | `FORBIDDEN` | Không có quyền `RESIDENT_CHANGE_WRITE` |
| `404` | `RESIDENT_NOT_FOUND` | Không tìm thấy cư dân |
| `409` | `RESIDENT_ALREADY_ASSIGNED` | Cư dân đã có hộ hiện tại (`move-ins`) |
| `409` | `RESIDENT_NOT_ASSIGNED` | Cư dân chưa có hộ hiện tại (`move-outs`) |
| `409` | `HOUSEHOLD_ASSIGNMENT_CHANGED` | `householdId` gửi lên không khớp hộ hiện tại (`move-outs`) |
| `409` | `RESIDENCE_DATE_CONFLICT` | Ngày hiệu lực sai thứ tự, cùng ngày đến, hoặc gây chồng lấn |
| `409` | `HOUSEHOLD_HEAD_CONFLICT` | Hộ đã có chủ hộ trong khoảng thời gian này (`move-ins`) |
| `409` | `HOUSEHOLD_HEAD_CHANGE_REQUIRED` | Cư dân đang là `CHU_HO` (kể cả hộ chỉ còn 1 người) (`move-outs`) |
| `409` | `TEMPORARY_ABSENCE_CONFLICT` | Còn đăng ký `TAM_VANG` gắn với hộ nguồn có `ngay_ket_thuc IS NULL` hoặc `>= effectiveDate` (`move-outs`) |

## 5. Ví dụ `curl` thử nhanh trên dữ liệu seed MVP

```bash
# 1. Lấy CSRF và đăng nhập qlcudan01
T1=$(curl -s -c /tmp/bm.c http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s -b /tmp/bm.c -c /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T1" \
  -d '{"username":"qlcudan01","password":"BlueMoon@123"}' http://localhost:8080/api/auth/login > /dev/null
T2=$(curl -s -b /tmp/bm.c -c /tmp/bm.c http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 2. Chuyển CD003 (id=3, đã rời HD002 ngày 2026-01-01) vào HD003 (id=3)
curl -i -b /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T2" \
  -d '{"householdId":3,"effectiveDate":"2026-12-10","relationshipToHead":"CON","note":"Test chuyen den"}' \
  http://localhost:8080/api/residents/3/move-ins

# 3. Chuyển CD002 (id=2, VO_CHONG ở HD001 id=1) rời HD001
curl -i -b /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T2" \
  -d '{"householdId":1,"effectiveDate":"2026-12-10","note":"Test chuyen di"}' \
  http://localhost:8080/api/residents/2/move-outs
```

## 6. Kết quả kiểm thử tự động (17/12/2026)

- Môi trường: JDK `17.0.15`, Spring Boot `4.1.2`, MySQL `8.0.46` (Docker `bluemoon-mysql`), Tomcat nhúng.
- `BluemoonBackendApplicationTests`: **1/1 PASS**.
- `AuthAndAuditIntegrationTest`: **1/1 PASS**.
- `ResidenceMovementIntegrationTest`: **3/3 PASS** (phủ `MOVE-01`..`MOVE-26`, gồm đồng thời 2 thread `MOVE-12`, rollback khi audit lỗi `MOVE-13`, xung đột `TAM_VANG` `MOVE-20`..`MOVE-23`, rời A đến B cùng ngày `MOVE-18`, và giữ nguyên `nguoi_ghi_nhan_id`/`tao_luc` khi chuyển đi `MOVE-26`).
