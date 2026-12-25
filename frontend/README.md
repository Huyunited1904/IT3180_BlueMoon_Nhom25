# BlueMoon Frontend (React + Vite)

- **Phụ trách:** Nguyễn Trần Tuấn Kiệt (MSSV: 202416257)
- **Công nghệ:** React 18, JavaScript, HTML, CSS, React Router 6, Vite 5.

## 1. Yêu cầu môi trường

- **Node.js:** Khuyến nghị **Node.js 20 LTS** (hoặc Node.js `>= 18.18`).
- **npm:** Đi kèm theo Node.js (`>= 9`).
- **Trình duyệt:** Chrome, Edge hoặc Firefox phiên bản mới.

## 2. Cấu hình môi trường

1. Di chuyển vào thư mục `frontend/`:
   ```bash
   cd frontend
   ```
2. Sao chép file cấu hình mẫu:
   - Windows (PowerShell / CMD):
     ```bash
     copy .env.example .env
     ```
   - macOS / Linux:
     ```bash
     cp .env.example .env
     ```
3. Kiểm tra nội dung `.env`:
   ```env
   VITE_API_BASE_URL=http://localhost:8080
   VITE_AUTH_MODE=api
   ```
   > File `.env` đã nằm trong `.gitignore`. Không lưu mật khẩu hay session token vào `localStorage`.

## 3. Cài đặt và chạy ứng dụng

```bash
npm install
npm run dev
```

- Môi trường phát triển: **http://localhost:5173**
- Kiểm tra bản build production:
  ```bash
  npm run build
  npm run preview
  ```
  Mở **http://localhost:4173** (đã được Nhật Huy mở sẵn trong danh sách CORS tại `SecurityConfig.java` trên nhánh `feature/auth-and-audit`).

## 4. Kiểm tra kết nối thật với Backend (`feature/auth-and-audit`)

1. Khởi chạy MySQL, tạo database `bluemoon` và nạp `database/auth_audit.sql` theo hướng dẫn tại `backend/README.md` (nhánh `feature/auth-and-audit`).
2. Khởi chạy backend Spring Boot ở cổng `8080` (`mvnw.cmd spring-boot:run` hoặc `./mvnw spring-boot:run`).
3. Mở **http://localhost:5173/api-test** để xác nhận `GET /api/health` trả đủ `status: "UP"` và `database: "UP"`.
4. Mở **http://localhost:5173/login** và kiểm tra luồng xác thực thật:
   - Đăng nhập bằng tài khoản mẫu trong `database/auth_audit.sql` trên nhánh `feature/auth-and-audit` (mật khẩu test chung: `BlueMoon@123`): `admin` (`ADMIN`), `qlcudan01` (`RESIDENT_MANAGER`), `thuphi01` (`FEE_COLLECTOR`), `locked01` (`LOCKED`) → gọi `GET /api/auth/csrf` rồi `POST /api/auth/login` với `credentials: 'include'`, sau đó tự động làm mới CSRF token.
   - Tải lại trang (`F5`) → tự động gọi `GET /api/users/me` để khôi phục phiên và `permissions`.
   - Kiểm tra hiển thị menu/nút theo quyền và chặn route `403` khi truy cập trái quyền.
   - Kiểm tra đổi mật khẩu tại `/profile` (`PUT /api/users/me/password`).
   - Bấm **Đăng xuất** → gọi `POST /api/auth/logout` và chuyển về `/login`.

## 5. Trạng thái tích hợp: API thật vs Mock Data

