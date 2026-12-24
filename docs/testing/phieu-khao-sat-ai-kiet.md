# PHIẾU KHẢO SÁT SỬ DỤNG AI

**Dự án:** BlueMoon – Nhóm 25 – IT3180  
**Họ tên:** Nguyễn Trần Tuấn Kiệt — **MSSV:** `202416257`  
**Phạm vi phụ trách dự kiến:** Frontend React, tích hợp API và kiểm thử giao diện.  
**Ngày điền:** `24/12/2026`  
**Nhánh/commit bàn giao chính:** Nhánh `feature/frontend-and-residency-design` (đã tích hợp lên `integration/mvp` `799f051` và cập nhật dọn giao diện hoàn thiện).

> *Quy trình làm việc xuyên suốt: Bản thân chủ động đọc yêu cầu/hợp đồng của nhóm, lên ý tưởng cấu trúc màn hình và luồng thao tác → giao AI triển khai mã nguồn theo từng chặng → bản thân trực tiếp chạy thử, kiểm tra lại trên trình duyệt với backend + MySQL thật, phát hiện điểm chưa phù hợp để chỉnh sửa.*

---

## 1. Công cụ AI đã sử dụng

| Công cụ / mô hình (nếu biết) | Hình thức, mục đích | Khoảng thời gian |
| :--- | :--- | :--- |
| **Antigravity (Google DeepMind)** | Agent hỗ trợ lập trình trong workspace: triển khai mã nguồn React (pages, components, API client) theo ý tưởng và yêu cầu nghiệp vụ tôi đưa ra, hỗ trợ rà soát lỗi, chạy kịch bản kiểm thử tích hợp và chụp ảnh màn hình. | 11/2026 – 12/2026 (từ khởi tạo tuần 1 đến hoàn thiện tích hợp MVP) |

---

## 2. Mức độ sử dụng AI theo từng phần việc

*(Quy ước: `0` = tự làm; `1` = AI gợi ý/giải thích/soát lỗi, tự tạo sản phẩm; `2` = AI tạo bản nháp/một phần, tự sửa đáng kể; `3` = sản phẩm giữ phần lớn kết quả AI, tự kiểm chứng. Khi phân vân giữa hai mức, chọn mức cao hơn.)*

