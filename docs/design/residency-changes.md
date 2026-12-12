# Thiết kế nghiệp vụ & đối chiếu Biến động cư trú — BlueMoon (Bản đã thống nhất)

- **Người thực hiện:** Nguyễn Trần Tuấn Kiệt (MSSV: 202416257)
- **Phối hợp:** Đỗ Duy Hưng & Bùi Văn Thăng (CSDL `feature/database`), Nguyễn Quang Huy (Hợp đồng API `docs/api`), Nguyễn Hoàng Nhật Huy (Xác thực & phân quyền `feature/auth-and-audit`).
- **Tài liệu căn cứ (đường dẫn chuẩn trong repository):**
  - CSDL chính: `bluemoon_sql/01_bluemoon_schema.sql`, `bluemoon_sql/02_bluemoon_seed_mvp.sql`, `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql`, `database/auth_audit.sql`
  - Hợp đồng API: `docs/design/api.md`, `docs/design/api-residents.md`, `docs/design/api-residence-movements.md`, `docs/design/api-temporary-residences.md`, `docs/design/api-search.md`, `docs/design/auth-and-audit.md`
  - Yêu cầu: US-05, US-06, US-07, US-15, NFR-002, NFR-005, NFR-007.

---

## 1. Thống nhất mô hình dữ liệu với CSDL chung (`feature/database`)

Nhóm thống nhất dùng **một mô hình CSDL duy nhất** theo `bluemoon_sql/01_bluemoon_schema.sql` (**mô hình giai đoạn cư trú**), **không** tạo song song 2 bảng `residence_changes` và `temporary_residences` từ bản đề xuất tuần 1:

| Nghiệp vụ | Bảng chính thức trong CSDL | Mô hình lưu trữ |
|---|---|---|
| Chuyển đến / Chuyển đi (US-06) | `lich_su_cu_tru` | Mỗi dòng là một giai đoạn cư trú liên tục `[ngay_chuyen_den, ngay_chuyen_di)` tại một hộ; chuyển đến tạo dòng mới, chuyển đi đóng dòng hiện tại bằng `ngay_chuyen_di`. |
| Thay đổi quan hệ trong hộ | `lich_su_doi_quan_he` (`03_bluemoon_quan_he_cu_tru.sql`) | Ghi nhận tự động qua trigger khi thay đổi `quan_he_voi_chu_ho` trong kỳ cư trú đang mở. |
| Tạm trú / Tạm vắng (US-07) | `dang_ky_tam_tru_tam_vang` | Lưu khoảng đăng ký `[ngay_bat_dau, ngay_ket_thuc]` (`ngay_ket_thuc` có thể `NULL`), gắn với `id_cu_dan` và `id_ho`. |
| Nhật ký thao tác hệ thống (NFR-005) | `audit_logs` (`database/auth_audit.sql`) | Tách biệt hoàn toàn với lịch sử cư trú; lưu thao tác kỹ thuật trong cùng transaction. |

### Trạng thái đồng bộ schema phía DB (`feature/database` commit `b3e310a`)
- `dang_ky_tam_tru_tam_vang.id_ho`: **đã chuyển sang `NOT NULL`** khớp hợp đồng `api-temporary-residences.md`.
- `dang_ky_tam_tru_tam_vang.version`: **đã bổ sung `BIGINT UNSIGNED NOT NULL DEFAULT 0`** để chống cập nhật đè (`409 CONCURRENT_MODIFICATION`).
- Khóa ngoại tới `users(id)` và `audit_logs(id)`: **đã tích hợp xong** giữa `database/auth_audit.sql` và `bluemoon_sql/01_bluemoon_schema.sql` (thứ tự chạy SQL chuẩn: `database/auth_audit.sql` → `bluemoon_sql/01_bluemoon_schema.sql` → `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql` → `bluemoon_sql/02_bluemoon_seed_mvp.sql`).
- Dữ liệu mẫu dùng chung theo `bluemoon_sql/02_bluemoon_seed_mvp.sql` (`HD001..HD004`, `CD001..`), bỏ các ID giả định cũ (`101`, `501`, `502`, `503`).
- **Lưu ý đối chiếu nguồn người/thời điểm ghi nhận cho sự kiện `MOVE_OUT` (chờ chốt cùng Hưng & Thăng):** Trong `lich_su_cu_tru`, hai cột `nguoi_ghi_nhan_id` và `tao_luc` là người và thời điểm tạo lượt cư trú (chuyển đến), có thể khác với người và thời điểm ghi nhận chuyển đi. Do đó view tham khảo trong `database/residency_changes.sql` để `NULL` cho `created_by`/`created_at` của nhánh `MOVE_OUT` thay vì tái sử dụng cột của lượt chuyển đến; backend cần lấy từ cột chuyển đi riêng (nếu bổ sung) hoặc truy vết từ `audit_logs` sau khi chốt với Hưng/Thăng.

---

## 2. Hợp đồng API đã thống nhất & phân tách quyền

