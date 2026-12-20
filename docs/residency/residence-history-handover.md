# Hướng dẫn bàn giao API Lịch sử Biến động Cư trú (US-15)

- **Nhánh:** `feature/residence-history` (tách từ `feature/temporary-residences`)
- **Phụ trách:** Nguyễn Hoàng Nhật Huy (`202416521`)
- **Hợp đồng tham chiếu:**
  - Mục 7 `docs/design/api-search.md` (nhánh `docs/api`)
  - Mục 7.3 `docs/design/api-residence-movements.md` (giữ nguyên DTO mục 7.7 trong v1.0)
  - Mục 9 `docs/design/api-temporary-residences.md` (`TEMP-23`: mở form sửa từ lịch sử)
- **Schema:** Không thay đổi schema; đọc hợp nhất từ `lich_su_cu_tru` và `dang_ky_tam_tru_tam_vang` kết hợp `cu_dan`, `ho_gia_dinh`.

## 1. Xác thực & phân quyền

- Chỉ đọc (`GET`), không thay đổi dữ liệu nghiệp vụ, không ghi `audit_logs`, không yêu cầu header `X-XSRF-TOKEN`.
- Yêu cầu phiên đăng nhập (`JSESSIONID` `HttpOnly`).
- Quyền bắt buộc: **`HOUSEHOLD_READ`** (`admin`, `qlcudan01`, `thuphi01` đều xem được; tài khoản thiếu quyền nhận `403 FORBIDDEN`).

## 2. Danh sách Endpoint

- **Tra cứu theo cư dân:** `GET /api/residents/{residentId}/residence-history`
- **Tra cứu theo hộ gia đình:** `GET /api/households/{householdId}/residence-history`

### 2.1. Tham số truy vấn (đều tùy chọn, kết hợp AND)

