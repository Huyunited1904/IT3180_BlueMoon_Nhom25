# Báo cáo ảnh chụp màn hình thực tế & Kết quả kiểm thử giao diện trọn luồng

- **Dự án:** Hệ thống quản lý chung cư BlueMoon (IT3180 — Nhóm 25)
- **Người thực hiện:** Nguyễn Trần Tuấn Kiệt (MSSV: `202416257`)
- **Phạm vi báo cáo:**
  - **Mục 1 (phục vụ Chương 7 & Chương 9):** Bộ 19 ảnh chụp màn hình chức năng thực tế từ ứng dụng chạy thật với backend + MySQL.
  - **Mục 3 (phục vụ Chương 8):** Kết quả kiểm thử giao diện trọn luồng (UI E2E trên trình duyệt thật) và đối chiếu kiểm thử liên hoàn 13 bước trên nhánh tích hợp.
- **Nhánh kiểm thử:** `integration/mvp` (commit `799f051`, đồng bộ 100% mã nguồn `frontend/` với nhánh `feature/frontend-and-residency-design` commit `6bc75b9`)
- **Môi trường chạy thật:**
  - Frontend: React 18 + Vite 5 (`http://localhost:5173`, viewport desktop `1366×900`)
  - Backend: Spring Boot 3 / JDK 17 (`http://localhost:8080`)
  - CSDL: MySQL 8.0 (`bluemoon`, nạp sạch 4 file SQL theo đúng thứ tự: `auth_audit.sql` → `01_bluemoon_schema.sql` → `03_bluemoon_quan_he_cu_tru.sql` → `02_bluemoon_seed_mvp.sql`)
- **Ngày kiểm thử:** 24/12/2026

---

## Phần 1. Danh mục ảnh chụp các màn hình chức năng thực tế (Mục 1 — Chương 7, 9)

Toàn bộ ảnh chụp được lưu tại thư mục [`docs/testing/screenshots/`](./screenshots/) (định dạng `.png`, chụp trực tiếp từ trình duyệt kết nối backend + MySQL thật, không dùng dữ liệu giả).

