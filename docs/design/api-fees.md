# Thiết kế API tạo khoản thu — US-08

## 1. Mục đích

API tạo khoản thu để Ban quản trị xác định loại tiền cần quản lý, ví dụ:

- Phí quản lý chung cư.
- Phí cố định theo hộ.
- Đóng góp quỹ khuyến học.

Bước này chỉ tạo thông tin khoản thu. Đơn giá, thời gian và hạn đóng được thiết lập ở kỳ thu; số tiền từng hộ phải đóng được xác định khi lập khoản phải thu.

Tài liệu liên quan:

- US-08 và Acceptance Criteria.
- `docs/design/api-financial-queries.md`.
- `docs/design/api.md`.
- `docs/design/auth-and-audit.md`.
- Bảng `khoan_thu` trong `bluemoon_sql/01_bluemoon_schema.sql`.

## 2. Endpoint và quyền truy cập

```http
POST /api/fees
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

Yêu cầu:

- Có phiên đăng nhập hợp lệ.
- Có quyền `FEE_CONFIG`.
- Gửi cookie phiên và CSRF token theo thiết kế xác thực chung.

Theo ma trận quyền hiện tại, ADMIN và FEE_COLLECTOR được tạo khoản thu.

## 3. Dữ liệu đầu vào

### Ví dụ request

```json
{
  "code": "PHI-QL",
  "name": "Phí quản lý chung cư",
  "type": "MANDATORY",
  "calculationMethod": "AREA_BASED",
  "description": "Phí quản lý tính theo diện tích căn hộ."
}
```

### Quy định các trường

| Trường | Bắt buộc | Quy định |
|---|---|---|
| `code` | Có | Mã khoản thu, tối đa 30 ký tự, không trùng |
| `name` | Có | Tên khoản thu, tối đa 120 ký tự |
| `type` | Có | `MANDATORY` hoặc `VOLUNTARY` |
| `calculationMethod` | Có | Cách tính phù hợp với loại khoản thu |
| `description` | Không | Mô tả, tối đa 255 ký tự |

Chuẩn hóa dữ liệu:

- Bỏ khoảng trắng hai đầu của `code`, `name` và `description`.
- `code` và `name` không được rỗng sau khi chuẩn hóa.
- `description` không gửi, bằng `null` hoặc chỉ chứa khoảng trắng thì lưu `null`.
- `type` và `calculationMethod` sử dụng đúng các giá trị enum trong tài liệu.

Frontend không gửi ID, thời điểm tạo, đơn giá hoặc hạn đóng trong request này.

Khoản thu mới mặc định có `active = true`.

## 4. Quy tắc nghiệp vụ và lưu dữ liệu

### 4.1. Loại khoản thu và cách tính

| `type` | Ý nghĩa | `calculationMethod` được phép |
|---|---|---|
| `MANDATORY` | Khoản thu bắt buộc | `AREA_BASED`, `FIXED_PER_HOUSEHOLD` |
| `VOLUNTARY` | Đóng góp tự nguyện | `ACTUAL_AMOUNT` |

Ý nghĩa các cách tính:

- `AREA_BASED`: tính theo diện tích và đơn giá của kỳ thu.
- `FIXED_PER_HOUSEHOLD`: áp dụng mức tiền cố định cho mỗi hộ trong kỳ.
- `ACTUAL_AMOUNT`: ghi nhận số tiền tự nguyện thực đóng, không tạo nghĩa vụ đóng tiền.

Không chấp nhận tổ hợp loại khoản thu và cách tính ngoài bảng trên.

### 4.2. Mã khoản thu duy nhất

- Backend kiểm tra mã đã tồn tại trước khi tạo.
- Ràng buộc UNIQUE trong database tiếp tục bảo vệ việc tạo trùng.
- Nếu trùng, trả `409 FEE_CODE_ALREADY_EXISTS`; không ghi đè khoản cũ.
- Việc so sánh mã phải thống nhất với collation của cột trong database, không chỉ dựa vào so sánh chuỗi phân biệt hoa/thường tại Java.

### 4.3. Ánh xạ với database

| Trường API | Cột trong bảng `khoan_thu` |
|---|---|
| `id` | `id_khoan_thu` |
| `code` | `ma_khoan_thu` |
| `name` | `ten_khoan_thu` |
| `type` | `loai_khoan_thu` |
| `calculationMethod` | `cach_tinh` |
| `description` | `mo_ta` |
| `active` | `dang_hoat_dong` |

Ánh xạ enum:

| Giá trị API | Giá trị database |
|---|---|
| `MANDATORY` | `BAT_BUOC` |
| `VOLUNTARY` | `TU_NGUYEN` |
| `AREA_BASED` | `THEO_DIEN_TICH` |
| `FIXED_PER_HOUSEHOLD` | `CO_DINH_MOI_HO` |
| `ACTUAL_AMOUNT` | `THEO_SO_TIEN_THUC_TE` |

ID và thời điểm tạo do hệ thống xác định.

### 4.4. Transaction và audit

- Tạo khoản thu và ghi audit trong cùng transaction.
- Sử dụng `AuditLogService` với action `FEE_CREATE`, đối tượng `FEE` và ID khoản thu vừa tạo.
- Người thực hiện lấy từ tài khoản đang đăng nhập.
- Nếu lưu dữ liệu hoặc ghi audit thất bại, rollback toàn bộ thao tác.
- Không tạo kỳ thu, khoản phải thu hoặc giao dịch thu tiền trong API này.

## 5. Response thành công

Trả `201 Created` cùng khoản thu vừa tạo:

```json
{
  "id": 15,
  "code": "PHI-QL",
  "name": "Phí quản lý chung cư",
  "type": "MANDATORY",
  "calculationMethod": "AREA_BASED",
  "active": true,
  "description": "Phí quản lý tính theo diện tích căn hộ."
}
```

Các trường sử dụng cùng tên và ý nghĩa với từng phần tử trong `items` của `GET /api/fees`, được mô tả tại `api-financial-queries.md`.

POST trả một khoản vừa tạo, không bọc bằng cấu trúc danh sách hoặc phân trang.

## 6. Xử lý lỗi

Sử dụng cấu trúc lỗi chung của backend:

```json
{
  "code": "FEE_CODE_ALREADY_EXISTS",
  "message": "Mã khoản thu đã tồn tại. Vui lòng sử dụng mã khác.",
  "fieldErrors": {
    "code": "Mã khoản thu đã được sử dụng."
  }
}
```

| HTTP | Code | Trường hợp |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Thiếu trường, vượt độ dài, enum sai hoặc cách tính không phù hợp |
| 401 | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên hết hạn |
| 403 | `FORBIDDEN` | Không có quyền `FEE_CONFIG` |
| 403 | `CSRF_INVALID` | Thiếu hoặc sai CSRF token |
| 409 | `FEE_CODE_ALREADY_EXISTS` | Mã khoản thu đã tồn tại |
| 500 | `INTERNAL_ERROR` | Không hoàn tất được thao tác do lỗi hệ thống |

Ví dụ lỗi đầu vào:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Vui lòng kiểm tra thông tin khoản thu.",
  "fieldErrors": {
    "name": "Tên khoản thu không được để trống.",
    "calculationMethod": "Khoản tự nguyện phải sử dụng cách tính ACTUAL_AMOUNT."
  }
}
```

