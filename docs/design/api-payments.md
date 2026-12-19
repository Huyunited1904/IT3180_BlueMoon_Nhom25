# Thiết kế API ghi nhận thu tiền bắt buộc

## 1. Mục đích và phạm vi

Tài liệu mô tả API ghi nhận thu tiền cho khoản phải thu bắt buộc, thuộc **US-10**.

Chức năng bao gồm:

- Ghi nhận một lần đóng tiền của hộ gia đình.
- Cho phép đóng một phần hoặc toàn bộ số tiền còn thiếu.
- Cập nhật số đã thu và số còn thiếu thông qua trigger database.
- Chống ghi thu trùng khi gửi lại cùng một yêu cầu.
- Ghi nhật ký thao tác và cung cấp ID để mở biên nhận.

Không bao gồm:

- Đóng góp tự nguyện: xem `api-voluntary-contributions.md`.
- Hủy giao dịch: thuộc US-14.
- Danh sách giao dịch: xem `api-financial-queries.md`.
- Biên nhận: xem `api-documents.md`.

Tài liệu là căn cứ triển khai, không xác nhận chức năng đã được kiểm thử hoàn tất.

## 2. Phương thức và quyền truy cập

```http
POST /api/transactions
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

Yêu cầu:

- Có phiên đăng nhập hợp lệ.
- Có quyền `PAYMENT_RECORD`.
- Gửi cookie phiên và CSRF token theo thiết kế xác thực chung.
- Người thu được backend lấy từ tài khoản đang đăng nhập.

Theo ma trận quyền hiện tại, `ADMIN` và `FEE_COLLECTOR` được thực hiện thao tác này.

## 3. Dữ liệu đầu vào

### 3.1. Ví dụ request

```json
{
  "receivableId": 4,
  "amount": 300000,
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng một phần phí quản lý.",
  "requestId": "a6f80a72-0732-4d81-b57e-3f46d97af801"
}
```

### 3.2. Quy định các trường

| Trường | Kiểu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `receivableId` | Số nguyên | Có | ID khoản phải thu; lớn hơn `0` |
- `amount` sử dụng đơn vị VND và phải là số nguyên đồng.
- Không chấp nhận phần lẻ của đồng, ví dụ `1000.5`.
- Không tự làm tròn số tiền không hợp lệ; trả `400 VALIDATION_ERROR`.
- Backend vẫn sử dụng `BigDecimal`; không cần đổi kiểu cột database.
| `paymentMethod` | Enum | Có | `CASH`, `BANK_TRANSFER` hoặc `OTHER` |
| `referenceCode` | Chuỗi | Không | Tối đa 80 ký tự |
| `note` | Chuỗi | Không | Tối đa 255 ký tự |
| `requestId` | Chuỗi UUID | Có | Khóa ổn định cho một yêu cầu ghi thu; do frontend tạo |

Quy ước:

- `amount` sử dụng đơn vị VND.
- Không tự làm tròn dữ liệu đầu vào có quá 2 chữ số thập phân; trả lỗi validation.
- `referenceCode` và `note` được loại bỏ khoảng trắng đầu/cuối; rỗng chuyển thành `null`.
- Trong v1.0, `referenceCode` không bắt buộc, kể cả chuyển khoản.
- `requestId` là UUID hợp lệ, được backend chuẩn hóa thành chuỗi UUID chữ thường trước khi lưu và so sánh.

Frontend không gửi hộ, khoản thu, kỳ thu, người thu, mã giao dịch hoặc thời điểm thu.

Backend xác định:

| Thông tin | Nguồn |
|---|---|
| Hộ, khoản thu, kỳ thu | Khoản phải thu được chọn |
| Số tiền còn thiếu | Khoản phải thu và bộ đếm đã thu do trigger quản lý |
| Người thu | Tài khoản đang đăng nhập |
| Thời điểm thu | Thời điểm backend ghi nhận, theo múi giờ Việt Nam |
| Mã giao dịch | Backend tự sinh, duy nhất và tối đa 40 ký tự |

Không sử dụng `referenceCode` làm khóa chống gửi trùng.

### 3.3. Ánh xạ hình thức thanh toán

| Giá trị API | Giá trị database |
|---|---|
| `CASH` | `TIEN_MAT` |
| `BANK_TRANSFER` | `CHUYEN_KHOAN` |
| `OTHER` | `KHAC` |

## 4. Quy tắc xử lý

### 4.1. Kiểm tra khoản phải thu

Đối với yêu cầu mới, backend kiểm tra:

- Khoản phải thu tồn tại.
- Khoản phải thu thuộc khoản thu bắt buộc.
- Số tiền còn thiếu lớn hơn `0`.
- `amount` không vượt quá số tiền còn thiếu.

Cho phép:

- Đóng một phần.
- Đóng đủ số còn thiếu.
- Thanh toán sau hạn đóng.

Đối với khoản phải thu đã lập, không dùng trạng thái hiện tại của khoản thu hoặc kỳ thu để tự xóa nghĩa vụ còn thiếu. API này cho phép thu khoản còn thiếu kể cả kỳ đã kết thúc hoặc khoản thu đã ngừng hoạt động.

Không tự lập thêm khoản phải thu khi ghi thu.

### 4.2. Tính số tiền còn thiếu

```text
Số còn thiếu = Số phải thu − Số đã thu nội bộ
```

Ví dụ:

| Thông tin | Số tiền |
|---|---:|
| Số phải thu | 700.000 |
| Đã thu trước đó | 200.000 |
| Còn thiếu | 500.000 |
| Số tiền tối đa được thu thêm | 500.000 |

Backend dùng `BigDecimal`, không dùng `float` hoặc `double`.

Khoản phải thu đã đóng đủ không được ghi thêm giao dịch mới.

### 4.3. Lưu giao dịch

Backend lưu vào `giao_dich_thu`:

- Mã giao dịch.
- ID khoản phải thu.
- Hộ, khoản thu và kỳ thu lấy từ khoản phải thu.
- Số tiền thực đóng.
- Thời điểm thu.
- Hình thức thanh toán.
- Mã tham chiếu và ghi chú.
- `request_id`.
- ID người thu từ phiên đăng nhập.

Thông tin hộ, khoản thu và kỳ thu phải khớp khoản phải thu; khóa ngoại ghép database bảo vệ thêm điều kiện này.

Trigger database tự cập nhật `so_tien_da_thu_noi_bo`.

**Backend không tự cộng bộ đếm lần nữa.**

Giao dịch mới có trạng thái API là `VALID`. Trạng thái này được xác định từ việc chưa có bản ghi hủy tương ứng, không yêu cầu thêm cột trạng thái vào `giao_dich_thu`.

### 4.4. Chống ghi thu trùng

`requestId` ánh xạ vào cột `request_id`, đã có ràng buộc:

```sql
UNIQUE (request_id)
```

Một lần ghi thu mới sử dụng một khóa mới.

Nếu mất kết nối hoặc không nhận được response, frontend gửi lại cùng khóa và cùng dữ liệu.

| Tình huống | Xử lý |
|---|---|
| Khóa chưa tồn tại | Kiểm tra nghiệp vụ và tạo giao dịch |
| Khóa đã tồn tại, cùng dữ liệu và cùng người thu | Trả giao dịch đã lưu; không tạo mới |
| Khóa đã tồn tại nhưng khác dữ liệu hoặc khác người thu | `409 IDEMPOTENCY_CONFLICT` |

Dữ liệu dùng để đối chiếu:

- `receivableId`.
- `amount`, so sánh theo giá trị số.
- `paymentMethod`.
- `referenceCode` sau chuẩn hóa.
- `note` sau chuẩn hóa.
- ID người thu.

Số tiền được đối chiếu theo giá trị số bằng `BigDecimal.compareTo()`, không so sánh chuỗi hoặc dùng `equals()`. Request vẫn phải vượt qua validation số nguyên đồng trước khi xử lý.

Đối với request gửi lại hợp lệ:

- Kiểm tra giao dịch theo khóa trước khi áp dụng điều kiện số còn thiếu hiện tại.
- Không cộng bộ đếm hoặc ghi thêm audit thu tiền.
- Không tạo giao dịch mới kể cả giao dịch cũ đã bị hủy.
- Nếu giao dịch cũ đã hủy, trả giao dịch đó với `status = CANCELLED` và thông tin hủy hiện tại.

Nếu cần ghi thu lại sau khi hủy, phải tạo một yêu cầu mới với khóa mới.

Nếu transaction trước đã rollback hoàn toàn, khóa chưa được lưu; frontend có thể gửi lại cùng khóa.

`UNIQUE` phải bảo vệ cả trường hợp hai request cùng khóa đến đồng thời. Nếu gặp xung đột khóa khi lưu, backend đọc và đối chiếu giao dịch đã commit bằng transaction phù hợp; không tiếp tục xử lý trong transaction đã thất bại.

### 4.5. Transaction và thu đồng thời

Các bước sau thực hiện trong cùng transaction:

1. Bảo vệ việc kiểm tra số dư bằng khóa bản ghi khoản phải thu.
2. Kiểm tra lại số còn thiếu.
3. Lưu giao dịch.
4. Trigger cập nhật số đã thu.
5. Ghi audit.

Nếu một bước thất bại, rollback toàn bộ, bao gồm thay đổi bộ đếm do trigger.

Khi hai request có khóa khác nhau cùng thu một khoản phải thu, backend phải đọc lại số dư sau khi giữ khóa. Không cho tổng tiền thu vượt số phải thu.

Trigger kiểm tra số tiền là lớp bảo vệ bổ sung.

Audit thao tác tạo sử dụng:

```text
action: PAYMENT_RECORD
entityType: TRANSACTION
entityId: ID giao dịch
```

Nội dung ghi nhận gồm khoản phải thu, hộ, khoản thu, kỳ thu, số tiền và hình thức thanh toán. Người thao tác và thời điểm ghi audit tuân theo thiết kế audit chung.

Không đưa cookie phiên, CSRF token hoặc `requestId` vào response hay audit details.

## 5. Kết quả thành công

### 5.1. Tạo giao dịch mới

Trả:

```http
201 Created
```

Ví dụ:

```json
{
  "id": 1001,
  "transactionCode": "GD-000001",
  "receivableId": 4,
  "householdId": 1,
  "householdCode": "HD001",
  "apartmentCode": "A-101",
  "feeId": 3,
  "feeName": "Phí quản lý thử nghiệm",
  "feeType": "MANDATORY",
  "periodId": 4,
  "periodName": "Kỳ phí quản lý thử nghiệm tháng 12",
  "amount": 300000,
  "currency": "VND",
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng một phần phí quản lý.",
  "collectedAt": "2026-12-18T09:00:00+07:00",
  "collectedBy": {
    "id": 3,
    "username": "thuphi01",
    "fullName": "Nguyễn Văn Bình"
  },
  "status": "VALID",
  "cancellation": null
}
```

Quy định:

- Dùng tên trường và enum thống nhất với item của `GET /api/transactions`.
- `transactionCode` trong ví dụ chỉ minh họa; backend tự sinh mã duy nhất.
- `collectedAt` trả thời điểm có độ lệch múi giờ Việt Nam `+07:00`.
- Không trả `requestId`.
- Không thêm số còn thiếu vào DTO giao dịch; frontend tải lại khoản phải thu để lấy số dư mới.

### 5.2. Gửi lại yêu cầu đã thành công

Trả:

```http
200 OK
```

Body là giao dịch đã lưu, cùng `id` và `transactionCode`.

Nếu giao dịch đã hủy, trả `status = CANCELLED` và đối tượng `cancellation` theo contract GET giao dịch.

Không tạo thêm giao dịch và không ghi thêm audit thu tiền.

### 5.3. Mở biên nhận và cập nhật giao diện

Dùng `id` giao dịch để gọi:

```http
GET /api/transactions/{transactionId}/receipt
```

Sau khi thu thành công, frontend tải lại:

- Danh sách giao dịch.
- Khoản phải thu liên quan và số còn thiếu.
- Các số liệu tổng hợp đang hiển thị nếu có.

Việc lập biên nhận hoặc tải lại danh sách thất bại không có nghĩa giao dịch thu đã rollback. Không tự gửi lại bằng khóa mới.

## 6. Xử lý lỗi

Sử dụng cấu trúc lỗi chung:

```json
{
  "code": "PAYMENT_EXCEEDS_REMAINING",
  "message": "Số tiền thu vượt quá số tiền còn thiếu.",
  "fieldErrors": {}
}
```

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai ID, số tiền, enum, UUID hoặc độ dài |
| `401` | `UNAUTHENTICATED` | Phiên đăng nhập không hợp lệ |
| `403` | `FORBIDDEN` | Không có quyền `PAYMENT_RECORD` |
| `403` | `CSRF_INVALID` | Thiếu hoặc sai CSRF token |
| `404` | `RECEIVABLE_NOT_FOUND` | Khoản phải thu không tồn tại |
| `409` | `PAYMENT_NOT_ALLOWED` | Khoản phải thu không thuộc loại bắt buộc hoặc không còn tiền phải thu |
| `409` | `PAYMENT_EXCEEDS_REMAINING` | Số tiền thu vượt số còn thiếu tại thời điểm xử lý |
| `409` | `IDEMPOTENCY_CONFLICT` | Khóa đã dùng với dữ liệu hoặc người thu khác |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Không trả SQL, stack trace, thông tin phiên hoặc password hash.

Backend phải phân biệt lỗi thu vượt số dư và lỗi khóa gửi trùng để trả đúng mã lỗi; không chuyển mọi lỗi database thành cùng một lỗi nghiệp vụ.

## 7. Đối chiếu database

| Dữ liệu | Nguồn/cột |
|---|---|
| Giao dịch thu | `giao_dich_thu` |
| Khoản phải thu | `khoan_phai_thu` |
| Số đã thu | `khoan_phai_thu.so_tien_da_thu_noi_bo` |
| Khóa chống gửi trùng | `giao_dich_thu.request_id` |
| Người thu | `giao_dich_thu.nguoi_thu_id` → `users.id` |
| Thời điểm thu | `giao_dich_thu.ngay_thu` |
| Hình thức thanh toán | `giao_dich_thu.hinh_thuc_thu` |
| Trạng thái hủy | `huy_giao_dich` |
| Nhật ký | `audit_logs` |

Không thay đổi schema để triển khai API này.

Không sửa hoặc xóa giao dịch thu đã lưu. Sai sót được xử lý bằng nghiệp vụ hủy giao dịch.

## 8. Hướng dẫn frontend

- Form thu tiền mở từ một khoản phải thu cụ thể.
- Hiển thị hộ, khoản thu, kỳ thu, số phải thu, đã thu và còn thiếu.
- Người dùng nhập số tiền thực đóng, hình thức thanh toán, mã tham chiếu và ghi chú.
- Tạo `requestId` bằng UUID trước lần gửi đầu tiên, ví dụ `crypto.randomUUID()`.
- Giữ khóa và dữ liệu trong khi request đang chờ hoặc chưa xác định được kết quả.
- Vô hiệu hóa nút gửi khi đang xử lý.
- Nếu lỗi kết nối, retry phải dùng cùng khóa và cùng dữ liệu.
- Nếu muốn thay đổi dữ liệu sau một kết quả chưa rõ, tra cứu kết quả trước để tránh ghi thu hai lần.
- Sau thành công, lần thu mới sử dụng khóa mới.
- Chỉ hiển thị nút thu khi có quyền và còn thiếu tiền; backend vẫn kiểm tra lại.

## 9. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| PAY-01 | Thu một phần hợp lệ | `201`; tăng số đã thu, giảm số còn thiếu |
| PAY-02 | Thu đúng toàn bộ số còn thiếu | `201`; số còn thiếu bằng `0` |
| PAY-03 | Thu vượt số còn thiếu | `409 PAYMENT_EXCEEDS_REMAINING`; không lưu |
| PAY-04 | Số tiền bằng `0`, âm, có phần lẻ như `1000.5` hoặc vượt 13 chữ số phần nguyên | `400 VALIDATION_ERROR`; không tạo giao dịch, không đổi bộ đếm và không ghi audit thu tiền |
| PAY-05 | Khoản phải thu không tồn tại | `404 RECEIVABLE_NOT_FOUND` |
| PAY-06 | Khoản phải thu đã đóng đủ, dùng khóa mới | `409 PAYMENT_NOT_ALLOWED` |
| PAY-07 | Thiếu trường, enum sai hoặc chuỗi quá dài | `400 VALIDATION_ERROR` |
| PAY-08 | Chưa đăng nhập, thiếu quyền hoặc CSRF sai | Trả lỗi theo thiết kế bảo mật; không lưu |
| PAY-09 | Gửi lại cùng khóa, dữ liệu và người thu | `200`; cùng ID; không cộng tiền/audit lần nữa |
| PAY-10 | Cùng khóa nhưng dữ liệu hoặc người thu khác | `409 IDEMPOTENCY_CONFLICT` |
| PAY-11 | Hai request cùng khóa đến đồng thời | Chỉ một giao dịch và một lần cập nhật số đã thu |
| PAY-12 | Hai khóa khác nhau cùng thu vượt tổng số còn thiếu | Không cho tổng thu vượt số phải thu |
| PAY-13 | Lỗi ghi audit sau khi thêm giao dịch | Rollback giao dịch và thay đổi bộ đếm |
| PAY-14 | Thu sau hạn hoặc khi kỳ đã kết thúc | Thành công nếu còn thiếu và các điều kiện khác hợp lệ |
| PAY-15 | Chuyển khoản có/không có mã tham chiếu | Đều hợp lệ trong v1.0 nếu các trường khác đúng |
| PAY-16 | Gửi lại khóa của giao dịch đã hủy | Trả giao dịch cũ với `CANCELLED`; không thu lại |
| PAY-17 | Đọc GET giao dịch và mở biên nhận sau thu | Dữ liệu khớp giao dịch vừa tạo |
| PAY-18 | Response bị mất sau khi giao dịch đã commit | Retry cùng khóa không tạo giao dịch thứ hai |

## 10. Tài liệu liên quan

- `api-receivables.md`: lập khoản phải thu.
- `api-financial-queries.md`: danh sách khoản phải thu và giao dịch.
- `api-documents.md`: thông báo thu tiền và biên nhận.
- `api-voluntary-contributions.md`: đóng góp tự nguyện.
- `api.md`, `auth-and-audit.md`: xác thực, phân quyền, CSRF và audit.

API ghi thu bắt buộc và API đóng góp tự nguyện cùng sử dụng bảng giao dịch. Khi tích hợp phải thống nhất quy ước khóa gửi trùng; `request_id` là duy nhất trên toàn bảng.
