# Thiết kế giao diện và mẫu chứng từ — BlueMoon (Bản đã đồng bộ API & CSDL)

- **Người thực hiện:** Nguyễn Trần Tuấn Kiệt (MSSV: 202416257)
- **Phạm vi:** Giao diện đăng nhập, trang chính, hộ gia đình, cư dân, biến động cư trú, khoản thu, đóng góp tự nguyện, thông báo thu tiền và biên nhận.
- **Tài liệu căn cứ (đường dẫn chuẩn trong repository):**
  - `docs/design/architecture.md`
  - `docs/design/api.md`, `docs/design/auth-and-audit.md`
  - `docs/design/api-households.md`, `docs/design/api-residents.md`, `docs/design/api-search.md`
  - `docs/design/api-residence-movements.md`, `docs/design/api-temporary-residences.md`
  - `docs/design/api-voluntary-contributions.md`, `docs/design/api-documents.md`, `docs/design/financial-queries.md`
  - `docs/design/mvp-flow.md`, `bluemoon_sql/01_bluemoon_schema.sql`, `bluemoon_sql/02_bluemoon_seed_mvp.sql`

---

## 1. Nguyên tắc giao diện, bảo mật và định dạng dữ liệu

1. **Ngôn ngữ & lỗi (NFR-007):** 100% nhãn, nút, thông báo sử dụng tiếng Việt có dấu. Ánh xạ trực tiếp cấu trúc lỗi `{ code, message, fieldErrors }` từ backend về từng trường nhập liệu.
2. **Xác thực, phiên & CSRF (`api.md`, `auth-and-audit.md`):**
   - Dùng session cookie `HttpOnly` kèm `credentials: 'include'`. Tuyệt đối không lưu mật khẩu hay mã phiên vào `localStorage`.
   - Khi tải lại trang: gọi `GET /api/users/me` để khôi phục phiên và danh sách `permissions`.
   - Trước các thao tác `POST`/`PUT`/`DELETE` (bao gồm `login` và `logout`): lấy CSRF token qua `GET /api/auth/csrf` và gửi qua header `X-XSRF-TOKEN` (tự làm mới khi gặp `403 CSRF_INVALID`).
   - Ẩn/hiện menu và nút theo `permissions` từ backend; mọi kiểm tra quyền chính thức vẫn do backend thực hiện độc lập.
   - `401 UNAUTHENTICATED` → xóa trạng thái đăng nhập và chuyển về `/login` kèm thông báo rõ; `403 FORBIDDEN` → hiển thị màn hình/thông báo không đủ quyền.
3. **Trạng thái tương tác bắt buộc:**
   - Mọi request có timeout, hỗ trợ hủy (`AbortController`), hiển thị trạng thái đang tải, lỗi và nút thử lại.
   - Trang kiểm tra sức khỏe (`/api-test`) chỉ báo kết nối thành công khi phản hồi trả đủ `status === "UP"` và `database === "UP"`; không mặc định `UP` khi thiếu trường.
4. **Định dạng hiển thị:**
   - **Diện tích:** Giữ đúng tối đa 2 chữ số thập phân từ `DECIMAL(9,2)` (không làm tròn cứng còn 1 chữ số).
   - **Tiền tệ:** Số nguyên đồng VND cho nhập liệu v1.0 (`> 0`, không tự làm tròn phần lẻ), hiển thị phân tách hàng nghìn theo chuẩn Việt Nam (`700.000 đ`).
   - **Ngày kết thúc trong lịch sử cư trú:** `MOVE_IN` / `MOVE_OUT` hiển thị `—`; `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE` chưa có `endDate` hiển thị `Chưa xác định`.
   - **Chủ hộ trống:** Khi `headOfHouseholdName` là `null`, hiển thị `—`.
5. **Responsive & Zoom:** Bảng dữ liệu bọc trong container cuộn ngang (`.table-responsive`); sidebar thu gọn/chuyển sang drawer trên màn hình nhỏ (`<= 960px`) và khi người dùng phóng to 125%–200%.

---

## 2. Sơ đồ điều hướng màn hình

```mermaid
flowchart LR
    LOGIN["M1: Đăng nhập (/login)"] -->|"POST /api/auth/login"| DASH["M2: Trang chính (/dashboard)"]
    DASH -->|"Tài khoản"| PROFILE["M1.1: Hồ sơ & Đổi mật khẩu (/profile)"]
    DASH -->|"HOUSEHOLD_READ/WRITE"| HH["M3: Hộ gia đình (/households)"]
    DASH -->|"HOUSEHOLD_READ / RESIDENT_CHANGE_WRITE"| RES["M4: Cư dân & Biến động (/residents)"]
    DASH -->|"FEE_CONFIG / PAYMENT_* / REPORT_VIEW"| FEE["M5: Khoản thu & Chứng từ (/fees)"]
    LOGIN -.->|"Công khai"| HEALTH["M0: Thử gọi API (/api-test)"]
    DASH --> HEALTH
```

---

## 3. Quy tắc cho từng nhóm màn hình nghiệp vụ