Tất cả endpoint đều yêu cầu phiên đăng nhập hợp lệ (`401 UNAUTHENTICATED`, cookie session + `credentials: 'include'`). Các thao tác `POST`/`PUT` yêu cầu CSRF token hợp lệ (`GET /api/auth/csrf` → header `X-XSRF-TOKEN`, lỗi `403 CSRF_INVALID`).

| Phương thức | Endpoint chính thức | Chức năng | US | Quyền yêu cầu |
|---|---|---|---|---|
| `POST` | `/api/residents/{residentId}/move-ins` | Ghi nhận cư dân chuyển đến hộ | US-06 | `RESIDENT_CHANGE_WRITE` |
| `POST` | `/api/residents/{residentId}/move-outs` | Ghi nhận cư dân chuyển đi khỏi hộ | US-06 | `RESIDENT_CHANGE_WRITE` |
| `POST` | `/api/temporary-residences` | Tạo đăng ký tạm trú / tạm vắng | US-07 | `RESIDENT_CHANGE_WRITE` |
| `GET` | `/api/temporary-residences` | Tra cứu danh sách tạm trú / tạm vắng (phân trang, lọc) | US-07 | `HOUSEHOLD_READ` |
| `GET` | `/api/temporary-residences/{registrationId}` | Xem chi tiết đăng ký (trả kèm `version` và tên/mã hiển thị) | US-07 | `HOUSEHOLD_READ` |
| `PUT` | `/api/temporary-residences/{registrationId}` | Cập nhật `endDate`, `locationAddress`, `reason` (bắt buộc gửi `version`) | US-07 | `RESIDENT_CHANGE_WRITE` |
| `GET` | `/api/households/{householdId}/residence-history` | Tra cứu lịch sử biến động theo hộ | US-15 | `HOUSEHOLD_READ` |
| `GET` | `/api/residents/{residentId}/residence-history` | Tra cứu lịch sử biến động theo cư dân | US-15 | `HOUSEHOLD_READ` |

> **Lưu ý tách quyền:** Toàn bộ endpoint `GET` tra cứu lịch sử và xem chi tiết dùng quyền đọc (`HOUSEHOLD_READ`), **không** yêu cầu người xem phải có quyền ghi (`RESIDENT_CHANGE_WRITE`). Endpoint cũ `POST /api/residence-changes` từ đề xuất tuần 1 đã được loại bỏ.

---

## 3. Quy tắc nghiệp vụ & hiển thị trên Frontend

### 3.1. Chuyển đến / Chuyển đi (US-06)
- Ngày hiệu lực dùng kiểu `DATE` (`YYYY-MM-DD`), không dùng phương án `NOW`.
- Chuyển đi không xóa hồ sơ cư dân và không xóa lịch sử cư trú tại hộ cũ.
- Quy tắc cùng ngày giữa chuyển đến và chuyển đi đang được Quang Huy thống nhất cuối cùng với Hưng/Thăng và sẽ cập nhật trong `docs/design/api-residence-movements.md`.

### 3.2. Tạm trú / Tạm vắng (US-07)
- **Ánh xạ enum:** `TEMPORARY_RESIDENCE` ↔ `TAM_TRU`, `TEMPORARY_ABSENCE` ↔ `TAM_VANG` (backend chịu trách nhiệm ánh xạ).
- **Trường bắt buộc khi tạo:** `residentId`, `householdId`, `recordType`, `startDate`.
- **Giới hạn độ dài:** `locationAddress` tối đa `255` ký tự, `reason` tối đa `255` ký tự.
- **Ràng buộc ngày:** `endDate` có thể `null`; nếu có phải thỏa `endDate >= startDate` (cho phép cùng ngày).
- **Người tạm trú chưa có hồ sơ:** Tạo hồ sơ nhân thân trước qua US-05 (`api-residents.md`, cho phép `householdId = null` và `relationshipToHead = null`), sau đó chọn cư dân đó khi tạo đăng ký US-07.
- **Cập nhật & chống sửa đè:**
  - Mở form sửa từ bảng lịch sử bằng cách truyền `eventId` làm `registrationId` khi `eventType` là `TEMPORARY_RESIDENCE` hoặc `TEMPORARY_ABSENCE` (không áp dụng cho `MOVE_IN`/`MOVE_OUT`).
  - `residentId`, `householdId`, `recordType`, `startDate` là chỉ đọc trên form sửa; chỉ cho sửa `endDate`, `locationAddress`, `reason` và bắt buộc gửi kèm `version`.
  - Nếu gặp `409 CONCURRENT_MODIFICATION`, frontend thông báo dữ liệu đã thay đổi và yêu cầu tải lại.

### 3.3. Hiển thị cột Ngày kết thúc trên bảng lịch sử (US-15)
- Sự kiện `MOVE_IN` / `MOVE_OUT`: hiển thị **`—`** (không áp dụng ngày kết thúc).
- Sự kiện `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE`: nếu `endDate` là `null` → hiển thị **`Chưa xác định`**; nếu có giá trị → hiển thị ngày kết thúc.
- Khóa hiển thị dòng trong React dùng cặp `eventType + eventId`.
