# Thiết kế API lập khoản phải thu — US-09

## 1. Mục đích

API lập khoản phải thu bắt buộc cho một hộ gia đình trong một kỳ thu.

Backend lấy diện tích căn hộ và đơn giá của kỳ thu để tính tiền, sau đó lưu khoản phải thu làm cơ sở ghi nhận các lần đóng tiền.

Ví dụ:

- Diện tích áp dụng: 70 m².
- Đơn giá: 10.000 đồng/m².
- Số tiền phải thu: 700.000 đồng.
- Khi mới lập: đã thu 0 đồng, còn thiếu 700.000 đồng.

Lập khoản phải thu chưa phải là ghi nhận thu tiền.

## 2. Phương thức và quyền truy cập

```http
POST /api/receivables
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

Yêu cầu:

- Có phiên đăng nhập hợp lệ.
- Có quyền `FEE_CONFIG`.
- Gửi cookie phiên và CSRF token theo thiết kế xác thực chung.
- Người lập được backend lấy từ tài khoản đang đăng nhập.

Theo ma trận quyền hiện tại, ADMIN và FEE_COLLECTOR được thực hiện thao tác này.

## 3. Dữ liệu đầu vào

### Ví dụ request

```json
{
  "householdId": 1,
  "feeId": 1,
  "periodId": 1,
  "note": "Phí quản lý tháng 11/2026"
}
```

### Quy định các trường

| Trường | Bắt buộc | Ý nghĩa |
|---|---|---|
| `householdId` | Có | ID hộ gia đình |
| `feeId` | Có | ID khoản thu bắt buộc |
| `periodId` | Có | ID kỳ thu thuộc khoản thu đã chọn |
| `note` | Không | Ghi chú, tối đa 255 ký tự |

Các ID phải là số nguyên dương.

Frontend không gửi diện tích, đơn giá, số tiền hoặc người lập để backend sử dụng làm dữ liệu tính phí. Backend tự lấy các thông tin này từ database và phiên đăng nhập.

## 4. Quy tắc xử lý

### 4.1. Kiểm tra dữ liệu

Backend kiểm tra:

- Hộ tồn tại và đang hoạt động.
- Khoản thu tồn tại, đang hoạt động và thuộc loại bắt buộc.
- Kỳ thu tồn tại và thuộc khoản thu được chọn.
- Kỳ thu ở trạng thái chuẩn bị hoặc đang thu; không lập mới khi kỳ đã kết thúc.
- Đơn giá hoặc mức thu của kỳ lớn hơn 0.
- Chưa có khoản phải thu cho cùng hộ, khoản thu và kỳ thu.

Quy tắc trạng thái kỳ thu trên là phương án của bản thiết kế này, cần được thống nhất với phần quản lý kỳ thu của Thăng.

### 4.2. Tính số tiền

| Cách tính | Công thức |
|---|---|
| Theo diện tích | Diện tích căn hộ × đơn giá kỳ thu |
| Cố định theo hộ | Mức tiền cố định của kỳ thu |

Với cách tính theo diện tích:

- Diện tích phải lớn hơn 0.
- Kết quả làm tròn đến 2 chữ số thập phân để khớp trigger hiện tại của database.

Với cách tính cố định:

- Số tiền bằng mức thu của kỳ.
- Diện tích áp dụng lưu `null`.

Backend sử dụng `BigDecimal` để tính tiền, không dùng `float` hoặc `double`.

### 4.3. Lưu khoản phải thu

Các thông tin được lưu gồm:

- Hộ, khoản thu và kỳ thu.
- Diện tích áp dụng nếu tính theo diện tích.
- Đơn giá hoặc mức tiền áp dụng.
- Số tiền phải thu.
- Hạn đóng áp dụng.
- Ghi chú.
- Người lập và thời điểm lập.

Khi mới tạo, số đã thu bằng 0.

Diện tích, đơn giá, số tiền và hạn đóng được giữ theo thời điểm lập. Việc thay đổi diện tích hoặc cấu hình sau này không tự tính lại khoản đã lập.

### 4.4. Không lập trùng và bảo đảm dữ liệu

Một hộ chỉ có một khoản phải thu cho cùng khoản thu và kỳ thu.

Nếu đã tồn tại, trả lỗi `409`; không tạo thêm và không thay đổi số tiền đã thu của khoản cũ.

Việc tạo khoản phải thu và ghi audit được thực hiện trong cùng transaction. Nếu một bước thất bại, rollback toàn bộ thao tác.

Database đã có ràng buộc UNIQUE để hỗ trợ ngăn lập trùng.

## 5. Kết quả thành công

Trả `201 Created`.

Ví dụ dưới đây giả định lập ngày 10/11/2026, trước hạn đóng:

```json
{
  "id": 25,
  "householdId": 1,
  "householdCode": "HD001",
  "apartmentCode": "A-101",
  "feeId": 1,
  "feeName": "Phí quản lý chung cư",
  "periodId": 1,
  "periodName": "Tháng 11/2026",
  "calculationMethod": "AREA_BASED",
  "areaApplied": 70,
  "unitPriceApplied": 10000,
  "amountDue": 700000,
  "paidAmount": 0,
  "remainingAmount": 700000,
  "dueDate": "2026-11-15",
  "paymentStatus": "UNPAID",
  "isOverdue": false,
  "currency": "VND",
  "note": "Phí quản lý tháng 11/2026"
}
```

Quy định:

- `id` là ID khoản phải thu vừa tạo.
- `calculationMethod` là `AREA_BASED` hoặc `FIXED_PER_HOUSEHOLD`.
- Khi mới lập, `paidAmount = 0` và `remainingAmount = amountDue`.
- `isOverdue = true` nếu đã qua hạn đóng và vẫn còn thiếu.
- Tên trường và cách biểu diễn dữ liệu phải thống nhất với `api-financial-queries.md`.

## 6. Xử lý lỗi

Sử dụng cấu trúc lỗi chung của backend:

```json
{
  "code": "RECEIVABLE_ALREADY_EXISTS",
  "message": "Hộ đã có khoản phải thu cho khoản thu và kỳ thu này.",
  "fieldErrors": {}
}
```

| HTTP | Code | Trường hợp |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Thiếu dữ liệu, ID sai, kỳ không thuộc khoản thu hoặc chọn khoản tự nguyện |
| 401 | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên hết hạn |
| 403 | `FORBIDDEN` | Không có quyền thực hiện |
| 403 | `CSRF_INVALID` | Thiếu hoặc sai CSRF token |
| 404 | `HOUSEHOLD_NOT_FOUND` | Hộ không tồn tại |
| 404 | `FEE_NOT_FOUND` | Khoản thu không tồn tại |
| 404 | `PERIOD_NOT_FOUND` | Kỳ thu không tồn tại |
| 409 | `RECEIVABLE_ALREADY_EXISTS` | Khoản phải thu đã được lập |
| 409 | `RECEIVABLE_NOT_ALLOWED` | Hộ/khoản thu ngừng hoạt động, kỳ đã kết thúc hoặc cấu hình tính phí không hợp lệ |
| 500 | `INTERNAL_ERROR` | Lỗi hệ thống, không hoàn tất được thao tác |

Thông báo phải nêu rõ nguyên nhân bằng tiếng Việt. Không trả SQL hoặc thông tin cấu hình nội bộ cho frontend.

## 7. Phối hợp triển khai

### Backend

- Sử dụng nền session, CSRF và phân quyền của Nhật Huy.
- Lưu dữ liệu vào bảng `khoan_phai_thu` trong database chung.
- Dùng `AuditLogService` ghi thao tác `RECEIVABLE_CREATE`.
- Không tạo giao dịch thu tiền trong API này.
- Không cung cấp sửa/xóa khoản phải thu trong phạm vi API này.

### Frontend

- Chọn hộ, khoản thu và kỳ thu từ API, không hard-code ID.
- Chỉ gửi các trường đầu vào đã quy định.
- Khóa nút xác nhận trong lúc gửi.
- Thành công thì hiển thị khoản phải thu vừa tạo.
- Nếu lập trùng, hướng dẫn tra cứu khoản đã tồn tại.
- Nếu timeout hoặc mất kết nối, tra cứu lại trước khi gửi tiếp vì backend có thể đã lưu thành công.

API đọc dữ liệu tham khảo trong `api-financial-queries.md`:

```http
GET /api/fees
GET /api/fees/{feeId}/periods
GET /api/receivables
```

## 8. Kiểm thử cần thực hiện

| Tình huống | Kết quả mong đợi |
|---|---|
| Hộ 70 m², đơn giá 10.000 đồng/m² | Lập khoản phải thu 700.000 đồng |
| Khoản cố định theo hộ | Số tiền bằng mức tiền của kỳ, diện tích áp dụng là `null` |
| Thiếu trường hoặc ID không hợp lệ | Báo lỗi, không tạo dữ liệu |
| Kỳ không thuộc khoản thu hoặc khoản tự nguyện | Bị từ chối |
| Hộ/khoản thu ngừng hoạt động hoặc kỳ kết thúc | Bị từ chối |
| Lập lại cùng hộ, khoản thu và kỳ | Không tạo trùng |
| Thay đổi diện tích sau khi lập | Khoản cũ giữ nguyên |
| Không đủ quyền | Bị từ chối |
| Ghi audit thất bại | Khoản phải thu được rollback |

Các ca kiểm thử ban đầu có trạng thái **Chưa chạy**. Chỉ cập nhật kết quả sau khi thực thi trên backend và database thực tế.
