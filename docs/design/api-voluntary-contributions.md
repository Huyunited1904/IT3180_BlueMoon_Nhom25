# Thiết kế API đóng góp tự nguyện

## 1. Mục đích và phạm vi

Tài liệu mô tả API phục vụ **US-11 — Ghi nhận đóng góp tự nguyện**:

- Ghi nhận số tiền thực tế của một lần đóng góp.
- Tra cứu danh sách và xem chi tiết giao dịch.
- Chống ghi nhận trùng khi gửi lại cùng yêu cầu.
- Cung cấp dữ liệu cho biên nhận và thống kê.

Đóng góp tự nguyện không tạo khoản phải thu và không phát sinh công nợ cho hộ không tham gia.

**Trạng thái:** hợp đồng thiết kế phục vụ triển khai. Backend, frontend và database cần được cập nhật, kiểm thử theo cùng hợp đồng trước khi xác nhận chức năng hoàn thành.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-08 | Khoản thu tự nguyện và kỳ/đợt vận động |
| US-11 | Ghi nhận tiền đóng góp thực tế |
| US-13 | Biên nhận của giao dịch đã lưu |
| US-14 | Hủy giao dịch sai và giữ lịch sử |
| US-16 | Thống kê đóng góp tự nguyện riêng |
| NFR-002 | Xác thực và phân quyền |
| NFR-005 | Nhật ký thao tác |
| NFR-006 | Tính nguyên tử khi ghi nhận và hủy |
| NFR-007 | Thông báo tiếng Việt rõ ràng |

## 3. Quy tắc nghiệp vụ

### 3.1. Phân biệt với khoản thu bắt buộc

| Nội dung | Thu bắt buộc | Đóng góp tự nguyện |
|---|---|---|
| Khoản phải thu của hộ | Có | Không |
| Số tiền cần đóng | Theo nghĩa vụ đã lập | Theo số tiền thực đóng |
| Đóng nhiều lần | Được trong giới hạn còn thiếu | Được, mỗi lần là giao dịch riêng |
| Giới hạn theo số còn thiếu | Có | Không áp dụng |
| Hộ không tham gia | Có thể còn nghĩa vụ | Không phát sinh nợ |
| Thống kê | Phải thu, đã thu, còn thiếu | Tổng tiền đóng góp hợp lệ |

Không biến mục tiêu vận động hoặc mức đóng góp gợi ý thành công nợ của từng hộ.

### 3.2. Điều kiện tạo giao dịch mới

- Hộ tồn tại và đang hoạt động.
- Khoản thu tồn tại, đang hoạt động và thuộc loại tự nguyện.
- Kỳ/đợt thuộc đúng khoản thu.
- Kỳ/đợt có trạng thái `OPEN`.
- Số tiền là số nguyên đồng VND, lớn hơn `0`.
- Người thực hiện có quyền ghi nhận thu tiền.
- Request có khóa chống gửi trùng hợp lệ.

Backend phải kiểm tra lại các điều kiện khi lưu, kể cả khi frontend đã lọc dropdown.

### 3.3. Dữ liệu lịch sử

Hộ, khoản thu hoặc đợt ngừng hoạt động không làm mất các giao dịch đã ghi nhận.

Người có quyền vẫn được tra cứu lịch sử và chứng từ theo phạm vi truy cập được cấp.

### 3.4. Nhiều lần đóng góp

Một hộ được đóng góp nhiều lần trong cùng đợt.

Mỗi lần đóng mới:

- Có khóa request mới.
- Tạo một giao dịch riêng.
- Có mã giao dịch riêng.
- Được cộng vào tổng đóng góp nếu chưa bị hủy.

Không đặt UNIQUE theo hộ, khoản thu và đợt để ngăn nhiều lần đóng góp.

## 4. Quy ước dữ liệu và bảo mật

### 4.1. Định dạng