| Công việc / mã liên quan | Mức 0–3 / N/A | AI đã làm gì? | Tự làm / kiểm chứng thế nào? |
| :--- | :---: | :--- | :--- |
| **Thiết kế UI, cấu trúc React, router, component** *(Ch. 6–7)* | **3** | Triển khai khung React + Vite, `Layout.jsx`, định tuyến `App.jsx`, `ProtectedRoute.jsx`, bộ chọn phân trang `EntitySelectors.jsx` và tài liệu `ui-and-documents.md` theo yêu cầu tôi đề xuất. | Tôi lên ý tưởng bố cục, phân nhóm màn hình/tab theo nghiệp vụ chung cư và thống nhất với nhóm; trực tiếp chạy demo kiểm tra lại trên trình duyệt, tự phát hiện các nhãn kỹ thuật `(POST /api/...)` còn lộ trên tiêu đề giao diện và yêu cầu dọn sạch cho gọn đẹp. |
| **Đăng nhập, cấp tài khoản, hồ sơ và AuthContext** *(US-01–03)* | **3** | Viết mã `AuthContext.jsx`, `httpClient.js` (cookie session + xoay vòng `X-XSRF-TOKEN`), `LoginPage.jsx`, `ProfilePage.jsx`, `UsersAdminPage.jsx` theo đúng hợp đồng Auth/CSRF. | Tôi làm việc trực tiếp với Nhật Huy để chốt quy trình CSRF/CORS, chỉ định thứ tự gọi API và cơ chế giữ phiên; tự kiểm tra lại trên trình duyệt các ca sai mật khẩu, tài khoản bị khóa, `F5` giữ phiên, phân quyền `403` và đăng xuất; tiếp nhận review lỗi logout/timeout để yêu cầu sửa triệt để. |
| **Hộ, cư dân, biến động và tra cứu cư trú** *(US-04–07, 15)* | **3** | Triển khai `HouseholdsPage.jsx`, `ResidentsPage.jsx`, `ResidentProfilesPanel.jsx`, nối API thật từ nhánh Hưng & Nhật Huy (bao gồm `version` chống sửa đè US-07 và lịch sử cư trú US-15). | Tôi phối hợp Hưng, Thăng, Nhật Huy thống nhất mô hình cư trú và cách hiển thị (ngày kết thúc không áp dụng hiện `—`); tự kiểm tra lại từng tab trên dữ liệu MySQL thật (`HD001`–`HD004`, `CD001`–`CD006`, sự kiện `MOVE_IN`, chi tiết hộ). |
| **Khoản/kỳ/phải thu, ghi thu và hủy** *(US-08–10, 14)* | **3** | Triển khai `FeesPage.jsx`, `ReceivablesPanel.jsx`, `PaymentsPanel.jsx`, `TransactionsPanel.jsx`, xử lý tiền nguyên đồng VND, giữ `requestId` khi retry, hủy giao dịch và cập nhật lại số dư. | Tôi phối hợp Quang Huy & Thăng chia chặng tích hợp và chốt hợp đồng POST/GET; trực tiếp kiểm tra lại luồng lập phải thu → ghi thu → hủy giao dịch → đối chiếu số dư, đồng thời rà soát và yêu cầu siết chặt khóa chống gửi trùng & dropdown phân trang. |
| **Tự nguyện, thông báo, biên nhận, dashboard** *(US-11–13, 16)* | **3** | Triển khai đóng góp tự nguyện dùng `Idempotency-Key` (US-11), mẫu in Thông báo & Biên nhận thật (`DocumentViewerPanel.jsx`), và màn hình thống kê thật `DashboardPage.jsx` (US-16). | Tôi lên yêu cầu bỏ nhãn `BẢN MẪU` khi hiển thị dữ liệu thật và chỉ dùng tiền bằng chữ từ backend; trực tiếp mở kiểm tra lại mẫu Thông báo (`700.000 đ`), Biên nhận (`100.000 đ`, dòng bằng chữ, khu vực chữ ký) và số liệu Dashboard trên MySQL thật. |
| **Tích hợp API, xử lý lỗi, kiểm thử UI và demo** *(Ch. 8–9)* | **3** | Hỗ trợ viết kịch bản kiểm thử liên hoàn 13 bước (`MVP-01`→`MVP-13`), chạy `vite build`, hỗ trợ chụp 19 ảnh màn hình và tổng hợp bảng kết quả kiểm thử `docs/testing/ui-e2e-report-kiet.md`. | Tôi tự cấu hình MySQL 8.0 cục bộ (xử lý lỗi trigger `log_bin_trust_function_creators`), trực tiếp theo dõi quá trình chạy demo thật trên máy, tự kiểm tra lại toàn bộ 19 ảnh chụp và báo cáo trước khi bàn giao nhóm. |

**Bổ sung công việc ngoài bảng (nếu có):** Lên danh sách câu hỏi chốt nghiệp vụ với từng thành viên backend; đồng bộ tài liệu `docs/design/ui-and-documents.md`, `docs/design/residency-changes.md` và `frontend/README.md` theo bản hợp đồng cuối của nhóm.

---

## 3. Nhật ký tình huống sử dụng AI

### Tình huống 1 — Lỗi xử lý đăng xuất và timeout đọc response body

