# Thiết kế API tạo kỳ/đợt thu — US-08

## 1. Mục đích

API tạo kỳ hoặc đợt thu thuộc một khoản thu đã có.

Ví dụ: khoản “Phí quản lý chung cư” có kỳ tháng 12/2026, đơn giá 10.000 đồng/m² và hạn đóng 15/12/2026.

Tạo kỳ thu chưa lập khoản phải thu cho từng hộ và chưa ghi nhận đóng tiền.

Tài liệu liên quan:

- US-08 và Acceptance Criteria.
- `api-fees.md`.
- `api-financial-queries.md`.
- `api-receivables.md`.
- Bảng `ky_thu` và các trigger liên quan trong `01_bluemoon_schema.sql`.

## 2. Endpoint và quyền truy cập

```http
POST /api/fees/{feeId}/periods
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

Yêu cầu:

- Có phiên đăng nhập hợp lệ.
- Có quyền `FEE_CONFIG`.
- Gửi cookie phiên và CSRF token theo thiết kế xác thực chung.
- `feeId` là số nguyên dương, xác định khoản thu cha.

## 3. Dữ liệu đầu vào

### Ví dụ kỳ thu bắt buộc

```json
{
  "code": "2026-12",
  "name": "Phí quản lý tháng 12/2026",
  "startDate": "2026-12-01",
  "endDate": "2026-12-31",
  "dueDate": "2026-12-15",
  "unitPrice": 10000,
  "unit": "VND/m2",
  "status": "OPEN"
}
```

### Quy định các trường

| Trường | Bắt buộc | Quy định |
|---|---|---|
| `code` | Có | Mã kỳ, tối đa 30 ký tự |
| `name` | Có | Tên kỳ, tối đa 120 ký tự |
| `startDate` | Có | Ngày bắt đầu, định dạng `YYYY-MM-DD` |
| `endDate` | Có | Ngày kết thúc, không trước ngày bắt đầu |
| `dueDate` | Có | Hạn đóng, không trước ngày bắt đầu |
| `unitPrice` | Theo loại khoản thu | Bắt buộc: số dương; tự nguyện: `null` |
| `unit` | Không | Đơn vị tính, tối đa 30 ký tự |
| `status` | Không | `DRAFT` hoặc `OPEN`; không gửi thì mặc định `DRAFT` |

Chuẩn hóa:

- Bỏ khoảng trắng hai đầu mã, tên và đơn vị.
- Mã và tên không được rỗng sau khi chuẩn hóa.
- Đơn vị không gửi, bằng `null` hoặc chỉ chứa khoảng trắng thì lưu `null`.
- `feeId` lấy từ đường dẫn, không nhận lại trong Body.
- ID kỳ và thời điểm tạo do hệ thống xác định.

## 4. Quy tắc nghiệp vụ

### 4.1. Khoản thu và mã kỳ

- Khoản thu cha phải tồn tại và đang hoạt động.
- Không tạo trùng mã kỳ trong cùng khoản thu.
- Hai khoản thu khác nhau được sử dụng cùng mã kỳ.
- Không tự tạo khoản thu mới khi `feeId` không tồn tại.

### 4.2. Ngày và trạng thái

- `endDate >= startDate`.
- `dueDate >= startDate`.
- Hạn đóng có thể trước, bằng hoặc sau ngày kết thúc kỳ.
- Trạng thái được lưu theo lựa chọn, không tự suy ra từ ngày hiện tại.
- API tạo mới chỉ nhận `DRAFT` hoặc `OPEN`.
- `CLOSED` vẫn là trạng thái hợp lệ khi tra cứu GET, nhưng không dùng khi tạo mới.
- Việc cập nhật trạng thái kỳ được thiết kế riêng.

Ánh xạ trạng thái:

| API | Database |
|---|---|
| `DRAFT` | `CHUAN_BI` |
| `OPEN` | `DANG_THU` |
| `CLOSED` | `DA_KET_THUC` |

### 4.3. Đơn giá và mức thu

Với khoản bắt buộc:

- `unitPrice` bắt buộc và lớn hơn 0.
- Nếu tính theo diện tích, đây là đơn giá trên mỗi m².
- Nếu cố định theo hộ, đây là mức tiền mỗi hộ phải đóng.
- Tối đa 2 chữ số thập phân, không vượt `9.999.999.999.999,99`.
- Sử dụng `BigDecimal`; không tự làm tròn dữ liệu đầu vào vượt độ chính xác cho phép.

Với khoản tự nguyện:

- `unitPrice` phải là `null` hoặc không gửi.
- `unit` để `null`.
- Hạn đóng của đợt không tạo nghĩa vụ đóng tiền hoặc công nợ cho hộ.

Tạo kỳ mới không thay đổi đơn giá kỳ cũ hoặc các khoản phải thu đã lập.

### 4.4. Lưu dữ liệu và audit

- Lưu vào bảng `ky_thu`.
- Ràng buộc UNIQUE `(id_khoan_thu, ma_ky_thu)` bảo vệ việc tạo trùng.
- Backend kiểm tra mã theo cùng quy tắc so sánh của database.
- Tạo kỳ và ghi audit trong cùng transaction; lỗi thì rollback.
- Sử dụng `AuditLogService`, action `FEE_PERIOD_CREATE`, đối tượng `FEE_PERIOD`.
- Người thực hiện lấy từ tài khoản đang đăng nhập.

## 5. Response thành công

Trả `201 Created` cùng kỳ vừa tạo:

```json
{
  "id": 26,
  "feeId": 13,
  "code": "2026-12",
  "name": "Phí quản lý tháng 12/2026",
  "startDate": "2026-12-01",
  "endDate": "2026-12-31",
  "dueDate": "2026-12-15",
  "unitPrice": 10000,
  "unit": "VND/m2",
  "status": "OPEN"
}
```

Tên trường và ý nghĩa thống nhất với từng phần tử trong `items` của:

```http
GET /api/fees/{feeId}/periods
```

POST trả một đối tượng, không trả cấu trúc danh sách phân trang.

Với đợt tự nguyện, `unitPrice` và `unit` trả `null`.

## 6. Xử lý lỗi

Dùng cấu trúc lỗi chung:

```json
{
  "code": "PERIOD_CODE_ALREADY_EXISTS",
  "message": "Mã kỳ đã tồn tại trong khoản thu này.",
  "fieldErrors": {
    "code": "Vui lòng sử dụng mã kỳ khác."
  }
}
```

| HTTP | Code | Trường hợp |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Thiếu/sai dữ liệu, ngày không hợp lệ, đơn giá hoặc trạng thái không phù hợp |
| 401 | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên hết hạn |
| 403 | `FORBIDDEN` | Không có quyền `FEE_CONFIG` |
| 403 | `CSRF_INVALID` | Thiếu hoặc sai CSRF token |
| 404 | `FEE_NOT_FOUND` | Khoản thu cha không tồn tại |
| 409 | `FEE_INACTIVE` | Khoản thu cha đã ngừng hoạt động |
| 409 | `PERIOD_CODE_ALREADY_EXISTS` | Trùng mã kỳ trong cùng khoản thu |
| 500 | `INTERNAL_ERROR` | Không hoàn tất được thao tác do lỗi hệ thống |

Thông báo lỗi bằng tiếng Việt; lỗi nhập liệu chỉ rõ trường cần sửa.

## 7. Frontend và kiểm thử

### Frontend

- Chọn khoản thu có sẵn, dùng ID đó trên đường dẫn.
- Khoản bắt buộc hiển thị ô đơn giá/mức thu.
- Khoản tự nguyện gửi `unitPrice = null` và `unit = null`.
- Cho chọn trạng thái chuẩn bị hoặc đang thu.
- Thành công thì cập nhật danh sách kỳ của khoản thu.
- Lỗi mạng/timeout thì tra cứu lại theo mã trước khi tạo lại.

### Các ca kiểm thử chính

| Tình huống | Kết quả mong đợi |
|---|---|
| Tạo kỳ bắt buộc với đơn giá dương | `201`, lưu đúng dữ liệu |
| Tạo đợt tự nguyện với đơn giá `null` | `201`, không tạo khoản phải thu |
| Thiếu trường, vượt độ dài hoặc ngày không hợp lệ | `400`, không lưu |
| Đơn giá bắt buộc bằng 0, âm hoặc thiếu | `400` |
| Khoản tự nguyện có đơn giá khác `null` | `400` |
| Trùng mã kỳ trong cùng khoản thu | `409`, không tạo thêm |
| Cùng mã kỳ ở hai khoản thu khác nhau | Tạo được |
| Không gửi trạng thái | Lưu `DRAFT` |
| Gửi trạng thái `CLOSED` khi tạo | `400` |
| Khoản thu không tồn tại hoặc ngừng hoạt động | `404` hoặc `409` tương ứng |
| Tạo kỳ mới với đơn giá khác | Kỳ cũ và khoản phải thu cũ giữ nguyên |
| Không đủ quyền hoặc thiếu CSRF | Bị từ chối |
| Ghi audit thất bại | Rollback kỳ vừa tạo |

Trạng thái kiểm thử ban đầu: **Chưa chạy**.