- Endpoint bắt đầu bằng `/api`.
- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Thời điểm trả về sử dụng ISO 8601 có thông tin múi giờ.
- Sử dụng quy ước múi giờ `Asia/Ho_Chi_Minh`.
- Văn bản được trim đầu/cuối; trường tùy chọn rỗng được chuẩn hóa thành `null`.

### 4.2. Tiền

V1.0 chỉ nhận số nguyên đồng VND:

- Số tiền phải lớn hơn `0`.
- Giá trị có phần lẻ khác `0` bị từ chối.
- Không tự làm tròn để chấp nhận request.
- Các cách biểu diễn số tương đương như `100000` và `100000.00` được hiểu là cùng giá trị.
- Với cột `DECIMAL(15,2)` hiện tại, số nguyên tối đa là `9999999999999`.

Backend sử dụng `BigDecimal`, database sử dụng `DECIMAL`. Không dùng `float` hoặc `double` làm cơ sở tính tiền.

### 4.3. Quyền

| Thao tác | Quyền |
|---|---|
| Ghi nhận đóng góp | `PAYMENT_RECORD` |
| Xem danh sách hoặc chi tiết | Có `PAYMENT_RECORD` hoặc `REPORT_VIEW` |
| Hủy giao dịch | `PAYMENT_CANCEL`, theo hợp đồng US-14 |

Các endpoint yêu cầu phiên đăng nhập hợp lệ.

Request tạo giao dịch yêu cầu CSRF token theo hợp đồng xác thực chung.

Người thu được lấy từ phiên đăng nhập, không nhận ID người thu do frontend quyết định.

## 5. Dữ liệu lựa chọn trên form

### 5.1. Hộ gia đình

Sử dụng API danh sách hộ trong `api-search.md`.

Form tạo giao dịch chỉ cho chọn hộ đang hoạt động. Hợp đồng bộ lọc trạng thái hộ cần được cập nhật đồng bộ trong tài liệu tra cứu.

### 5.2. Khoản thu tự nguyện

Sử dụng endpoint đọc dùng chung:

```http
GET /api/fees?type=VOLUNTARY&active=true&page=0&size=20
```

### 5.3. Kỳ/đợt của khoản thu

```http
GET /api/fees/{feeId}/periods?status=OPEN&page=0&size=20
```

Quy ước trạng thái:

| API | Database |
|---|---|
| `DRAFT` | `CHUAN_BI` |
| `OPEN` | `DANG_THU` |
| `CLOSED` | `DA_KET_THUC` |

Hai endpoint khoản thu và kỳ/đợt được mô tả đầy đủ trong `api-financial-queries.md`.

Yêu cầu tích hợp:

- Người có `PAYMENT_RECORD` phải đọc được dữ liệu phục vụ form.
- Không bắt buộc có quyền sửa cấu hình chỉ để chọn khoản thu.
- Khi đổi khoản thu, xóa lựa chọn đợt cũ và tải lại các đợt tương ứng.
- Hỗ trợ phân trang hoặc tìm thêm lựa chọn.
- Không mặc định trang đầu chứa toàn bộ dữ liệu.
- Không hard-code ID hoặc truy cập trực tiếp database từ frontend.

Các endpoint phục vụ dropdown phải được triển khai trước khi bỏ chế độ mock của form.

## 6. Chống ghi nhận trùng

### 6.1. Header

Request tạo giao dịch bắt buộc có:

```http
Idempotency-Key: 7ea6c133-0c91-4699-95bf-e3f6c3e6bb24
```

Quy tắc:

- Dài từ 1 đến 80 ký tự.
- Chỉ dùng chữ cái ASCII, chữ số, dấu gạch ngang hoặc gạch dưới.
- Khuyến nghị frontend sinh UUID.
- Backend lưu vào `giao_dich_thu.request_id`.
- Không gửi thêm `requestId` trong body.
- Khóa không phải mã giao dịch để hiển thị cho người dùng.

### 6.2. Cách frontend sử dụng

