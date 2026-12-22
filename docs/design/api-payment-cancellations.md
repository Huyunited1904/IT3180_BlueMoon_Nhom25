# Thiết kế API hủy giao dịch thu tiền

## 1. Mục đích và phạm vi

Tài liệu mô tả API hủy giao dịch thu tiền thuộc **US-14**.

Chức năng bao gồm:

- Hủy toàn bộ một giao dịch đã ghi nhận.
- Lưu người hủy, thời điểm và lý do hủy.
- Điều chỉnh số đã thu của khoản phải thu thông qua trigger.
- Giữ nguyên giao dịch gốc để tra cứu và đối chiếu.

Áp dụng cho cả giao dịch bắt buộc và đóng góp tự nguyện.

Hủy giao dịch là điều chỉnh bản ghi thu tiền trong hệ thống, không thực hiện hoàn tiền qua ngân hàng.

Tài liệu là căn cứ triển khai, không xác nhận chức năng đã được kiểm thử hoàn tất.

## 2. Phương thức và quyền truy cập

```http
POST /api/transactions/{transactionId}/cancellations
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

Yêu cầu:

- Có phiên đăng nhập hợp lệ.
- Có quyền `PAYMENT_CANCEL`.
- Gửi cookie phiên và CSRF token theo thiết kế xác thực chung.
- Người hủy được backend lấy từ tài khoản đang đăng nhập.

Theo ma trận quyền hiện tại, `ADMIN` và `FEE_COLLECTOR` được thực hiện thao tác này.

## 3. Dữ liệu đầu vào

### 3.1. Tham số đường dẫn

| Tham số | Kiểu | Quy tắc |
|---|---|---|
| `transactionId` | Số nguyên | ID giao dịch thu; lớn hơn `0` |

Sử dụng ID giao dịch, không dùng mã giao dịch thay cho ID.

### 3.2. Request body

```json
{
  "reason": "Ghi nhận nhầm giao dịch."
}
```

| Trường | Kiểu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `reason` | Chuỗi | Có | Sau khi loại bỏ khoảng trắng đầu/cuối, dài từ 1 đến 500 ký tự |

Frontend không gửi số tiền hủy, người hủy hoặc thời điểm hủy.

Backend tự lấy:

- Số tiền từ giao dịch gốc.
- Người hủy từ phiên đăng nhập.
- Thời điểm hủy từ thời gian hiện tại theo múi giờ `Asia/Ho_Chi_Minh`.

## 4. Quy tắc xử lý

### 4.1. Kiểm tra giao dịch

Backend kiểm tra:

- ID và lý do hợp lệ.
- Giao dịch tồn tại.
- Giao dịch chưa có bản ghi hủy.
- Thời điểm hủy không trước thời điểm thu.

Trong v1.0, người có quyền `PAYMENT_CANCEL` được hủy giao dịch hợp lệ, không giới hạn chỉ giao dịch do chính mình thu.

Không chặn hủy chỉ vì kỳ thu đã kết thúc hoặc khoản thu đã ngừng hoạt động.

### 4.2. Hủy toàn bộ giao dịch

Một thao tác hủy áp dụng cho toàn bộ số tiền của một giao dịch.

Không hỗ trợ hủy một phần.

Ví dụ:

| Thông tin | Trước hủy | Sau hủy |
|---|---:|---:|
| Số phải thu | 700.000 | 700.000 |
| Số đã thu | 300.000 | 0 |
| Số còn thiếu | 400.000 | 700.000 |

Nếu có nhiều giao dịch thu, chỉ loại số tiền của giao dịch bị hủy. Các giao dịch khác giữ nguyên.

### 4.3. Lưu thông tin hủy

Thêm một bản ghi vào `huy_giao_dich`, gồm:

- `id_giao_dich`.
- `nguoi_huy_id`.
- `thoi_diem_huy`.
- `ly_do_huy`.

Không sửa hoặc xóa bản ghi trong `giao_dich_thu`.

Không đổi số tiền giao dịch gốc thành `0`.

Thông tin hủy đã lưu không được sửa hoặc xóa bằng API này.

### 4.4. Cập nhật số đã thu

Đối với giao dịch bắt buộc:

- Trigger tự trừ số tiền giao dịch khỏi `so_tien_da_thu_noi_bo` của khoản phải thu.
- Backend không tự trừ thêm.
- Số còn thiếu và trạng thái thanh toán được xác định lại theo dữ liệu sau hủy.

Đối với giao dịch tự nguyện:

- `id_khoan_phai_thu` là `null`, không cập nhật bộ đếm khoản phải thu.
- GET và thống kê xử lý giao dịch đã hủy theo contract tương ứng.

### 4.5. Chống hủy hai lần

Database có ràng buộc:

```sql
UNIQUE (id_giao_dich)
```

Nếu giao dịch đã hủy, trả:

```http
409 Conflict
```

Mã lỗi: `TRANSACTION_ALREADY_CANCELLED`.

Không tạo thêm bản ghi hủy, không trừ tiền hoặc ghi audit thành công lần nữa.

API này không nhận `requestId`. Ràng buộc một lần hủy cho mỗi giao dịch bảo vệ việc gửi lặp.

Nếu mất kết nối sau khi gửi, frontend tải lại danh sách giao dịch để kiểm tra trạng thái trước khi thử lại. Nếu lần đầu đã thành công, lần gửi lại trả `409`.

### 4.6. Transaction và kiểm soát đồng thời

Các bước sau thực hiện trong cùng transaction:

1. Khóa dữ liệu liên quan và kiểm tra lại giao dịch chưa hủy.
2. Thêm bản ghi hủy.
3. Trigger điều chỉnh bộ đếm nếu có khoản phải thu.
4. Ghi audit.
5. Commit và trả kết quả.

Nếu trigger hoặc audit thất bại, rollback toàn bộ, bao gồm thay đổi số đã thu.

Khi thao tác liên quan đến khoản phải thu, thống nhất thứ tự khóa với luồng ghi thu: khoản phải thu trước, giao dịch sau.

Nếu hai request cùng hủy một giao dịch:

- Chỉ một request thành công.
- Request còn lại trả `409 TRANSACTION_ALREADY_CANCELLED`.
- Số đã thu chỉ bị trừ một lần.

Lỗi trùng ràng buộc hủy phải được xử lý thành lỗi nghiệp vụ; không trả SQL hoặc stack trace.

### 4.7. Ghi audit

Sử dụng:

```text
action: PAYMENT_CANCEL
entityType: TRANSACTION
entityId: ID giao dịch gốc
```

Audit ghi nhận:

- Giao dịch bị hủy.
- Số tiền giao dịch.
- Khoản phải thu liên quan nếu có.
- Người thao tác, thời điểm và lý do hủy.
- Trạng thái chuyển từ `VALID` sang `CANCELLED`.

Không ghi cookie phiên hoặc CSRF token.

## 5. Kết quả thành công

Trả:

```http
201 Created
```

Body:

```json
{
  "transactionId": 1001,
  "transactionCode": "GD-000001",
  "status": "CANCELLED",
  "cancellation": {
    "cancelledAt": "2026-12-19T10:00:00+07:00",
    "cancelledBy": {
      "id": 1,
      "username": "admin",
      "fullName": "Quản trị viên"
    },
    "reason": "Ghi nhận nhầm giao dịch."
  }
}
```

Quy định:

- `transactionId` là ID giao dịch gốc, không phải ID bản ghi hủy.
- `transactionCode` là mã giao dịch gốc.
- Cấu trúc `cancellation` thống nhất với `GET /api/transactions`.
- Thời điểm trả về có độ lệch múi giờ Việt Nam `+07:00`.

Sau thành công, frontend tải lại:

- Danh sách giao dịch.
- Khoản phải thu liên quan và số còn thiếu.
- Chứng từ hoặc số liệu tổng hợp đang hiển thị nếu có.

Trạng thái biên nhận sau hủy tuân theo `api-documents.md`; không tiếp tục hiển thị biên nhận cũ như giao dịch còn hiệu lực.

## 6. Xử lý lỗi

Sử dụng cấu trúc lỗi chung:

```json
{
  "code": "TRANSACTION_ALREADY_CANCELLED",
  "message": "Giao dịch đã được hủy.",
  "fieldErrors": {}
}
```

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | ID không hợp lệ; lý do thiếu, rỗng hoặc vượt 500 ký tự sau trim |
| `401` | `UNAUTHENTICATED` | Phiên đăng nhập không hợp lệ |
| `403` | `FORBIDDEN` | Không có quyền `PAYMENT_CANCEL` |
| `403` | `CSRF_INVALID` | Thiếu hoặc sai CSRF token |
| `404` | `TRANSACTION_NOT_FOUND` | Giao dịch không tồn tại |
| `409` | `TRANSACTION_ALREADY_CANCELLED` | Giao dịch đã có bản ghi hủy |
| `409` | `CANCELLATION_NOT_ALLOWED` | Thời điểm hủy trước thời điểm thu |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến hoặc dữ liệu số dư không nhất quán |

Nếu dữ liệu số dư không nhất quán, không cố trừ tiền hoặc sửa số dư để cho phép hủy; rollback và ghi log nội bộ để kiểm tra.

## 7. Đối chiếu database

| Dữ liệu | Nguồn |
|---|---|
| Giao dịch gốc, số tiền và thời điểm thu | `giao_dich_thu` |
| Người hủy, thời điểm, lý do | `huy_giao_dich` |
| Thông tin người hủy | `users` |
| Số đã thu của khoản phải thu | `khoan_phai_thu.so_tien_da_thu_noi_bo` |
| Nhật ký | `audit_logs` |

Trigger hiện tại:

- `trg_huy_bi`: kiểm tra thời điểm hủy.
- `trg_huy_ai`: điều chỉnh bộ đếm khoản phải thu.
- `trg_huy_bu`, `trg_huy_bd`: cấm sửa/xóa thông tin hủy.

Không cần thay đổi schema để triển khai API này.

## 8. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| CANCEL-01 | Hủy giao dịch bắt buộc hợp lệ | `201`; tạo bản ghi hủy, giảm số đã thu và ghi audit |
| CANCEL-02 | Hủy một trong nhiều lần đóng | Chỉ trừ số tiền giao dịch bị hủy |
| CANCEL-03 | Hủy giao dịch tự nguyện | `201`; không cập nhật khoản phải thu |
| CANCEL-04 | Giao dịch không tồn tại | `404 TRANSACTION_NOT_FOUND` |
| CANCEL-05 | Giao dịch đã hủy | `409`; không trừ tiền hoặc ghi audit thành công lần nữa |
| CANCEL-06 | Lý do thiếu, toàn khoảng trắng hoặc quá 500 ký tự sau trim | `400 VALIDATION_ERROR` |
| CANCEL-07 | Chưa đăng nhập, thiếu quyền hoặc CSRF sai | Trả lỗi theo thiết kế bảo mật; không thay đổi dữ liệu |
| CANCEL-08 | Hai request hủy cùng giao dịch đồng thời | Chỉ một thành công; số đã thu bị trừ một lần |
| CANCEL-09 | Lỗi ghi audit | Rollback bản ghi hủy và thay đổi bộ đếm |
| CANCEL-10 | Thời điểm thu nằm sau thời điểm hủy | `409 CANCELLATION_NOT_ALLOWED` |
| CANCEL-11 | Kiểm tra giao dịch gốc sau hủy | Giữ nguyên bản ghi và số tiền |
| CANCEL-12 | GET danh sách sau hủy | Trả `CANCELLED` và đủ thông tin `cancellation` |
| CANCEL-13 | Kiểm tra khoản phải thu và chứng từ sau hủy | Khớp số dư mới và quy tắc chứng từ |
| CANCEL-14 | Thu và hủy đồng thời trên cùng khoản phải thu | Không mất cập nhật; số dư nhất quán |
| CANCEL-15 | Kỳ đã kết thúc hoặc khoản thu ngừng hoạt động | Vẫn cho hủy nếu giao dịch hợp lệ và chưa hủy |

## 9. Tài liệu liên quan

- `api-payments.md`: ghi thu bắt buộc.
- `api-voluntary-contributions.md`: đóng góp tự nguyện.
- `api-financial-queries.md`: danh sách giao dịch và số dư.
- `api-documents.md`: thông báo thu tiền và biên nhận.
- `api.md`, `auth-and-audit.md`: xác thực, phân quyền, CSRF và audit.
