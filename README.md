# BlueMoon — Quản lý cư dân và thu phí chung cư

Bài tập lớn môn **Nhập môn Công nghệ phần mềm — IT3180**, **Nhóm 25**.

BlueMoon là ứng dụng web nội bộ hỗ trợ Ban quản trị và nhân sự được phân quyền quản lý hộ gia đình, cư dân, biến động cư trú và hoạt động thu phí chung cư.

## 1. Chức năng chính

- Cấp tài khoản nội bộ, đăng nhập, đăng xuất và đổi mật khẩu.
- Quản lý hồ sơ hộ gia đình, căn hộ và cư dân.
- Ghi nhận chuyển đến, chuyển đi, tạm trú, tạm vắng và tra cứu lịch sử.
- Thiết lập khoản thu, kỳ thu và lập khoản phải thu theo hộ.
- Ghi nhận phí bắt buộc theo từng lần nộp; quản lý đóng góp tự nguyện riêng.
- Xem, in thông báo thu tiền và biên nhận.
- Hủy giao dịch ghi nhầm kèm lý do, giữ lịch sử xử lý.
- Thống kê số phải thu, đã thu, còn thiếu và đóng góp tự nguyện.
- Kiểm tra quyền truy cập và ghi nhật ký các thao tác quan trọng.

Phạm vi v1.0 gồm **11 yêu cầu chức năng thô, 16 User Story và 7 yêu cầu phi chức năng**.

Các quy tắc chính:

- Không lập trùng khoản phải thu cho cùng hộ, khoản thu và kỳ thu.
- Số tiền nộp phải là số nguyên đồng dương, không vượt số còn thiếu.
- Gửi lại cùng khóa chống trùng không tạo thêm giao dịch.
- Hủy giao dịch phải có lý do và giữ lịch sử.
- Đóng góp tự nguyện được thống kê riêng, không phát sinh công nợ cho hộ không tham gia.

Ngoài phạm vi v1.0: cổng cư dân, thanh toán trực tuyến, phí gửi xe và thu hộ điện, nước, internet.

## 2. Thành viên

| Họ và tên | MSSV | Phần việc chính |
|---|---|---|
| Nguyễn Quang Huy | 202416517 | Trưởng nhóm; tổng hợp yêu cầu, kế hoạch, thiết kế API; Backend khoản/kỳ thu, lập phải thu, ghi thu, hủy giao dịch, thống kê và tích hợp |
| Bùi Văn Thăng | 202416606 | Đồng phụ trách; dữ liệu nghiệp vụ, truy vấn tài chính, đóng góp tự nguyện, chứng từ và kiểm thử |
| Nguyễn Hoàng Nhật Huy | 202416521 | Backend xác thực, phân quyền, nhật ký và nghiệp vụ cư trú |
| Đỗ Duy Hưng | 202416511 | Backend hộ gia đình, cư dân, tra cứu; script SQL và hướng dẫn sao lưu, phục hồi |
| Nguyễn Trần Tuấn Kiệt | 202416257 | Frontend React, kết nối API và kiểm thử giao diện |

Các thành viên phối hợp rà soát, tích hợp, kiểm thử chéo và hoàn thiện tài liệu.

## 3. Công nghệ và cấu trúc

- **Frontend:** React 18, JavaScript, Vite 5.
- **Backend:** Java 17, Spring Boot, Spring Security, Spring Data JPA.
- **Cơ sở dữ liệu:** MySQL 8.0.16 trở lên.
- **Xác thực:** session phía máy chủ, cookie phiên và CSRF token; phân quyền được kiểm tra tại Backend.

| Thư mục | Nội dung |
|---|---|
| `frontend/` | Giao diện React và mã gọi API |
| `backend/` | Backend Spring Boot, Maven Wrapper và kiểm thử |
| `database/` | Script SQL xác thực, phân quyền và các script liên quan |
| `bluemoon_sql/` | Schema nghiệp vụ, quan hệ cư trú, dữ liệu mẫu và SQL kiểm thử |
| `docs/` | Tài liệu thiết kế, API, bàn giao và minh chứng kiểm thử |

## 4. Yêu cầu môi trường

- JDK 17.
- Node.js 20 và npm.
- MySQL 8.0.16 trở lên.
- MySQL Workbench để chạy các script SQL.
- Trình duyệt Chrome, Edge hoặc Firefox.
- Kết nối Internet để tải thư viện lần đầu.

Backend sử dụng Maven Wrapper đi kèm, không cần cài Maven riêng.

Các lệnh bên dưới sử dụng **Windows PowerShell**. Mở terminal tại thư mục gốc mã nguồn, nơi chứa `backend/` và `frontend/`.

## 5. Cài đặt và chạy ứng dụng

### Bước 1: Khởi tạo cơ sở dữ liệu

Bật MySQL và kết nối bằng MySQL Workbench với tài khoản có quyền tạo database, bảng và trigger.

Trên môi trường mới, chạy toàn bộ từng file theo đúng thứ tự:

1. `database/auth_audit.sql`
2. `bluemoon_sql/01_bluemoon_schema.sql`
3. `bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql`
4. `bluemoon_sql/02_bluemoon_seed_mvp.sql`

Các script tạo database `bluemoon`, cấu trúc bảng, tài khoản và dữ liệu mẫu.

Dừng nếu có lỗi SQL. Không chạy lại bộ khởi tạo trên database có dữ liệu cần giữ. Không cần chạy `bluemoon_test.sql` khi chỉ cài đặt để dùng thử.

### Bước 2: Cấu hình Backend

Trong thư mục `backend/src/main/resources/`, sao chép:

```text
application-local.properties.example
```

thành:

```text
application-local.properties
```