- Sinh khóa trước lần gửi đầu của một thao tác.
- Retry cùng thao tác phải giữ nguyên khóa và dữ liệu.
- Một lần đóng góp mới phải có khóa mới.
- Không tự đổi khóa khi request trước chưa rõ kết quả.
- Không tự động retry request ghi tiền bằng một khóa mới.

### 6.3. Cách backend xử lý

| Trường hợp | Kết quả |
|---|---|
| Khóa chưa có và dữ liệu hợp lệ | Tạo giao dịch, trả `201` |
| Khóa đã có, cùng thao tác, người gửi và nội dung | Trả giao dịch cũ, HTTP `200` |
| Khóa đã có nhưng khác nội dung hoặc ngữ cảnh | Trả `409 IDEMPOTENCY_KEY_CONFLICT` |

Backend phải xác thực và kiểm tra quyền trước khi trả lại giao dịch cũ.

Đối chiếu dữ liệu đã chuẩn hóa:

- Hộ.
- Khoản thu.
- Kỳ/đợt.
- Số tiền.
- Hình thức thu.
- Mã tham chiếu.
- Ghi chú.
- Người ghi nhận và loại thao tác.

Không so sánh chuỗi JSON thô. Thứ tự trường và cách biểu diễn số có thể khác nhưng cùng ý nghĩa.

Các nhãn hiển thị như tên hộ, tên khoản thu không thuộc nội dung request để so sánh.

### 6.4. Request đồng thời

- UNIQUE tại database bảo vệ việc trùng khóa.
- Hai request cùng khóa không được tạo hai giao dịch.
- Backend xử lý xung đột bằng cách đọc giao dịch đã commit và đối chiếu nội dung.
- Nếu request trước còn đang xử lý và hết thời gian chờ, trả lỗi có kiểm soát; frontend không được tự coi là giao dịch chưa tồn tại.
- Cần tổ chức transaction phù hợp khi bắt duplicate; không tiếp tục ghi tùy tiện trong transaction đã bị đánh dấu rollback.

### 6.5. Retry giao dịch đã hủy

Nếu khóa cũ trỏ đến giao dịch đã hủy:

- Không tạo lại giao dịch.
- Trả trạng thái hiện tại của giao dịch cũ khi đáp ứng điều kiện replay.
- Một lần ghi nhận tiền mới phải dùng khóa mới.

Không tạo thêm nhật ký ghi thu thành công chỉ vì request cũ được gửi lại.

## 7. API ghi nhận đóng góp

### 7.1. Endpoint

```http
POST /api/voluntary-contributions
Content-Type: application/json
Idempotency-Key: 7ea6c133-0c91-4699-95bf-e3f6c3e6bb24
```

CSRF header được gửi theo cấu hình chung, độc lập với `Idempotency-Key`.

### 7.2. Request

```json
{
  "householdId": 101,
  "feeId": 12,
  "periodId": 25,
  "amount": 100000,
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng góp quỹ khuyến học."
}
```

### 7.3. Validation

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `householdId` | Có | Hộ tồn tại, đang hoạt động |
| `feeId` | Có | Khoản tự nguyện đang hoạt động |
| `periodId` | Có | Thuộc khoản thu, trạng thái `OPEN` |
| `amount` | Có | Số nguyên đồng dương, trong giới hạn lưu |
| `paymentMethod` | Có | Enum hợp lệ |
| `referenceCode` | Không | Tối đa 80 ký tự |
| `note` | Không | Tối đa 255 ký tự |

Không nhận:

- ID và mã giao dịch do hệ thống sinh.
- Người thu.
- Thời điểm thu.
- Khoản phải thu.
- Trạng thái hủy.
- Các mã/tên dùng để hiển thị.

### 7.4. Hình thức thu

| API | Database |
|---|---|
| `CASH` | `TIEN_MAT` |
| `BANK_TRANSFER` | `CHUYEN_KHOAN` |
| `OTHER` | `KHAC` |

`referenceCode` vẫn tùy chọn khi chuyển khoản. Không yêu cầu nhập mã giả để lưu form.

Ghi nhận chuyển khoản không có nghĩa hệ thống đã tự đối soát ngân hàng.