Thông báo bằng tiếng Việt, chỉ rõ trường cần sửa. Không trả SQL hoặc thông tin cấu hình nội bộ cho frontend.

## 7. Phối hợp frontend và kiểm thử

### Frontend

- Hiển thị các trường theo request đã quy định.
- Khi chọn loại khoản thu, chỉ cho chọn cách tính phù hợp.
- Không nhập đơn giá, thời gian hoặc hạn đóng tại form này.
- Khóa nút lưu trong lúc gửi request.
- Thành công thì hiển thị thông báo và cập nhật danh sách khoản thu.
- Hiển thị lỗi backend tại trường tương ứng.
- Khi mất kết nối hoặc timeout, kiểm tra lại danh sách theo mã trước khi gửi lại vì backend có thể đã tạo thành công.

### Các ca kiểm thử chính

| Tình huống | Kết quả mong đợi |
|---|---|
| Tạo khoản bắt buộc theo diện tích | `201`, lưu đúng thông tin |
| Tạo khoản bắt buộc cố định theo hộ | `201`, lưu đúng cách tính |
| Tạo khoản tự nguyện với `ACTUAL_AMOUNT` | `201`, không tạo khoản phải thu |
| Mã hoặc tên trống; dữ liệu vượt độ dài | `400`, không lưu |
| Loại khoản thu không phù hợp cách tính | `400`, lỗi tại `calculationMethod` |
| Tạo mã đã tồn tại | `409`, không tạo thêm |
| Không đăng nhập hoặc không đủ quyền | Bị từ chối |
| Thiếu hoặc sai CSRF | `403 CSRF_INVALID` |
| Ghi audit thất bại | Rollback khoản thu |
| Tạo thành công rồi gọi GET danh sách | Khoản mới xuất hiện với dữ liệu thống nhất |

Trạng thái kiểm thử ban đầu: **Chưa chạy**.

Tài liệu mô tả API tạo khoản thu; API kỳ thu được thiết kế riêng.