| Thông tin | Tình huống 1 – nội dung tự điền |
| :--- | :--- |
| **Ngày / Sprint; công việc, mã US/NFR** | `12/12/2026` — Giai đoạn tích hợp Auth/CSRF; xử lý lỗi đăng xuất và timeout HTTP client (`US-02`, NFR độ tin cậy). |
| **Công cụ/mô hình; prompt chính (hoặc trích đoạn)** | Antigravity — Prompt tóm tắt: *"Xử lý lỗi đăng xuất: hiện frontend vẫn xóa trạng thái người dùng khi API đăng xuất thất bại... Sửa timeout trong `httpClient.js`: hiện timer được dọn khi nhận response, trước khi đọc xong nội dung..."* |
| **Kết quả AI tạo ra; giữ/sửa/bỏ và lý do** | **Kết quả AI ban đầu (`44b8800`) có lỗi logic:** (1) Khi `POST /api/auth/logout` thất bại, hàm `logout()` vẫn xóa `user` ở client khiến giao diện tưởng đã thoát trong khi session server vẫn còn; (2) `httpClient.js` xóa `clearTimeout` ngay khi nhận response headers, trước khi đọc xong JSON body. **Đã yêu cầu sửa bỏ** hai hành vi này: giữ phiên + thông báo cho thử lại khi logout lỗi, và giữ `AbortController` cho đến khối `finally` sau khi đọc xong body. |
| **Việc bản thân thực hiện; cách kiểm chứng và kết quả** | Tôi đối chiếu phản hồi review của nhóm, xác định rõ yêu cầu cần sửa cho AI, sau đó kiểm tra lại bản build (`npm run build`), chạy demo kết nối backend Spring Boot + MySQL thật và xác nhận luồng đăng nhập/đăng xuất/`F5` hoạt động chính xác. |
| **Mức AI 0–3; link chat/PR/commit/test hoặc đường dẫn tệp** | Mức **3** — Commit `0f6f3b3` (nhánh `feature/frontend-and-residency-design`); tệp `frontend/src/context/AuthContext.jsx`, `frontend/src/api/httpClient.js`. |

### Tình huống 2 — Lỗi chống gửi trùng khi timeout, dropdown thiếu phân trang và nhãn kỹ thuật trên UI

| Thông tin | Tình huống 2 – nội dung tự điền |
| :--- | :--- |
| **Ngày / Sprint; công việc, mã US/NFR** | `21/12/2026 – 24/12/2026` — Hoàn thiện tài chính, hộ/cư dân và rà soát giao diện báo cáo (`US-09`, `US-10`, `US-11`, Chương 7–9). |
| **Công cụ/mô hình; prompt chính (hoặc trích đoạn)** | Antigravity — Prompt tóm tắt: *"Sửa chống gửi trùng trong `PaymentsPanel.jsx`: khi timeout/mất kết nối chưa rõ kết quả, giữ nguyên khóa và dữ liệu để retry... Hoàn thiện dropdown khoản thu/kỳ thu hỗ trợ tìm kiếm/tải thêm trang... Dọn bỏ các nhãn kỹ thuật `(POST /api/fees)` trên giao diện và chụp lại bộ ảnh sạch."* |
| **Kết quả AI tạo ra; giữ/sửa/bỏ và lý do** | **Kết quả AI ban đầu (`4d99840`) chưa đạt yêu cầu nghiệp vụ & UX:** (1) Dropdown chỉ nạp cố định 50 bản ghi đầu và không xóa kỳ thu ngay khi đổi khoản thu; (2) Form ghi thu vẫn cho tạo khóa mới dù giao dịch trước chưa rõ kết quả do timeout; (3) Trên tiêu đề các màn hình còn hiển thị chuỗi kỹ thuật `(POST /api/fees)`, `(GET /api/households)` không phù hợp với người dùng cuối. **Đã yêu cầu sửa:** tách `EntitySelectors.jsx` có tìm kiếm/phân trang, khóa tạo khóa mới khi giao dịch chưa rõ kết quả, và dọn sạch các nhãn API trên tiêu đề nghiệp vụ. |
| **Việc bản thân thực hiện; cách kiểm chứng và kết quả** | Tôi tự rà soát giao diện và ảnh chụp, đối chiếu với phản hồi nhóm và các file `api-payments.md`, `api-voluntary-contributions.md`, `api-financial-queries.md`; cho chạy lại kiểm thử liên hoàn 13 bước (`MVP-01`→`MVP-13`, đạt 13/13), build sạch và kiểm tra lại toàn bộ 19 ảnh màn hình mới trước khi bàn giao. |
| **Mức AI 0–3; link chat/PR/commit/test hoặc đường dẫn tệp** | Mức **3** — Commit `6bc75b9` và commit dọn UI/bàn giao kiểm thử trên `feature/frontend-and-residency-design`; tệp `frontend/src/components/finance/PaymentsPanel.jsx`, `frontend/src/components/finance/ReceivablesPanel.jsx`, `frontend/src/components/EntitySelectors.jsx`, báo cáo `docs/testing/ui-e2e-report-kiet.md`. |