| STT | Tệp ảnh | Màn hình / Chức năng | User Story | Điểm kiểm chứng nổi bật trên ảnh |
| :-: | :--- | :--- | :---: | :--- |
| 01 | [`01_api_health.png`](./screenshots/01_api_health.png) | Kiểm tra kết nối API (`/api-test`) | Hạ tầng | `GET /api/health` trả `HTTP 200`, `status: UP`, `database: UP`, `dbPing: 1`, `sampleUsersCount: 4` |
| 02 | [`02_login.png`](./screenshots/02_login.png) | Đăng nhập hệ thống (`/login`) | US-02 | Giao diện đăng nhập, hiển thị lỗi tiếng Việt rõ ràng khi sai mật khẩu / tài khoản bị khóa |
| 03 | [`03_dashboard_statistics.png`](./screenshots/03_dashboard_statistics.png) | Bảng điều khiển thống kê thu chi (`/dashboard`) | US-16 | Số liệu thật từ backend: Tổng phải thu `2.050.000 đ`, Đã thu hợp lệ `700.000 đ`, Còn thiếu `1.350.000 đ`, Đóng góp tự nguyện `100.000 đ` |
| 04 | [`04_admin_create_user.png`](./screenshots/04_admin_create_user.png) | Quản lý & cấp tài khoản (`/users`) | US-01 | Form cấp tài khoản mới cho `ADMIN` có quyền `USER_MANAGE` |
| 05 | [`05_profile.png`](./screenshots/05_profile.png) | Hồ sơ cá nhân & phân quyền (`/profile`) | US-02, US-03 | Hiển thị thông tin `admin`, vai trò `ADMIN`, danh sách đủ 9 quyền từ `GET /api/users/me` và form đổi mật khẩu |
| 06 | [`06_households_detail.png`](./screenshots/06_households_detail.png) | Quản lý hộ gia đình & chi tiết hộ (`/households`) | US-04 | Danh sách hộ thật (`HD001`–`HD004`), panel chi tiết `HD001` hiển thị thành viên `CD001`, `CD002` |
| 07 | [`07_residents_profiles.png`](./screenshots/07_residents_profiles.png) | Hồ sơ cư dân (`/residents` — Tab Hồ sơ) | US-05 | Danh sách 6 cư dân thật (`CD001`–`CD006`), tìm kiếm, lọc và tạo/sửa hồ sơ |
| 08 | [`08_residents_movements.png`](./screenshots/08_residents_movements.png) | Biến động chuyển đến / chuyển đi (`/residents` — Tab Biến động) | US-06 | Form chọn hộ & cư dân từ API thật, ngày hiệu lực kiểu `DATE`, lý do |
| 09 | [`09_temporary_residences.png`](./screenshots/09_temporary_residences.png) | Tạm trú / Tạm vắng (`/residents` — Tab Tạm trú/Tạm vắng) | US-07 | Danh sách 2 bản ghi tạm trú/tạm vắng thật, form tạo/sửa có hỗ trợ `version` chống sửa đè |
| 10 | [`10_residence_history.png`](./screenshots/10_residence_history.png) | Lịch sử cư trú (`/residents` — Tab Lịch sử) | US-06, US-07 | Tra cứu lịch sử hộ `HD001` hiển thị 2 sự kiện `MOVE_IN`; ngày kết thúc không áp dụng hiển thị `—` |
| 11 | [`11_fees_list.png`](./screenshots/11_fees_list.png) | Danh mục khoản thu (`/fees` — Tab Khoản thu) | US-08 | Hiển thị khoản thu thật (`KT-KH`, `KT-QL`) và form tạo khoản thu (chỉ hiện với quyền `FEE_CONFIG`) |
| 12 | [`12_fee_periods.png`](./screenshots/12_fee_periods.png) | Kỳ / Đợt thu (`/fees` — Tab Kỳ/Đợt thu) | US-08 | Hiển thị đợt thu thật (`DOT-2026-KH`), dropdown chọn khoản thu phân trang từ API |
| 13 | [`13_receivables.png`](./screenshots/13_receivables.png) | Khoản phải thu (`/fees` — Tab Khoản phải thu) | US-09 | Danh sách 3 khoản phải thu thật, hiển thị phải thu / đã thu / còn thiếu và nút mở Thông báo thu tiền |
| 14 | [`14_payment_notice.png`](./screenshots/14_payment_notice.png) | Mẫu in Thông báo thu tiền (Modal) | US-12 | Chứng từ thật của khoản phải thu `#1` (`HD001`, `700.000 đ`), đầy đủ chữ ký, **không** còn nhãn `BẢN MẪU` |
| 15 | [`15_payments_mandatory.png`](./screenshots/15_payments_mandatory.png) | Ghi nhận thu phí bắt buộc (`/fees` — Tab Thu phí) | US-10 | Form chọn khoản phải thu, nhập số nguyên đồng VND, cơ chế giữ nguyên `requestId` chống gửi trùng |
| 16 | [`16_voluntary_contributions.png`](./screenshots/16_voluntary_contributions.png) | Đóng góp tự nguyện (`/fees` — Tab Đóng góp tự nguyện) | US-11 | Form chọn hộ hoạt động, khoản thu tự nguyện, đợt `OPEN`, dùng `Idempotency-Key` |
| 17 | [`17_transactions.png`](./screenshots/17_transactions.png) | Lịch sử giao dịch & Hủy giao dịch (`/fees` — Tab Giao dịch) | US-10, US-11, US-14 | Danh sách giao dịch thật, thao tác mở Biên nhận và nút Hủy giao dịch kèm lý do |
| 18 | [`18_payment_receipt.png`](./screenshots/18_payment_receipt.png) | Mẫu in Biên nhận thu tiền (Modal) | US-13 | Chứng từ thật `GD-2026-KH-0001` (`100.000 đ`), hiển thị dòng `"Bằng chữ: Một trăm nghìn đồng chẵn."` từ backend, khu vực chữ ký người nộp/người thu, **không** có nhãn `BẢN MẪU` |
| 19 | [`19_rbac_403.png`](./screenshots/19_rbac_403.png) | Kiểm soát phân quyền truy cập (`403`) | US-02 (RBAC) | Tài khoản `qlcudan01` (`RESIDENT_MANAGER`) bị ẩn menu `/fees`, `/users` và bị chặn với màn hình `403` khi truy cập trực tiếp `/fees` |

---

## Phần 2. Kết quả kiểm thử giao diện trọn luồng (Mục 3 — Chương 8)

### 2.1. Kiểm thử giao diện trực tiếp trên trình duyệt (UI End-to-End)