### 7.5. Thời điểm thu

Backend xác định thời điểm thu khi xử lý giao dịch mới và lưu cố định.

API này chưa hỗ trợ người dùng nhập lùi hoặc đặt trước thời điểm thu. Thời điểm trả về phải tuân theo quy ước múi giờ chung.

Quy định này áp dụng cho giao dịch thu tiền, không thay đổi quy tắc ngày cư trú.

### 7.6. Luồng xử lý

1. Kiểm tra phiên, quyền và CSRF.
2. Kiểm tra khóa request và dữ liệu.
3. Nếu khóa đã tồn tại, xử lý replay hoặc xung đột.
4. Nếu là giao dịch mới, kiểm tra hộ, khoản thu và đợt.
5. Sinh mã giao dịch duy nhất.
6. Lưu giao dịch với `id_khoan_phai_thu = NULL`.
7. Ghi nhật ký trong cùng transaction.
8. Commit rồi trả kết quả.

Không tạo dòng trong `khoan_phai_thu`.

Backend phải bảo đảm điều kiện trạng thái không bị bỏ qua do request đồng thời với thao tác đóng đợt hoặc ngừng khoản thu.

### 7.7. Response tạo mới

```http
201 Created
```

```json
{
  "id": 1001,
  "transactionCode": "GD-TN-000001",
  "householdId": 101,
  "householdCode": "HO-001",
  "apartmentCode": "A1201",
  "feeId": 12,
  "feeName": "Quỹ khuyến học",
  "periodId": 25,
  "periodName": "Đợt vận động quỹ khuyến học 2026",
  "amount": 100000,
  "currency": "VND",
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng góp quỹ khuyến học.",
  "collectedAt": "2026-12-10T09:30:00+07:00",
  "collectedBy": {
    "id": 3,
    "username": "thuphi01",
    "fullName": "Nguyễn Văn Bình"
  },
  "status": "VALID",
  "cancellation": null
}
```

Mã giao dịch trong ví dụ chỉ minh họa.

Các trường mã/tên do backend cung cấp để frontend hiển thị. Nếu chưa lưu snapshot, tên hiển thị là dữ liệu hiện có, không phải bản phát hành bất biến trong quá khứ.

Response không có số nợ hoặc số còn phải đóng.

### 7.8. Response replay

Cùng khóa và cùng nội dung hợp lệ trả `200 OK`, theo cấu trúc tại mục 7.7 và trạng thái hiện tại của giao dịch.

Không kiểm tra điều kiện đợt đang mở để biến request cũ thành giao dịch mới. Quyền đọc dữ liệu và điều kiện replay vẫn phải được kiểm tra.

## 8. API xem chi tiết

### 8.1. Endpoint

```http
GET /api/voluntary-contributions/{contributionId}
```

`contributionId` là ID giao dịch trong `giao_dich_thu`.

### 8.2. Quy tắc

- Yêu cầu quyền đọc.
- Chỉ trả giao dịch thuộc khoản tự nguyện.
- Không thay đổi dữ liệu.
- Không tồn tại hoặc ID thuộc giao dịch bắt buộc trả `404 VOLUNTARY_CONTRIBUTION_NOT_FOUND`.

### 8.3. Response

Trả `200` với cấu trúc tại mục 7.7.

Nếu đã hủy:

- `status = CANCELLED`.
- Giữ nguyên số tiền giao dịch gốc.
- `cancellation` có nội dung:

```json
{
  "cancelledAt": "2026-12-10T10:00:00+07:00",
  "cancelledBy": {
    "id": 1,
    "username": "admin",
    "fullName": "Quản trị viên"
  },
  "reason": "Ghi nhận nhầm giao dịch."
}
```

Không biến số tiền giao dịch đã hủy thành 0.

## 9. API danh sách đóng góp

### 9.1. Endpoint

```http
GET /api/voluntary-contributions
```

### 9.2. Bộ lọc

