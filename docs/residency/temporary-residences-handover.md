# Hướng dẫn bàn giao API Đăng ký Tạm trú / Tạm vắng (US-07)

- **Nhánh:** `feature/temporary-residences` (tách từ `feature/residence-movements`)
- **Phụ trách:** Nguyễn Hoàng Nhật Huy (`202416521`)
- **Hợp đồng tham chiếu:** `docs/design/api-temporary-residences.md` (nhánh `docs/api`)
- **Schema:** Không thay đổi schema; dùng trực tiếp `dang_ky_tam_tru_tam_vang` (đã có `id_ho NOT NULL` và `version`), `cu_dan`, `ho_gia_dinh`, `can_ho`, `lich_su_cu_tru` và `audit_logs`.

## 1. Xác thực & phân quyền

- Yêu cầu phiên đăng nhập (`JSESSIONID` `HttpOnly`).
- Thao tác ghi (`POST`, `PUT`) yêu cầu header `X-XSRF-TOKEN` (lấy lại từ `GET /api/auth/csrf` sau khi đăng nhập).
- Quyền:
  - Xem danh sách / chi tiết (`GET`): **`HOUSEHOLD_READ`** (`admin`, `qlcudan01`, `thuphi01`).
  - Tạo / cập nhật (`POST`, `PUT`): **`RESIDENT_CHANGE_WRITE`** (`admin`, `qlcudan01`; `thuphi01` nhận `403 FORBIDDEN`).

## 2. Ánh xạ loại đăng ký (`recordType`)

| Giá trị API | Ý nghĩa | Giá trị DB (`loai_dang_ky`) |
|---|---|---|
| `TEMPORARY_RESIDENCE` | Tạm trú | `TAM_TRU` |
| `TEMPORARY_ABSENCE` | Tạm vắng | `TAM_VANG` |

## 3. Danh sách Endpoint

### 3.1. Tạo đăng ký — `POST /api/temporary-residences`

- **Request body:**
  ```json
  {
    "residentId": 1,
    "householdId": 1,
    "recordType": "TEMPORARY_ABSENCE",
    "startDate": "2026-12-10",
    "endDate": "2026-12-15",
    "locationAddress": "Đà Nẵng",
    "reason": "Đi công tác."
  }
  ```
  - `endDate`, `locationAddress`, `reason` tùy chọn (rỗng chuẩn hóa thành `null`, tối đa 255 ký tự).
  - Cho phép `endDate == startDate` và hỗ trợ khoảng ngày quá khứ/tương lai nếu hợp lệ nghiệp vụ.
  - Không được gửi các trường do hệ thống quản lý (`id`, `version`, `residentCode`, `createdAt`...).
  - `TEMPORARY_ABSENCE` phải nằm trọn trong một giai đoạn cư trú `[ngay_chuyen_den, ngay_chuyen_di)` của cư dân tại hộ đã chọn (nếu giai đoạn đã đóng thì `endDate` bắt buộc và phải `< ngay_chuyen_di`).
  - Không cho phép chồng lấn (kể cả trùng đầu mút) với đăng ký cùng cư dân + cùng hộ + cùng loại. Khóa `PESSIMISTIC_WRITE` (`cu_dan` → `ho_gia_dinh`) chặn race condition khi tạo đồng thời.

- **Response thành công (`201 Created`):**
  ```json
  {
    "id": 1,
    "residentId": 1,
    "residentCode": "CD001",
    "residentFullName": "Nguyễn Văn An",
    "householdId": 1,
    "householdCode": "HD001",
    "apartmentCode": "A101",
    "recordType": "TEMPORARY_ABSENCE",
    "startDate": "2026-12-10",
    "endDate": "2026-12-15",
    "locationAddress": "Đà Nẵng",
    "reason": "Đi công tác.",
    "version": 0
  }
  ```

### 3.2. Tra cứu danh sách — `GET /api/temporary-residences`

- **Query params (đều tùy chọn, kết hợp AND):**
  - `residentId`, `householdId` (số nguyên `> 0`)
  - `recordType` (`TEMPORARY_RESIDENCE` | `TEMPORARY_ABSENCE`)
  - `fromDate`, `toDate` (`YYYY-MM-DD`, nếu đủ 2 ngày phải `fromDate <= toDate`; lọc theo khoảng giao nhau `startDate <= toDate AND (endDate IS NULL OR endDate >= fromDate)`)
  - `page` (mặc định `0`, `>= 0`), `size` (mặc định `20`, `1..100`)
- **Sắp xếp:** `startDate DESC, id DESC`.
- **Response (`200 OK`):** `{ items, page, size, totalElements, totalPages }`. Không có kết quả hoặc vượt trang trả `items: []`.