- **Tổng số nhóm kịch bản UI:** `9/9 ĐẠT (100%)`
- **Lỗi Console / Network bất thường trên các yêu cầu hợp lệ:** `0`
- **Bố cục hiển thị (`1366×900`):** Sidebar, bảng dữ liệu rộng, modal chứng từ đều hiển thị đầy đủ, không vỡ khung.

| Mã ca | Kịch bản kiểm thử giao diện | Các bước thực hiện trên trình duyệt | Kết quả mong đợi | Kết quả thực tế | Đánh giá |
| :---: | :--- | :--- | :--- | :--- | :---: |
| `UI-01` | Kiểm tra sức khỏe hệ thống (`/api-test`) | Mở `/api-test`, kiểm tra gọi `GET /api/health` | Chỉ báo thành công khi JSON phản hồi đủ `status: UP`, `database: UP` | HTTP 200, hiển thị `UP`, `database: UP`, `dbPing: 1`, `sampleUsersCount: 4` | **ĐẠT** |
| `UI-02` | Đăng nhập sai mật khẩu, tài khoản bị khóa & đăng nhập thành công | 1) Nhập `admin` / `WrongPass123`<br>2) Nhập `locked01` / `BlueMoon@123`<br>3) Nhập `admin` / `BlueMoon@123` | Báo lỗi tiếng Việt cho 2 ca lỗi; ca hợp lệ đăng nhập thành công, chuyển tới `/dashboard` và tự xoay vòng CSRF token | 2 ca lỗi báo thông báo rõ ràng; ca hợp lệ chuyển vào `/dashboard` không lỗi | **ĐẠT** |
| `UI-03` | Thống kê tổng quan US-16 & giữ phiên khi `F5` | Xem số liệu tại `/dashboard`, nhấn tải lại trang (`F5`) | Số liệu lấy từ API thật; sau `F5` gọi `GET /api/users/me` giữ nguyên phiên đăng nhập | Hiển thị đúng `2.050.000 đ` / `700.000 đ` / `1.350.000 đ` / `100.000 đ`; `F5` giữ nguyên phiên | **ĐẠT** |
| `UI-04` | Cấp tài khoản (`/users`) & Hồ sơ cá nhân (`/profile`) | Mở `/users` và `/profile` với tài khoản `admin` | Form US-01 hiển thị cho quyền `USER_MANAGE`; `/profile` hiển thị đúng thông tin và danh sách quyền | Hiển thị đầy đủ form tạo tài khoản, thông tin `admin` và 9 quyền từ backend | **ĐẠT** |
| `UI-05` | Quản lý hộ gia đình (`/households`) | Mở `/households`, bấm `Chi tiết` trên hộ `HD001` | Nạp danh sách hộ thật; xem chi tiết thấy danh sách thành viên thuộc hộ | Nạp đủ `HD001`–`HD004`; chi tiết `HD001` hiển thị `CD001`, `CD002` | **ĐẠT** |
| `UI-06` | Cư dân, biến động & lịch sử (`/residents`) | Duyệt đủ 4 tab: Hồ sơ cư dân, Chuyển đến/đi, Tạm trú/tạm vắng, Lịch sử cư trú (lọc theo `HD001`) | Nạp đủ 6 cư dân, 2 bản ghi tạm trú/tạm vắng; lịch sử `HD001` trả 2 sự kiện `MOVE_IN` | Tất cả 4 tab tải dữ liệu thật mượt, định dạng ngày kết thúc `—` đúng quy ước | **ĐẠT** |
| `UI-07` | Quản lý tài chính & chứng từ thật (`/fees`) | Duyệt 6 tab: Khoản thu, Kỳ thu, Khoản phải thu → mở Thông báo thu tiền `#1`; Thu phí bắt buộc; Đóng góp tự nguyện; Giao dịch → mở Biên nhận `GD-2026-KH-0001` | Dữ liệu thật từ backend; chứng từ Thông báo & Biên nhận hiển thị đầy đủ tiền bằng chữ, chữ ký, không gắn nhãn `BẢN MẪU` | Hiển thị đủ dữ liệu thật; Thông báo `#1` (`700.000 đ`) và Biên nhận `GD-2026-KH-0001` (`100.000 đ`, `"Một trăm nghìn đồng chẵn."`) đúng chuẩn | **ĐẠT** |
| `UI-08` | Đăng xuất & Phân quyền theo vai trò (RBAC) | Đăng xuất `admin`, đăng nhập `qlcudan01` (`RESIDENT_MANAGER`), kiểm tra sidebar và truy cập trực tiếp `/fees` | Menu `/fees`, `/users` bị ẩn; truy cập trực tiếp `/fees` hiển thị màn hình chặn `403` | Sidebar ẩn đúng 2 mục không có quyền; vào `/fees` hiện màn hình `403` rõ ràng | **ĐẠT** |
| `UI-09` | Đăng xuất cuối phiên & thu hồi trạng thái | Bấm Đăng xuất từ tài khoản `qlcudan01` | Gọi `POST /api/auth/logout` kèm CSRF token, xóa trạng thái người dùng và quay về `/login` | Đăng xuất thành công, chuyển về `/login`, không lỗi console | **ĐẠT** |