| Màn hình / Chức năng | Đường dẫn | Trạng thái hiện tại | Ghi chú |
|---|---|---|---|
| Kiểm tra kết nối Health | `/api-test` | **API thật** (`GET /api/health`) | Kiểm tra chặt `status === "UP"` và `database === "UP"`, hỗ trợ timeout & hủy request |
| Đăng nhập / Đăng xuất / Phiên / CSRF | `/login`, `AuthContext` | **API thật** (`GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/users/me`) | Có thể tạm đặt `VITE_AUTH_MODE=mock` nếu chỉ muốn xem bố cục khi chưa bật backend |
| Hồ sơ cá nhân & Đổi mật khẩu (US-03) | `/profile` | **API thật** (`GET /api/users/me`, `PUT /api/users/me/password`) | Hiển thị vai trò & danh sách `permissions` từ backend |
| Trang chính & Thống kê tài chính (US-16) | `/dashboard` | **API thật** (`GET /api/financial-statistics`) | Yêu cầu quyền `REPORT_VIEW`; tách riêng Phí bắt buộc & Đóng góp tự nguyện, lọc theo hộ/khoản thu/kỳ thu; không hiển thị số giả làm dữ liệu thật |
| Cấp tài khoản nội bộ — Admin (US-01) | `/users` | **API thật** (`POST /api/users`) | Chỉ hiển thị & cho phép với quyền `USER_MANAGE` |
| Hộ gia đình (US-04, US-15) | `/households` | **API thật** (`GET/POST/PUT /api/households`, `GET /api/households/{id}`) | Danh sách phân trang, chi tiết kèm thành viên, tạo/sửa hộ, giữ 2 chữ số thập phân cho diện tích |
| Cư dân & Biến động cư trú (US-05, US-06, US-07, US-15) | `/residents` | **API thật** (`GET/POST/PUT /api/residents`, `move-ins`/`move-outs`, `temporary-residences`, `residence-history`) | Đủ 4 tab; chọn hộ/cư dân từ API tìm kiếm & tải thêm trang (không dùng ID mặc định `1`); có `version` chống sửa đè `409 CONCURRENT_MODIFICATION` |
| Khoản thu, Kỳ thu, Phải thu, Ghi thu, Đóng góp tự nguyện, Hủy & Chứng từ (US-08..14) | `/fees` (6 tab) | **API thật** (`GET/POST /api/fees`, `periods`, `receivables`, `transactions`, `voluntary-contributions`, `cancellations`, `notice`, `receipt`) | Ghi thu chỉ nhận số nguyên đồng, khóa chống tạo khóa mới khi giao dịch trước chưa rõ kết quả; dropdown khoản/kỳ có tìm kiếm, tải thêm trang, đổi khoản xóa kỳ ngay; chứng từ thật ẩn nhãn `BẢN MẪU` |

## 6. Kết quả kiểm thử nối thật (React + Spring Boot `feature/auth-and-audit` + MySQL 8.0)

- **Môi trường kiểm thử:** Windows, Node.js, Vite 5 (`5173` / `4173`), JDK 17 (`17.0.15`), Spring Boot (`feature/auth-and-audit` commit `36eeada`), MySQL Server 8.0 (`database/auth_audit.sql`).
- **Kết quả build & preview:** `npm run build` (`47 modules transformed`, `exit 0`), `vite preview --port 4173` trả `HTTP 200 OK`.
- **Kết quả kiểm thử API & Auth thật (12/12 ĐẠT):**

| Mã | Kịch bản kiểm thử | Kết quả thực tế | Trạng thái |
|---|---|---|---|
| `TC-01` | `GET /api/health` & CORS (`5173`, `4173`) | `HTTP 200`, `status=UP`, `database=UP`, `dbPing=1`, `sampleUsersCount=4`, có `Access-Control-Allow-Credentials: true` | **ĐẠT** |
| `TC-02` | `GET /api/users/me` khi chưa đăng nhập | `HTTP 401`, `code=UNAUTHENTICATED` | **ĐẠT** |
| `TC-03` | `POST /api/auth/login` thiếu `X-XSRF-TOKEN` | `HTTP 403`, `code=CSRF_INVALID` | **ĐẠT** |
| `TC-04` | `GET /api/auth/csrf` | `HTTP 200`, `headerName=X-XSRF-TOKEN`, cấp cookie `XSRF-TOKEN` | **ĐẠT** |
| `TC-05` | Đăng nhập sai mật khẩu | `HTTP 401`, `code=INVALID_CREDENTIALS` | **ĐẠT** |
| `TC-06` | Đăng nhập tài khoản bị khóa (`locked01`) | `HTTP 403`, `code=ACCOUNT_LOCKED` | **ĐẠT** |
| `TC-07` | Đăng nhập thật `qlcudan01` (`RESIDENT_MANAGER`) | `HTTP 200`, cấp `JSESSIONID` (`HttpOnly`), trả đủ `permissions` | **ĐẠT** |
| `TC-08` | Khôi phục phiên (`F5`) qua `GET /api/users/me` | `HTTP 200`, giữ đúng `qlcudan01` & `permissions` | **ĐẠT** |
| `TC-09` | Phân quyền backend (`qlcudan01` → `GET /api/audit-logs`) | `HTTP 403`, `code=FORBIDDEN` | **ĐẠT** |
| `TC-10` | Đăng xuất thật (`POST /api/auth/logout`) & kiểm tra lại phiên | `logout HTTP 200`, gọi lại `/api/users/me` trả `HTTP 401` | **ĐẠT** |
| `TC-11` | Đăng nhập `admin` & truy cập `GET /api/audit-logs` | `login HTTP 200`, `/api/audit-logs HTTP 200` | **ĐẠT** |
| `TC-12` | Đăng nhập `thuphi01` (`FEE_COLLECTOR`) & tách quyền đọc/ghi | Có `HOUSEHOLD_READ`, `PAYMENT_RECORD`, không có `RESIDENT_CHANGE_WRITE` | **ĐẠT** |