| Tham số | Bắt buộc | Ý nghĩa |
|---|---|---|
| `householdId` | Không | Theo hộ |
| `feeId` | Không | Theo khoản tự nguyện |
| `periodId` | Không | Theo đợt |
| `status` | Không | `VALID` hoặc `CANCELLED`; bỏ trống lấy cả hai |
| `fromDate` | Không | Ngày đầu khoảng tra cứu |
| `toDate` | Không | Ngày cuối khoảng tra cứu |
| `page` | Không | Mặc định 0, không âm |
| `size` | Không | Mặc định 20, từ 1 đến 100 |

Các bộ lọc kết hợp bằng AND.

Ngày lọc theo `collectedAt`, sử dụng múi giờ `Asia/Ho_Chi_Minh`, bao gồm toàn bộ ngày bắt đầu và ngày kết thúc.

Nếu có đủ hai ngày, yêu cầu `fromDate <= toDate`.

### 9.3. Ví dụ

```http
GET /api/voluntary-contributions?householdId=101&periodId=25&status=VALID&page=0&size=20
```

### 9.4. Response

```json
{
  "items": [
    {
      "id": 1001,
      "transactionCode": "GD-TN-000001",
      "householdId": 101,
      "householdCode": "HO-001",
      "apartmentCode": "A1201",
      "feeId": 12,
      "feeName": "Quỹ khuyến học",
      "periodId": 25,
      "periodName": "Đợt vận động quỹ khuyến học 2026",
      "amount": 100000,
      "currency": "VND",
      "paymentMethod": "CASH",
      "collectedAt": "2026-12-10T09:30:00+07:00",
      "collectedBy": {
        "id": 3,
        "username": "thuphi01",
        "fullName": "Nguyễn Văn Bình"
      },
      "status": "VALID"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Sắp xếp theo `collectedAt` giảm dần, sau đó `id` giảm dần.

Không có kết quả hoặc trang vượt dữ liệu trả `200` với `items: []`. Tổng số phản ánh đúng bộ lọc.

Bộ lọc đúng định dạng nhưng không khớp dữ liệu trả danh sách rỗng; tham số sai định dạng trả `400`.

Không cộng riêng dữ liệu một trang để kết luận tổng đóng góp toàn đợt. Tổng hợp thuộc API thống kê.

## 10. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Dữ liệu, số tiền, khóa hoặc bộ lọc không hợp lệ |
| `400` | `IDEMPOTENCY_KEY_REQUIRED` | Thiếu khóa request |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ không tồn tại |
| `400` | `INVALID_FEE_REFERENCE` | Khoản thu không tồn tại |
| `400` | `INVALID_PERIOD_REFERENCE` | Đợt không tồn tại hoặc không thuộc khoản thu |
| `400` | `FEE_NOT_VOLUNTARY` | Chọn khoản bắt buộc |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `FORBIDDEN` | Thiếu quyền |
| `403` | `CSRF_INVALID` | CSRF không hợp lệ |
| `404` | `VOLUNTARY_CONTRIBUTION_NOT_FOUND` | Không tìm thấy giao dịch tự nguyện |
| `409` | `HOUSEHOLD_INACTIVE` | Hộ không còn hoạt động |
| `409` | `FEE_INACTIVE` | Khoản thu không còn hoạt động |
| `409` | `CONTRIBUTION_PERIOD_NOT_OPEN` | Đợt không ở trạng thái được thu |
| `409` | `IDEMPOTENCY_KEY_CONFLICT` | Khóa đã dùng cho nội dung/ngữ cảnh khác |
| `409` | `REQUEST_IN_PROGRESS` | Request cùng khóa chưa có kết quả cuối cùng sau thời gian chờ |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

### Ví dụ lỗi tiền

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Số tiền đóng góp chưa hợp lệ.",
  "fieldErrors": {
    "amount": "Số tiền phải là số nguyên đồng và lớn hơn 0."
  }
}
```

### Ví dụ khóa xung đột