### 2.2. Đối chiếu kiểm thử tích hợp liên hoàn 13 bước (Frontend Preview + Backend `integration/mvp`)

Bên cạnh kiểm thử tương tác trực tiếp trên trình duyệt ở mục 2.1, toàn bộ luồng nghiệp vụ ghi/đọc có thay đổi dữ liệu (bao gồm tạo mới, cập nhật, chống gửi trùng, hủy giao dịch và cập nhật số dư) đã được kiểm thử tự động liên hoàn qua proxy frontend (`npm run preview` cổng `4173` → backend `8080` → MySQL `bluemoon`) trên cùng bản `integration/mvp` (`799f051`) với kết quả **13/13 ĐẠT**:

| Mã bước | Luồng nghiệp vụ tích hợp | Kết quả kiểm chứng | Trạng thái |
| :---: | :--- | :--- | :---: |
| `MVP-01` | `GET /api/health` | `status: UP`, `database: UP` | **ĐẠT** |
| `MVP-02` | Đăng nhập `admin` + lấy/xoay vòng CSRF + `GET /api/users/me` | Phiên cookie `JSESSIONID` + `X-XSRF-TOKEN` hoạt động ổn định | **ĐẠT** |
| `MVP-03` | Cấp tài khoản mới (US-01) | Tạo tài khoản thành công, kiểm tra quyền `USER_MANAGE` | **ĐẠT** |
| `MVP-04` | Tạo & sửa hộ gia đình (US-04) | Lưu MySQL thành công, trả về đúng mã hộ & diện tích | **ĐẠT** |
| `MVP-05` | Tạo hồ sơ cư dân (US-05) | Gắn hộ chính hợp lệ và hỗ trợ hồ sơ chưa có hộ chính | **ĐẠT** |
| `MVP-06` | Chuyển đến / chuyển đi (US-06) | Ghi nhận biến động ngày `DATE`, cập nhật trạng thái cư trú | **ĐẠT** |
| `MVP-07` | Tạm trú / tạm vắng & chống sửa đè `version` (US-07) | Tạo mới, cập nhật tăng `version`, gửi `version` cũ trả `409 CONCURRENT_MODIFICATION` | **ĐẠT** |
| `MVP-08` | Tra cứu lịch sử cư trú | Trả đúng sự kiện `MOVE_IN`/`MOVE_OUT`/`TEMPORARY_*` | **ĐẠT** |
| `MVP-09` | Tạo khoản thu & kỳ thu (US-08) | Validation đúng cho khoản bắt buộc và tự nguyện | **ĐẠT** |
| `MVP-10` | Lập khoản phải thu & xem Thông báo thu tiền (US-09, US-12) | Tính đúng số tiền phải thu, trả JSON thông báo đầy đủ | **ĐẠT** |
| `MVP-11` | Ghi thu phí bắt buộc + Idempotency + Biên nhận (US-10, US-13) | Gửi lại cùng `requestId` không tạo trùng giao dịch; biên nhận có `amountInWords` khớp `amount` | **ĐẠT** |
| `MVP-12` | Ghi nhận đóng góp tự nguyện + `Idempotency-Key` (US-11) | Dùng header `Idempotency-Key`, chỉ nhận số nguyên đồng VND | **ĐẠT** |
| `MVP-13` | Hủy giao dịch & đối chiếu số dư + Thống kê US-16 (US-14, US-16) | Sau hủy, trạng thái giao dịch chuyển `CANCELLED`, số dư còn thiếu và thống kê US-16 cập nhật khớp ngay | **ĐẠT** |