- **Kết quả kiểm thử API Khoản thu & Kỳ thu thật trên `feature/fee-queries` (`0db5930` — gồm `feature/receivables`, 11/11 ĐẠT):**

| Mã | Kịch bản kiểm thử | Kết quả thực tế | Trạng thái |
|---|---|---|---|
| `FEE-01` | `GET /api/fees` (phân trang) | `HTTP 200`, trả danh sách khoản thu mẫu (`KT-KH`, `KT-QL`) | **ĐẠT** |
| `FEE-02` | `GET /api/fees/{feeId}/periods` | `HTTP 200`, trả danh sách kỳ thu của khoản đang chọn | **ĐẠT** |
| `FEE-03` | `POST /api/fees` tạo khoản bắt buộc (`FIXED_PER_HOUSEHOLD`) | `HTTP 201`, tạo thành công `PHI-VS-TEST` | **ĐẠT** |
| `FEE-04` | `POST /api/fees` trùng mã | `HTTP 409`, `code=FEE_CODE_ALREADY_EXISTS`, có `fieldErrors.code` | **ĐẠT** |
| `FEE-05` | `POST /api/fees` tạo khoản tự nguyện (`ACTUAL_AMOUNT`) | `HTTP 201`, tạo thành công `QUY-TN-TEST` | **ĐẠT** |
| `FEE-06` | `POST /api/fees/{feeId}/periods` tạo kỳ bắt buộc có đơn giá | `HTTP 201`, `code=2027-01`, `unitPrice=50000`, `status=OPEN` | **ĐẠT** |
| `FEE-07` | `POST /api/fees/{feeId}/periods` tạo đợt tự nguyện (`unitPrice=null`, `unit=null`) | `HTTP 201`, `code=DOT-2027-TN`, `unitPrice=null`, `unit=null` | **ĐẠT** |
| `FEE-08` | `POST` đợt tự nguyện có đơn giá | `HTTP 400`, `fieldErrors` chỉ rõ `unitPrice` & `unit` | **ĐẠT** |
| `FEE-09` | `POST` trùng mã kỳ trong cùng khoản thu | `HTTP 409`, `code=PERIOD_CODE_ALREADY_EXISTS` | **ĐẠT** |
| `FEE-10` | Phân quyền `qlcudan01` gọi `GET` & `POST /api/fees` | `HTTP 403 FORBIDDEN` cho cả `GET` và `POST` | **ĐẠT** |
| `FEE-11` | Kỳ mới tạo hiển thị ngay qua `GET /api/fees/{feeId}/periods` | `HTTP 200`, tìm thấy `2027-01` ngay lập tức | **ĐẠT** |

- **Kết quả kiểm thử API Cư trú thật trên `feature/residence-history` (`a9bc867`, 11/11 ĐẠT):**