### 3.1. Xác thực & Tài khoản cá nhân (US-02, US-03 — Đã nối API thật)
- `/login`: Gọi `GET /api/auth/csrf` → `POST /api/auth/login`. Không có đăng ký công khai.
- `/profile`: Gọi `GET /api/users/me` và `PUT /api/users/me/password` (tối thiểu 8 ký tự, giữ phiên hiện tại và thu hồi phiên khác).
- Đăng xuất: Gọi `POST /api/auth/logout` và xóa trạng thái phiên phía client.

### 3.2. Hộ gia đình, Cư dân & Biến động cư trú (US-04..07, US-15)
- Hộ gia đình: `GET /api/households`, `GET /api/households/{id}`, `POST/PUT /api/households`.
- Cư dân: hỗ trợ tạo hồ sơ chưa có hộ cư trú chính (`householdId = null`, `relationshipToHead = null`) cho người tạm trú theo `api-residents.md`.
- Chuyển đến / Chuyển đi (US-06): `POST /api/residents/{residentId}/move-ins` và `POST /api/residents/{residentId}/move-outs`.
- Tạm trú / Tạm vắng (US-07):
  - `POST /api/temporary-residences` (`householdId` bắt buộc, `locationAddress` và `reason` tối đa `255` ký tự).
  - `GET /api/temporary-residences` (danh sách tổng, quyền `HOUSEHOLD_READ`).
  - `GET /api/temporary-residences/{registrationId}` → trả kèm `residentCode`, `residentFullName`, `householdCode`, `apartmentCode`, `version`.
  - `PUT /api/temporary-residences/{registrationId}` → chỉ sửa `endDate`, `locationAddress`, `reason`, bắt buộc gửi `version`; xử lý `409 CONCURRENT_MODIFICATION` bằng yêu cầu tải lại.

### 3.3. Đóng góp tự nguyện (US-11)
- Nạp dropdown có phân trang từ `GET /api/households` (hộ đang hoạt động), `GET /api/fees?type=VOLUNTARY&active=true`, `GET /api/fees/{feeId}/periods?status=OPEN`.
- Ghi nhận qua `POST /api/voluntary-contributions` kèm header `Idempotency-Key` (UUID):
  - Giữ nguyên `Idempotency-Key` và nội dung khi retry cùng một thao tác.
  - Tạo khóa mới cho mỗi lần đóng góp mới.
  - Chỉ nhận số nguyên đồng VND `> 0`; `referenceCode` luôn tùy chọn (kể cả `BANK_TRANSFER`).

---

## 4. Mẫu chứng từ & quy tắc in (US-12 & US-13 — `api-documents.md`)

### 4.1. Thông báo thu tiền (`GET /api/receivables/{receivableId}/notice`)
- Hỗ trợ cả 2 cách tính: `AREA_BASED` (`areaApplied × unitPriceApplied`) và `FIXED_PER_HOUSEHOLD` (không mặc định công thức diện tích).
- Diện tích hiển thị từ snapshot `calculation.areaApplied` (tối đa 2 chữ số thập phân).
- Hiển thị `issuer.name`, `household` (`headOfHouseholdName: null → "—"`), `amountDue`, `paidAmount`, `remainingAmount`, `dueDate`, khu vực chữ ký Đại diện hộ gia đình & Người lập thông báo.

### 4.2. Biên nhận thu tiền (`GET /api/transactions/{transactionId}/receipt`)
- Hỗ trợ cả giao dịch `MANDATORY` (thu bắt buộc) và `VOLUNTARY` (đóng góp tự nguyện — không hiển thị khối công nợ).
- Các trường bắt buộc trên bản in:
  - `issuer.name`, `transactionCode`, `collectedAt`, `household` (`headOfHouseholdName: null → "—"`), `fee`, `period`, `paymentMethod`.
  - `amount` (số tiền của riêng giao dịch) và **`amountInWords`** (*Bằng chữ*, lấy trực tiếp từ backend, không tự convert ở frontend).
  - Nếu có `receivableSummary`: ghi rõ **“Tình hình thanh toán tại thời điểm tra cứu (`balanceAsOf`)”**, không ghi thành “Còn thiếu ngay sau lần đóng”.
  - Nếu `transactionStatus === 'CANCELLED'`: hiển thị nổi bật trạng thái **GIAO DỊCH ĐÃ HỦY** kèm lý do.
  - **Thông tin người thu & khu vực chữ ký:**
    - Cột trái: **Người nộp tiền** — để trống *(Ký, ghi rõ họ tên)* cho ký tay (không tự lấy tên chủ hộ).
    - Cột phải: **Người thu tiền** — hiển thị `collectedBy.fullName`.
- **Quy tắc chống tạo trùng & dữ liệu mẫu:**
  - Xem/in/in lại chỉ gọi `GET`, không tạo giao dịch mới, không cần `Idempotency-Key`.
  - Khi chứng từ đang hiển thị bằng dữ liệu giả lập (chưa nối API thật), **bắt buộc hiển thị nhãn “BẢN MẪU” trên cả màn hình và bản in (`@media print`)**.