| Tham số | Kiểu | Mặc định | Quy tắc |
|---|---|---|---|
| `eventType` | Chuỗi | — | Một trong 4 giá trị (phân biệt hoa/thường): `MOVE_IN`, `MOVE_OUT`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE` |
| `fromDate` | Ngày | — | Định dạng `YYYY-MM-DD` (bao gồm đầu mút) |
| `toDate` | Ngày | — | Định dạng `YYYY-MM-DD` (bao gồm đầu mút); nếu đủ cả hai phải `fromDate <= toDate` |
| `page` | Số nguyên | `0` | `>= 0` |
| `size` | Số nguyên | `20` | `1..100` |

### 2.2. Quy tắc lọc thời gian & sắp xếp

- **`MOVE_IN` / `MOVE_OUT`:** lọc theo ngày hiệu lực (`fromDate <= effectiveDate <= toDate`).
- **`TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE`:** lọc theo khoảng thời gian giao với khoảng tra cứu (`effectiveDate <= toDate AND (endDate IS NULL OR endDate >= fromDate)`). Bản ghi chưa có ngày kết thúc (`endDate = null`) được coi là khoảng mở.
- **Sắp xếp & phân trang tại DB:** `UNION ALL` → `ORDER BY effective_date DESC, type_rank DESC, event_id DESC` → `LIMIT :limit OFFSET :offset` rồi mới `JOIN cu_dan` và `ho_gia_dinh` cho tối đa `size` bản ghi.
  - Thứ tự ưu tiên cùng ngày (`type_rank` giảm dần): `MOVE_IN` → `TEMPORARY_RESIDENCE` → `TEMPORARY_ABSENCE` → `MOVE_OUT` (ví dụ chuyển đi hộ A và chuyển đến hộ B cùng ngày thì `MOVE_IN` hộ B xếp trên `MOVE_OUT` hộ A).

### 2.3. Phản hồi thành công (`200 OK`)

Giữ đúng 9 trường DTO tại mục 7.7 `api-search.md`:

```json
{
  "items": [
    {
      "eventId": 12,
      "eventType": "TEMPORARY_ABSENCE",
      "residentId": 1,
      "residentCode": "CD001",
      "fullName": "Nguyễn Văn An",
      "householdId": 1,
      "householdCode": "HD001",
      "effectiveDate": "2026-12-10",
      "endDate": "2026-12-15"
    },
    {
      "eventId": 5,
      "eventType": "MOVE_IN",
      "residentId": 1,
      "residentCode": "CD001",
      "fullName": "Nguyễn Văn An",
      "householdId": 1,
      "householdCode": "HD001",
      "effectiveDate": "2026-11-01",
      "endDate": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 2,
  "totalPages": 1
}
```

- **Nhận diện dòng (React `key`):** dùng cặp `eventType + eventId` vì `MOVE_IN` và `MOVE_OUT` của cùng lượt cư trú dùng chung `id_lich_su`, và `id_lich_su` có thể trùng với `id_dang_ky`.
- **Mở form sửa tạm trú/tạm vắng (`TEMP-23`):** chỉ khi `eventType` là `TEMPORARY_RESIDENCE` hoặc `TEMPORARY_ABSENCE`, gọi `GET /api/temporary-residences/{eventId}` để lấy chi tiết & `version` mới nhất.
- **Bảo toàn hộ cũ (`SEARCH-17`):** `householdId`/`householdCode` phản ánh hộ tại thời điểm biến động; lịch sử theo hộ vẫn gồm sự kiện của cư dân hiện đã chuyển đi.
- **Không có lịch sử hoặc vượt trang:** trả `200 OK` với `items: []` (các trường `totalElements`, `totalPages` vẫn phản ánh đúng tổng số).

## 3. Bảng mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | ID `<= 0` hoặc sai kiểu, sai `eventType`, ngày sai định dạng, `fromDate > toDate`, `page < 0`, `size` ngoài `1..100` |
| `401` | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên hết hạn |
| `403` | `FORBIDDEN` | Thiếu quyền `HOUSEHOLD_READ` |
| `404` | `RESIDENT_NOT_FOUND` | Không tìm thấy cư dân |
| `404` | `HOUSEHOLD_NOT_FOUND` | Không tìm thấy hộ gia đình |

## 4. Ví dụ `curl` thử nhanh

```bash
# 1. Đăng nhập qlcudan01 (hoặc thuphi01 / admin)
T1=$(curl -s -c /tmp/bm.c http://localhost:8080/api/auth/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s -b /tmp/bm.c -c /tmp/bm.c -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $T1" \
  -d '{"username":"qlcudan01","password":"BlueMoon@123"}' http://localhost:8080/api/auth/login > /dev/null

# 2. Lịch sử theo cư dân (lọc khoảng ngày)
curl -i -b /tmp/bm.c "http://localhost:8080/api/residents/1/residence-history?fromDate=2026-11-01&toDate=2026-12-31&page=0&size=20"

# 3. Lịch sử theo hộ (lọc loại biến động)
curl -i -b /tmp/bm.c "http://localhost:8080/api/households/1/residence-history?eventType=MOVE_IN&page=0&size=20"
```

## 5. Kết quả kiểm thử tự động (18/12/2026)

- Môi trường: JDK `17.0.15`, Spring Boot `4.1.2`, MySQL `8.0.46` (Docker `bluemoon-mysql`), Tomcat nhúng.
- `BluemoonBackendApplicationTests`: **1/1 PASS**.
- `AuthAndAuditIntegrationTest`: **1/1 PASS**.
- `ResidenceMovementIntegrationTest`: **3/3 PASS**.
- `TemporaryResidenceIntegrationTest`: **3/3 PASS**.
- `ResidenceHistoryIntegrationTest`: **2/2 PASS** (phủ `SEARCH-08`, `SEARCH-09`, `SEARCH-11`..`SEARCH-22` và `TEMP-23`, gồm kiểm tra đúng 9 trường DTO mục 7.7, thứ tự ổn định khi chuyển đi hộ A & chuyển đến hộ B cùng ngày, khoảng mở `endDate = null`, 1 đầu mút `fromDate`/`toDate`, và xác nhận chỉ đọc không đổi DB/audit).
- **Tổng:** **10/10 PASS** (`0 failures, 0 errors`).