| Mã | Kịch bản kiểm thử | Kết quả thực tế | Trạng thái |
|---|---|---|---|
| `RES-01` | `POST /api/residents/3/move-ins` (US-06) | `HTTP 201`, `eventId=7` | **ĐẠT** |
| `RES-02` | `POST /api/residents/2/move-outs` (US-06) | `HTTP 201`, `eventId=2` | **ĐẠT** |
| `RES-03` | Chuyển hộ cùng ngày (`move-out` HD001 → `move-in` HD003) | `HTTP 201`, `eventId=8` | **ĐẠT** |
| `RES-04` | `POST /api/temporary-residences` (US-07) | `HTTP 201`, trả đủ `CD001`/`HD001` & `version=0` | **ĐẠT** |
| `RES-05` | `GET /api/temporary-residences` | `HTTP 200`, trả danh sách phân trang | **ĐẠT** |
| `RES-06` | `GET /api/temporary-residences/{id}` | `HTTP 200`, `version=0` | **ĐẠT** |
| `RES-07` | `PUT /api/temporary-residences/{id}` (`version=0`) | `HTTP 200`, `endDate=2026-12-14`, tăng `version=1` | **ĐẠT** |
| `RES-08` | `PUT` bằng `version=0` cũ | `HTTP 409`, `code=CONCURRENT_MODIFICATION` | **ĐẠT** |
| `RES-09` | `GET /api/residents/2/residence-history` | `HTTP 200`, `MOVE_IN@H3` xếp trên `MOVE_OUT@H1` cùng ngày | **ĐẠT** |
| `RES-10` | `GET /api/households/1/residence-history` | `HTTP 200`, chứa sự kiện `TEMPORARY_ABSENCE` khớp `eventId` | **ĐẠT** |
| `RES-11` | Phân quyền `thuphi01` (`HOUSEHOLD_READ` không có `RESIDENT_CHANGE_WRITE`) | `GET` trả `200`, `POST` tạm trú & chuyển đi trả `403 FORBIDDEN` | **ĐẠT** |

- **Kết quả kiểm thử API Tài chính thật trên `feature/voluntary-contributions` (`752055c`) + `feature/financial-documents` (`bbad1e9`, 14/14 ĐẠT):**

| Mã | Kịch bản kiểm thử | Kết quả thực tế | Trạng thái |
|---|---|---|---|
| `FIN-01` | `POST /api/receivables` (US-09 — lập phải thu `HD004`) | `HTTP 201`, `amountDue=800000` | **ĐẠT** |
| `FIN-02` | `POST /api/transactions` (US-10 — thu nguyên đồng + `requestId`) | `HTTP 201`, tạo giao dịch thành công | **ĐẠT** |
| `FIN-03` | Retry `POST /api/transactions` cùng `requestId` | `HTTP 200`, trả lại đúng giao dịch cũ, không tạo trùng | **ĐẠT** |
| `FIN-04` | `POST /api/transactions` số lẻ `100.5` | `HTTP 400`, `fieldErrors.amount` yêu cầu số nguyên đồng | **ĐẠT** |
| `FIN-05` | `POST /api/transactions/{id}/cancellations` (US-14) | `HTTP 201`, hủy giao dịch kèm lý do | **ĐẠT** |
| `FIN-06` | `POST /api/voluntary-contributions` (US-11 — header `Idempotency-Key`) | `HTTP 201`, tạo giao dịch đóng góp tự nguyện | **ĐẠT** |
| `FIN-07` | Retry `POST /api/voluntary-contributions` cùng `Idempotency-Key` | `HTTP 200`, trả lại đúng giao dịch cũ | **ĐẠT** |
| `FIN-08` | `GET /api/voluntary-contributions` & `/{id}` | `HTTP 200`, trả đủ `householdCode` & `collectedBy.fullName` | **ĐẠT** |
| `FIN-09` | Dùng lại `Idempotency-Key` cho số tiền khác | `HTTP 409`, `code=IDEMPOTENCY_KEY_CONFLICT` | **ĐẠT** |
| `DOC-01` | `GET /api/receivables` sau khi hủy giao dịch | `HTTP 200`, số dư `HD004` hoàn lại đúng `800.000` | **ĐẠT** |
| `DOC-02` | `GET /api/transactions` | `HTTP 200`, có đủ giao dịch bắt buộc & tự nguyện | **ĐẠT** |
| `DOC-03` | `GET /api/receivables/{id}/notice` (US-12) | `HTTP 200`, `PAYMENT_NOTICE`, `remainingAmount=800000` | **ĐẠT** |
| `DOC-04` | `GET /api/transactions/{volId}/receipt` (US-13 tự nguyện) | `HTTP 200`, có `amountInWords` và `collectedBy.fullName` | **ĐẠT** |
| `DOC-05` | `GET /api/transactions/{mandTxId}/receipt` (đã hủy) | `HTTP 200`, `transactionStatus=CANCELLED` kèm lý do hủy | **ĐẠT** |