```json
{
  "code": "IDEMPOTENCY_KEY_CONFLICT",
  "message": "Khóa yêu cầu đã được sử dụng cho một thao tác khác. Vui lòng kiểm tra giao dịch trước khi tiếp tục.",
  "fieldErrors": {}
}
```

Không trả SQL, stack trace hoặc cấu hình nội bộ.

## 11. Transaction, hủy và chứng từ

### 11.1. Transaction

Giao dịch và nhật ký được lưu trong cùng transaction.

Nếu lỗi trước commit:

- Không giữ giao dịch dở dang.
- Không báo thành công.
- Không tạo công nợ.

### 11.2. Hủy

Theo nghiệp vụ US-14:

- Kiểm tra quyền hủy.
- Bắt buộc lý do.
- Giữ giao dịch gốc.
- Lưu người hủy và thời điểm.
- Không hủy hai lần.
- Loại đúng số tiền giao dịch bị hủy khỏi thống kê.

Không thiết kế thêm một API hủy riêng trùng với API giao dịch chung trong tài liệu này.

### 11.3. Biên nhận

Dùng endpoint trong `api-documents.md`:

```http
GET /api/transactions/{transactionId}/receipt
```

`transactionId` chính là `id` giao dịch trả về từ API đóng góp.

Xem hoặc in lại không tạo giao dịch và không cần `Idempotency-Key`.

### 11.4. Thống kê

- Chỉ cộng giao dịch tự nguyện còn hiệu lực.
- Không cộng lẫn vào tổng thu bắt buộc.
- Không tính nợ cho hộ không tham gia.
- Hủy một giao dịch không làm mất các lần đóng khác.

## 12. Đối chiếu database

| Trường API | Nguồn DB |
|---|---|
| `id` | `giao_dich_thu.id_giao_dich` |
| `transactionCode` | `ma_giao_dich` |
| `householdId` | `id_ho` |
| `householdCode` | `ho_gia_dinh.ma_ho` |
| `apartmentCode` | `can_ho.ma_can_ho` |
| `feeId`, `feeName` | `khoan_thu` |
| `periodId`, `periodName` | `ky_thu` |
| `amount` | `so_tien` |
| `paymentMethod` | `hinh_thuc_thu` |
| `referenceCode` | `ma_tham_chieu` |
| `note` | `ghi_chu` |
| `collectedAt` | `ngay_thu` |
| `collectedBy` | `nguoi_thu_id` liên kết `users` |
| `Idempotency-Key` | `request_id` |
| Trạng thái hủy | `huy_giao_dich` |

Yêu cầu:

- Dùng bảng giao dịch hiện có.
- `id_khoan_phai_thu` phải là `NULL`.
- Không cập nhật bộ đếm thu bắt buộc.
- Người thu phải là tài khoản hợp lệ lấy từ session.
- UNIQUE trên `request_id` được giữ.
- Kiểm tra quy tắc tiền nguyên đồng ở backend; DB có thể bổ sung ràng buộc tương ứng sau khi đánh giá dữ liệu cũ.
- Khi truy vấn danh sách, tránh phát sinh một lời gọi riêng cho từng hộ, khoản thu hoặc người thu chỉ để lấy nhãn.

## 13. Hướng dẫn frontend

### Form tạo

1. Chọn hộ đang hoạt động.
2. Chọn khoản tự nguyện đang hoạt động.
3. Chọn đợt `OPEN` của khoản đó.
4. Nhập số nguyên đồng dương.
5. Chọn hình thức thu.
6. Nhập mã tham chiếu và ghi chú nếu có.

`referenceCode` không bắt buộc khi chuyển khoản.

### Khi gửi

- Kiểm tra dữ liệu cơ bản.
- Sinh khóa cho thao tác mới.
- Gửi cookie, CSRF và `Idempotency-Key`.
- Khóa nút trong lúc xử lý.
- Thành công thì hiển thị mã giao dịch và tải lại dữ liệu.

### Khi mất kết nối hoặc đang chờ