---

## 4. Tự đánh giá và xác nhận

- **Sản phẩm tiêu biểu và phần tự làm (kèm link):**
  - Toàn bộ ứng dụng Frontend React tích hợp đủ các luồng MVP (`US-01` → `US-16`) tại `frontend/` (nhánh `feature/frontend-and-residency-design`, đã merge vào `integration/mvp` `799f051`), kèm bộ 19 ảnh chụp màn hình thực tế và báo cáo kiểm thử giao diện trọn luồng tại `docs/testing/ui-e2e-report-kiet.md` và `docs/testing/screenshots/`.
  - Vai trò trực tiếp của bản thân: lên ý tưởng bố cục màn hình và thứ tự tích hợp theo từng chặng; trao đổi chốt hợp đồng API/DB với Quang Huy, Nhật Huy, Hưng, Thăng; giao việc rõ ràng cho AI triển khai; tự cài đặt/vận hành môi trường MySQL–Spring Boot–Vite, trực tiếp chạy demo kiểm tra lại từng màn hình, phát hiện các điểm chưa hợp lý (lỗi logout, timeout, chống gửi trùng, nhãn kỹ thuật trên UI) để yêu cầu hoàn thiện.

- **Phần có AI hỗ trợ; lỗi/hạn chế còn lại hoặc việc không giao cho AI:**
  - AI hỗ trợ phần lớn việc sinh mã React, viết lớp gọi API và tạo kịch bản kiểm thử tích hợp theo chỉ đạo của tôi.
  - Những việc **không giao cho AI**: thống nhất quyết định nghiệp vụ/hợp đồng API với các thành viên trong nhóm, quản lý mật khẩu/cấu hình MySQL cục bộ, và đánh giá trực quan chất lượng giao diện trước khi chốt nộp.
  - Hạn chế còn lại: chưa xây dựng bộ unit test frontend riêng cho từng component bằng Vitest/React Testing Library (hiện kiểm chứng bằng `vite build`, kiểm thử tích hợp liên hoàn 13 bước và kiểm thử giao diện trực tiếp trên trình duyệt).

- **Kỹ năng đã học, kỹ năng còn yếu; nếu làm lại sẽ thay đổi gì:**
  - **Đã học:** Hiểu rõ luồng tích hợp React – Spring Boot với cookie session + CSRF (`X-XSRF-TOKEN`), cơ chế idempotency (`requestId`/`Idempotency-Key`), chống sửa đè bằng `version` (`409`), cách chia chặng tích hợp theo hợp đồng API và kỹ năng kiểm thử/rà soát kết quả do AI tạo ra.
  - **Còn yếu:** Khả năng tự viết mã React phức tạp hoàn toàn không cần AI hỗ trợ và viết test tự động phía frontend.
  - **Nếu làm lại:** Sẽ chủ động tự viết các phần nền tảng (`AuthContext`, `httpClient`, form mẫu) trước khi nhờ AI mở rộng các màn hình tương tự, và đặt tiêu chuẩn hiển thị UI sạch ngay từ đầu để tránh phải dọn lại nhãn kỹ thuật ở bước cuối.

- **Người rà soát độc lập (nếu có), minh chứng kiểm thử/bàn giao:**
  - Rà soát code/API/tích hợp bởi các thành viên nhóm: Quang Huy (review hợp đồng API, giao diện và merge vào `integration/mvp`), Nhật Huy (phối hợp kiểm thử Auth/CSRF và cư trú), Hưng & Thăng (phối hợp kiểm thử hộ/cư dân và tài chính).
  - Minh chứng: nhánh `feature/frontend-and-residency-design`, nhánh `integration/mvp` (`799f051`), báo cáo `docs/testing/ui-e2e-report-kiet.md` và 19 ảnh màn hình trong `docs/testing/screenshots/`.

- **Xác nhận:** Các thông tin trên phản ánh công việc thực tế của tôi. Họ tên: **Nguyễn Trần Tuấn Kiệt**