- **Kết quả kiểm thử trọn luồng trên `feature/households-and-residents` (`a20874b`) & `feature/us11-integration` (`6e6c0f6`, 11/11 ĐẠT):**

| Mã | Luồng kiểm thử trọn vẹn | Kết quả thực tế | Trạng thái |
|---|---|---|---|
| `E2E-A1` | US-01 `POST /api/users` (`admin` 201, `qlcudan01` 403) | `admin=201`, `qlcudan01=403` | **ĐẠT** |
| `E2E-A2` | US-04 Hộ gia đình (`POST` → `PUT` → `GET` chi tiết & danh sách) | `create=201`, `update=200`, `area=72.5` | **ĐẠT** |
| `E2E-A3` | US-05 Cư dân (tạo chưa có hộ, tạo chủ hộ, sửa, chi tiết) | `cd007=201`, `cd008=201`, `detailHh=HD005` | **ĐẠT** |
| `E2E-A4` | Luồng Hộ mới → Cư dân → Move-in → Tạm vắng → Lịch sử | `mvIn=201`, `tmp=201`, `histCount=3` | **ĐẠT** |
| `E2E-B1` | `GET /api/fees` & `GET /api/fees/1/periods` | `fees=2`, `periods=2` | **ĐẠT** |
| `E2E-B2` | `POST /api/receivables` (US-09) | `HTTP 201`, `amountDue=800000` | **ĐẠT** |
| `E2E-B3` | `POST /api/transactions` + retry cùng `requestId` | `create=201`, `retry=200`, cùng `txId=5` | **ĐẠT** |
| `E2E-B4` | `GET /api/transactions/{id}/receipt` (US-13) | `HTTP 200`, `remaining=500000`, có `amountInWords` | **ĐẠT** |
| `E2E-B5` | `GET /api/financial-statistics?householdId=4` sau thu (US-16) | `due=800000`, `paid=300000`, `rem=500000` | **ĐẠT** |
| `E2E-B6` | Hủy giao dịch US-14 → số dư US-16 khôi phục | `cancel=201`, `paid=0`, `rem=800000` | **ĐẠT** |
| `E2E-B7` | Đóng góp tự nguyện US-11 → US-16 tách riêng | `vol=150000`, `mandPaid=0` | **ĐẠT** |

## 7. Các điểm còn chờ phía Backend để tích hợp tiếp (Mục 5)

- CSDL đã tích hợp xong giữa `feature/database` (`b3e310a`) và `feature/auth-and-audit` (`36eeada`) — chạy theo đúng thứ tự: `database/auth_audit.sql` → `bluemoon_sql/01_bluemoon_schema.sql` → `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql` → `bluemoon_sql/02_bluemoon_seed_mvp.sql`.
- Các module nghiệp vụ trên backend (Hộ gia đình, Cư dân, Chuyển đến/Chuyển đi, Tạm trú/Tạm vắng, Đóng góp tự nguyện, Thông báo & Biên nhận) hiện đã có hợp đồng thiết kế đầy đủ trên nhánh `docs/api`, đang chờ triển khai controller/service phía Spring Boot để nối thay dữ liệu mock theo đúng thứ tự tích hợp.
- Quy tắc chuyển đi cùng ngày trong `docs/design/api-residence-movements.md` đang chờ Quang Huy cập nhật bản cuối.