### 3.3. Xem chi tiết — `GET /api/temporary-residences/{registrationId}`

- Trả `200 OK` cùng cấu trúc mục 3.1 (đủ mã/tên cư dân, mã hộ, mã căn hộ và `version` mới nhất để mở form sửa).
- Không tồn tại trả `404 TEMPORARY_REGISTRATION_NOT_FOUND`.

### 3.4. Cập nhật đăng ký — `PUT /api/temporary-residences/{registrationId}`

- **Request body (bắt buộc đủ cả 4 trường; trường tùy chọn bỏ trống dùng `null`):**
  ```json
  {
    "endDate": "2026-12-14",
    "locationAddress": "Đà Nẵng",
    "reason": "Kết thúc sớm hơn dự kiến.",
    "version": 0
  }
  ```
- Cấm gửi/sửa `residentId`, `householdId`, `recordType`, `startDate` hoặc các trường chỉ đọc (`400 VALIDATION_ERROR`).
- Cập nhật nguyên tử theo `WHERE id_dang_ky = :id AND version = :expectedVersion`, tăng `version` lên `+1` và ghi `audit_logs` (`before`/`after`) trong cùng transaction. Nếu phiên bản cũ trả `409 CONCURRENT_MODIFICATION`.

## 4. Bảng mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai kiểu/ngày/enum, độ dài > 255, thiếu `version`, gửi trường cấm sửa |
| `400` | `INVALID_RESIDENT_REFERENCE` | Cư dân không tồn tại khi tạo |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ không tồn tại khi tạo |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `CSRF_INVALID` | Thiếu/sai `X-XSRF-TOKEN` |
| `403` | `FORBIDDEN` | Thiếu quyền `HOUSEHOLD_READ` / `RESIDENT_CHANGE_WRITE` |
| `404` | `TEMPORARY_REGISTRATION_NOT_FOUND` | Không tìm thấy đăng ký |
| `409` | `TEMPORARY_REGISTRATION_OVERLAP` | Chồng lấn đăng ký cùng người, hộ, loại |
| `409` | `RESIDENCE_CONTEXT_CONFLICT` | Tạm vắng không khớp giai đoạn cư trú tại hộ |
| `409` | `CONCURRENT_MODIFICATION` | Phiên bản `version` đã cũ khi cập nhật |

## 5. Ví dụ `curl` thử nhanh

```bash
# 1. Lấy CSRF và đăng nhập qlcudan01
T1=$(curl -s -c /tmp/bm.c http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s -b /tmp/bm.c -c /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T1" \
  -d '{"username":"qlcudan01","password":"BlueMoon@123"}' http://localhost:8080/api/auth/login > /dev/null
T2=$(curl -s -b /tmp/bm.c -c /tmp/bm.c http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 2. Tạo tạm vắng cho CD001 (id=1, đang ở HD001 id=1)
curl -i -b /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T2" \
  -d '{"residentId":1,"householdId":1,"recordType":"TEMPORARY_ABSENCE","startDate":"2026-12-10","endDate":"2026-12-15","locationAddress":"Đà Nẵng","reason":"Đi công tác"}' \
  http://localhost:8080/api/temporary-residences

# 3. Tra cứu danh sách theo khoảng ngày
curl -i -b /tmp/bm.c "http://localhost:8080/api/temporary-residences?recordType=TEMPORARY_ABSENCE&fromDate=2026-12-01&toDate=2026-12-31&page=0&size=20"

# 4. Cập nhật đăng ký (thay <ID> bằng id vừa tạo)
curl -i -b /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T2" -X PUT \
  -d '{"endDate":"2026-12-14","locationAddress":"Đà Nẵng","reason":"Kết thúc sớm","version":0}' \
  http://localhost:8080/api/temporary-residences/<ID>
```

## 6. Kết quả kiểm thử tự động (17/12/2026)

- Môi trường: JDK `17.0.15`, Spring Boot `4.1.2`, MySQL `8.0.46` (Docker `bluemoon-mysql`), Tomcat nhúng.
- `BluemoonBackendApplicationTests`: **1/1 PASS**.
- `AuthAndAuditIntegrationTest`: **1/1 PASS**.
- `ResidenceMovementIntegrationTest`: **3/3 PASS**.
- `TemporaryResidenceIntegrationTest`: **3/3 PASS** (phủ `TEMP-01`..`TEMP-24`, gồm tạo chồng lấn đồng thời `TEMP-20`, sửa đồng thời kiểm soát `version` `TEMP-14`, rollback cả dữ liệu & `version` khi lỗi audit `TEMP-19`, và giữ nguyên hộ cũ sau khi chuyển hộ `TEMP-24`).
- **Tổng:** **8/8 PASS** (`0 failures, 0 errors`).