- Giữ nguyên khóa và nội dung.
- Không mặc định đã thất bại.
- Cho thử lại cùng khóa.
- Không tự đổi khóa để tránh lỗi.
- Nếu muốn nhập nội dung khác, xác minh kết quả thao tác cũ trước.

### Danh sách và chi tiết

- Hiển thị mã hộ, căn hộ, tên khoản, tên đợt và họ tên người thu.
- Dùng ID cho thao tác, không dùng nhãn làm khóa.
- Thể hiện rõ giao dịch đã hủy.
- Cho mở biên nhận bằng ID giao dịch.
- Lịch sử không bị ẩn chỉ vì hộ hoặc đợt đã ngừng hoạt động.

## 14. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| VOL-01 | Đóng góp hợp lệ | Tạo một giao dịch, trả `201` |
| VOL-02 | Hai lần đóng mới, khóa khác nhau | Tạo hai giao dịch |
| VOL-03 | Tiền bằng 0 hoặc âm | Trả `400` |
| VOL-04 | Tiền có phần lẻ khác 0 | Trả `400`, không tự làm tròn |
| VOL-05 | Tiền vượt giới hạn lưu | Trả `400` |
| VOL-06 | Hộ không tồn tại hoặc ngừng hoạt động | Từ chối theo mã lỗi phù hợp |
| VOL-07 | Chọn khoản bắt buộc/ngừng hoạt động | Từ chối |
| VOL-08 | Đợt sai khoản hoặc không OPEN | Từ chối |
| VOL-09 | Chuyển khoản không có mã tham chiếu | Chấp nhận nếu dữ liệu khác hợp lệ |
| VOL-10 | Thiếu khóa request | Trả `400` |
| VOL-11 | Cùng khóa, cùng nội dung | Trả giao dịch cũ, không thu hai lần |
| VOL-12 | Cùng khóa, khác nội dung | Trả `409` |
| VOL-13 | Hai request cùng khóa đồng thời | Chỉ có một giao dịch |
| VOL-14 | Retry giao dịch đã hủy | Không tạo lại, phản ánh trạng thái hủy |
| VOL-15 | Thiếu quyền hoặc CSRF không hợp lệ | Bị từ chối |
| VOL-16 | Lỗi ghi nhật ký | Rollback |
| VOL-17 | Hộ không tham gia | Không có công nợ tự nguyện |
| VOL-18 | Hủy một lần đóng | Chỉ loại tiền của lần đó |
| VOL-19 | Response danh sách và chi tiết | Có đủ nhãn và collectedBy.fullName |
| VOL-20 | In lại biên nhận | Không tạo giao dịch |
| VOL-21 | Hộ/đợt đã ngừng hoạt động | Vẫn xem được lịch sử theo quyền |
| VOL-22 | Danh sách không có kết quả | Trả `200`, danh sách rỗng |
| VOL-23 | Khoản/đợt đổi trạng thái khi đang gửi | Backend kiểm tra nhất quán, không bỏ qua điều kiện |
| VOL-24 | Xem ID giao dịch bắt buộc qua API này | Trả `404` |

## 15. Nội dung cần hoàn thiện khi tích hợp

- Triển khai và đồng bộ API dropdown trong `api-financial-queries.md`.
- Bổ sung bộ lọc hộ đang hoạt động trong API danh sách hộ.
- Thống nhất quy tắc sinh mã giao dịch.
- Kiểm thử transaction, khóa và retry với backend thực tế.
- Ghép FK tài khoản, nhật ký và cấu hình quyền DB.
- Xử lý dữ liệu lịch sử có phần lẻ nếu đã tồn tại trước khi áp dụng quy tắc tiền nguyên đồng.

## 16. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/voluntary-contributions` | Ghi nhận đóng góp |
| `GET` | `/api/voluntary-contributions/{contributionId}` | Xem chi tiết |
| `GET` | `/api/voluntary-contributions` | Tra cứu danh sách |

Tài liệu mô tả hợp đồng API, chưa xác nhận endpoint hoặc thay đổi database đã được triển khai và kiểm thử hoàn tất.