Thay nội dung file mới bằng cấu hình sau và điền đúng tài khoản MySQL trên máy:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/bluemoon?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8
spring.datasource.username=TEN_DANG_NHAP_MYSQL
spring.datasource.password=MAT_KHAU_MYSQL
```

- Thay `TEN_DANG_NHAP_MYSQL` và `MAT_KHAU_MYSQL` bằng thông tin thực tế.
- Nếu MySQL dùng cổng khác, thay `3306`.
- Giữ toàn bộ URL trên một dòng.
- Không thêm chú thích sau mật khẩu.
- Không đưa cấu hình chứa mật khẩu cá nhân lên Git.

### Bước 3: Chạy Backend

Mở PowerShell tại thư mục gốc dự án:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Backend mặc định chạy tại:

```text
http://localhost:8080
```

Kiểm tra kết nối tại:

```text
http://localhost:8080/api/health
```

Khi kết nối thành công, phản hồi có `status` và `database` đều là `UP`.

Giữ terminal Backend hoạt động.

### Bước 4: Cấu hình và chạy Frontend

Mở terminal thứ hai tại thư mục gốc dự án:

```powershell
cd frontend
Copy-Item .env.example .env
```

Kiểm tra nội dung `frontend/.env`:

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_AUTH_MODE=api
```

Tiếp tục trong thư mục `frontend/`:

```powershell
npm ci
npm run dev
```

Mở trang đăng nhập:

```text
http://localhost:5173/login
```

Nếu Vite thông báo cổng khác, mở đúng địa chỉ trong terminal. Giữ MySQL, Backend và Frontend cùng hoạt động.

**Trên macOS/Linux:** dùng `./mvnw spring-boot:run` để chạy Backend và `cp .env.example .env` để sao chép cấu hình Frontend.

### Build Frontend

Trong thư mục `frontend/`:

```powershell
npm run build
```

Kết quả được tạo trong `frontend/dist/`. Lệnh build không tự khởi chạy web.

Để xem bản build:

```powershell
npm run preview
```

Mở địa chỉ terminal hiển thị, mặc định:

```text
http://localhost:4173
```

Backend và MySQL vẫn cần hoạt động.

## 6. Tài khoản chạy thử

Sau khi nạp dữ liệu mẫu trên database mới, các tài khoản dưới đây dùng chung mật khẩu:

```text
BlueMoon@123
```

| Tên đăng nhập | Vai trò / trạng thái | Nội dung chạy thử |
|---|---|---|
| `admin` | Quản trị viên | Thử các chức năng được cấp quyền, cấp tài khoản và xem nhật ký |
| `qlcudan01` | Quản lý cư dân | Quản lý hộ, cư dân và biến động cư trú |
| `thuphi01` | Người thu phí | Tra cứu công nợ, ghi nhận thu tiền và xem chứng từ |
| `locked01` | Tài khoản bị khóa | Kiểm tra từ chối đăng nhập |

Các tài khoản này chỉ dành cho môi trường chạy thử. Nếu đã đổi mật khẩu trên database hiện tại, sử dụng mật khẩu mới.

## 7. Luồng chạy thử

Sử dụng dữ liệu thử và đăng nhập bằng tài khoản `admin`:

1. Mở trang thống kê, hộ gia đình, cư dân và các tab thu phí; kiểm tra dữ liệu tải được.
2. Chọn một khoản phải thu còn nợ, ghi lại số còn thiếu ban đầu.
3. Ghi nhận một khoản tiền nguyên đồng dương nhỏ hơn số còn thiếu.
4. Kiểm tra số còn thiếu giảm đúng số tiền vừa nộp.
5. Mở biên nhận, đối chiếu hộ và số tiền của giao dịch vừa tạo.
6. Hủy giao dịch thử, nhập lý do và kiểm tra số còn thiếu trở về giá trị ban đầu.
7. Đăng xuất.

Có thể đăng nhập `qlcudan01` để kiểm tra quyền truy cập: tài khoản quản lý cư dân không được sử dụng các chức năng tài chính ngoài quyền được cấp.

## 8. Kiểm thử và giới hạn

- Kết quả kiểm thử cần gắn với đúng phiên bản mã nguồn, môi trường và dữ liệu đã chạy.
- Build thành công và kiểm tra nhanh không thay thế toàn bộ kiểm thử chức năng và phi chức năng.
- Các bộ kiểm thử có thể trùng phạm vi; không cộng số lượng giữa các bộ để tính một tỷ lệ đạt chung.
- Chưa khẳng định đáp ứng đầy đủ tải mục tiêu và toàn bộ yêu cầu phi chức năng.
- Xem báo cáo dự án và các minh chứng trong `docs/testing/` để biết phạm vi đã kiểm tra.

## 9. Lỗi thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| `vite is not recognized` | Chạy `npm ci` trong `frontend/`, sau đó chạy lại lệnh |
| Không tìm thấy `backend/package.json` | Backend dùng Spring Boot; chạy `.\mvnw.cmd spring-boot:run` trong `backend/` |
| Backend báo `Access denied` | Kiểm tra tên đăng nhập và mật khẩu MySQL trong `application-local.properties` |
| Backend không kết nối được MySQL | Kiểm tra dịch vụ MySQL, cổng kết nối và database `bluemoon` |
| Frontend không tải được dữ liệu | Kiểm tra Backend, `VITE_API_BASE_URL` và `VITE_AUTH_MODE=api`; khởi động lại Frontend sau khi sửa `.env` |
| Đăng nhập mẫu không thành công | Kiểm tra đã nạp script xác thực vào đúng database và tài khoản có bị đổi mật khẩu không |
| Cổng 8080 hoặc 5173 đang được sử dụng | Dừng ứng dụng cũ đang giữ cổng, sau đó chạy lại và kiểm tra địa chỉ trong terminal |
