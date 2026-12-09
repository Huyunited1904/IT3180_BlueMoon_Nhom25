# Thiết kế API đóng góp tự nguyện

## 1. Mục đích và phạm vi

Tài liệu mô tả API phục vụ **US-11 — Ghi nhận đóng góp tự nguyện**:

- Ghi nhận số tiền thực tế một hộ đóng góp cho một đợt vận động.
- Xem chi tiết và tra cứu các lần đóng góp.
- Chống tạo giao dịch trùng khi gửi lại cùng một yêu cầu.
- Cung cấp dữ liệu cho biên nhận và thống kê.

Đóng góp tự nguyện không tạo khoản phải thu và không phát sinh công nợ cho hộ không tham gia.

**Trạng thái:** bản thiết kế đề xuất, cần đối chiếu schema và ma trận quyền trước khi triển khai.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-08 | Cung cấp khoản thu tự nguyện và kỳ/đợt vận động |
| US-11 | Ghi nhận số tiền đóng góp thực tế |
| US-13 | In và in lại biên nhận từ giao dịch đã lưu |
| US-14 | Hủy giao dịch ghi nhận sai, giữ lịch sử |
| US-16 | Thống kê đóng góp tự nguyện riêng |
| NFR-002 | Kiểm tra xác thực và quyền tại backend |
| NFR-005 | Ghi nhật ký người thực hiện và thao tác |
| NFR-006 | Ghi nhận hoặc hủy giao dịch trong transaction |
| NFR-007 | Thông báo tiếng Việt rõ ràng |

Chống ghi nhận trùng bằng khóa request là cơ chế triển khai hỗ trợ tính đúng đắn của giao dịch.

## 3. Quy tắc nghiệp vụ

### 3.1. Phân biệt với khoản thu bắt buộc

| Nội dung | Thu bắt buộc | Đóng góp tự nguyện |
|---|---|---|
| Khoản phải thu của hộ | Có | Không |
| Số tiền cần đóng | Theo nghĩa vụ đã lập | Theo số tiền thực đóng |
| Đóng nhiều lần | Được theo số còn thiếu | Được; mỗi lần là giao dịch riêng |
| Giới hạn theo số còn thiếu | Có | Không áp dụng |
| Hộ không tham gia | Có thể còn nghĩa vụ | Không phát sinh nợ |
| Thống kê | Phải thu, đã thu, còn thiếu | Tổng đóng góp thực tế |

Không sử dụng số tiền mục tiêu vận động làm công nợ của từng hộ.

### 3.2. Điều kiện ghi nhận

- Hộ gia đình tồn tại.
- Khoản thu được chọn có loại `TU_NGUYEN`.
- Kỳ/đợt được chọn thuộc đúng khoản thu.
- Kỳ/đợt ở trạng thái được phép nhận đóng góp.
- Số tiền lớn hơn `0`.
- Người thao tác có quyền ghi nhận thu tiền.
- Request có khóa chống gửi trùng hợp lệ.

**Đề xuất:** chỉ ghi nhận khi khoản thu đang hoạt động và kỳ/đợt có trạng thái `DANG_THU`. Quy tắc tiếp nhận tiền sau khi đợt đã kết thúc phải được nhóm chốt riêng.

### 3.3. Nhiều lần đóng góp

Một hộ có thể đóng góp nhiều lần trong cùng một đợt.

Mỗi lần đóng mới:

- Có khóa request mới.
- Tạo một giao dịch riêng.
- Có mã giao dịch riêng.
- Được cộng vào tổng đóng góp nếu chưa bị hủy.

Không đặt ràng buộc duy nhất theo tổ hợp hộ, khoản thu và kỳ để ngăn nhiều lần đóng góp.

## 4. Quy ước API

### 4.1. Dữ liệu

- Endpoint bắt đầu bằng `/api`.
- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Tiền sử dụng đơn vị VND.
- Backend xử lý tiền bằng `BigDecimal`, database dùng `DECIMAL`.
- Không sử dụng `float` hoặc `double` làm cơ sở tính tiền.
- Thời điểm trả về sử dụng ISO 8601 có thông tin múi giờ.

Theo schema hiện tại, số tiền lưu với hai chữ số thập phân. API không tự làm tròn đầu vào vượt độ chính xác được phép; trả lỗi để người dùng kiểm tra.

Nếu nhóm chốt chỉ nhận số nguyên đồng, cần cập nhật validation và test tương ứng.

### 4.2. Xác thực và quyền

| Thao tác | Quyền đề xuất |
|---|---|
| Ghi nhận đóng góp | `PAYMENT_RECORD` |
| Xem danh sách và chi tiết | `PAYMENT_RECORD` hoặc `REPORT_VIEW` |
| Hủy giao dịch | `PAYMENT_CANCEL`, theo thiết kế US-14 |

Ma trận quyền phải được nhóm duyệt trước khi áp dụng.

Các API yêu cầu phiên đăng nhập hợp lệ. API thay đổi dữ liệu yêu cầu CSRF token theo cơ chế bảo mật chung.

Backend lấy người thu từ phiên đăng nhập. Frontend không gửi `collectorId` hoặc ID người thao tác để quyết định actor.

## 5. Chống ghi nhận trùng

### 5.1. Vị trí truyền khóa

Request tạo giao dịch phải có header:

```http
Idempotency-Key: 7ea6c133-0c91-4699-95bf-e3f6c3e6bb24
```

Quy tắc đề xuất:

- Chuỗi ASCII không chứa khoảng trắng.
- Độ dài từ 1 đến 80 ký tự, phù hợp cột `request_id`.
- Khuyến nghị frontend sinh UUID.
- Backend lưu khóa vào `giao_dich_thu.request_id`.
- Không gửi thêm `requestId` trong body.

### 5.2. Cách frontend sử dụng

- Tạo khóa trước lần gửi đầu tiên của một thao tác đóng góp.
- Khi timeout hoặc mất kết nối và cần gửi lại cùng thao tác, giữ nguyên khóa và nội dung.
- Khi bắt đầu một lần đóng góp mới, tạo khóa mới.
- Nếu request trước chưa rõ kết quả, không đổi khóa rồi gửi lại ngay.

Vô hiệu hóa nút khi đang gửi chỉ hỗ trợ giao diện, không thay thế cơ chế tại backend.

### 5.3. Hành vi backend

| Trường hợp | Kết quả |
|---|---|
| Khóa chưa tồn tại, dữ liệu hợp lệ | Tạo giao dịch, trả `201` |
| Khóa đã tồn tại, cùng thao tác, cùng người gửi và cùng dữ liệu nghiệp vụ | Trả giao dịch đã tạo, HTTP `200` |
| Khóa đã tồn tại nhưng khác nội dung hoặc ngữ cảnh thao tác | Trả `409 IDEMPOTENCY_KEY_CONFLICT` |

Backend phải xác thực và kiểm tra quyền trước khi xử lý trả lại giao dịch cũ.

Nội dung so sánh gồm dữ liệu đã chuẩn hóa:

- Hộ gia đình.
- Khoản thu.
- Kỳ/đợt.
- Số tiền.
- Hình thức thu.
- Mã tham chiếu.
- Ghi chú.
- Người ghi nhận và loại thao tác.

Không so sánh chuỗi JSON thô vì thứ tự trường hoặc cách biểu diễn số có thể khác nhau.

### 5.4. Request đồng thời và giao dịch đã hủy

- Hai request cùng khóa không được tạo hai giao dịch.
- Ràng buộc UNIQUE tại database là lớp bảo vệ cuối cùng.
- Khi gặp khóa trùng, backend đọc giao dịch đã commit, đối chiếu nội dung và xử lý theo bảng trên.
- Không bắt lỗi duplicate rồi tiếp tục tùy tiện trong transaction đã bị đánh dấu rollback; cần tổ chức transaction phù hợp.
- Nếu giao dịch cũ đã bị hủy, gửi lại khóa cũ chỉ trả trạng thái hiện tại của giao dịch đó; không tạo lại giao dịch.
- Nếu cần ghi nhận tiền mới sau khi hủy, dùng thao tác và khóa mới.
- Không ghi nhật ký tạo giao dịch thành công lần nữa chỉ vì request được gửi lại.

## 6. API ghi nhận đóng góp

### 6.1. Phương thức và đường dẫn

```http
POST /api/voluntary-contributions
Content-Type: application/json
Idempotency-Key: 7ea6c133-0c91-4699-95bf-e3f6c3e6bb24
```

CSRF header được gửi theo cấu hình xác thực chung, độc lập với `Idempotency-Key`.

### 6.2. Request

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

### 6.3. Mô tả trường

| Trường | Kiểu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `householdId` | Số nguyên | Có | Hộ phải tồn tại |
| `feeId` | Số nguyên | Có | Khoản thu phải là tự nguyện |
| `periodId` | Số nguyên | Có | Đợt thuộc đúng khoản thu và được phép nhận tiền |
| `amount` | Số | Có | Lớn hơn 0, tối đa 2 chữ số thập phân, không vượt khả năng lưu `DECIMAL(15,2)` |
| `paymentMethod` | Chuỗi | Có | Một trong các giá trị tại mục 6.4 |
| `referenceCode` | Chuỗi hoặc `null` | Không | Tối đa 80 ký tự |
| `note` | Chuỗi hoặc `null` | Không | Tối đa 255 ký tự |

Văn bản được trim đầu/cuối; giá trị tùy chọn rỗng được chuẩn hóa thành `null`.

Không nhận các trường sau từ frontend:

- Mã giao dịch do hệ thống sinh.
- Người thu.
- Thời điểm ghi nhận.
- Khoản phải thu.
- Trạng thái hủy.

API này đề xuất ghi nhận khoản tiền tại thời điểm thao tác. Không hỗ trợ người dùng tự nhập lùi hoặc đặt trước thời điểm thu; nhu cầu đó phải được thiết kế bổ sung nếu nhóm xác nhận.

### 6.4. Hình thức thu

| Giá trị API | Giá trị DB |
|---|---|
| `CASH` | `TIEN_MAT` |
| `BANK_TRANSFER` | `CHUYEN_KHOAN` |
| `OTHER` | `KHAC` |

Ghi nhận chuyển khoản chỉ thể hiện thông tin nhân sự nhập vào. API không tự kết nối hoặc đối soát ngân hàng.

### 6.5. Luồng xử lý

1. Kiểm tra phiên, quyền và CSRF.
2. Kiểm tra khóa request và cấu trúc dữ liệu.
3. Nếu khóa đã tồn tại, xử lý theo quy tắc idempotency.
4. Nếu là request mới, kiểm tra hộ, khoản thu và đợt.
5. Kiểm tra số tiền và các điều kiện nghiệp vụ.
6. Sinh mã giao dịch duy nhất.
7. Lưu giao dịch với `id_khoan_phai_thu = NULL`.
8. Ghi nhật ký trong cùng transaction.
9. Commit rồi trả kết quả.

Không tạo dòng trong bảng `khoan_phai_thu`.

Việc replay request đã thành công không bị biến thành giao dịch mới chỉ vì đợt hiện đã kết thúc; vẫn phải kiểm tra quyền và đối chiếu đúng request cũ.

### 6.6. Phản hồi tạo mới thành công

```http
201 Created
```

```json
{
  "id": 1001,
  "transactionCode": "GD-TN-000001",
  "householdId": 101,
  "feeId": 12,
  "periodId": 25,
  "amount": 100000,
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng góp quỹ khuyến học.",
  "collectedAt": "2026-12-09T15:30:00+07:00",
  "collectedBy": {
    "id": 3,
    "username": "thuphi01"
  },
  "status": "VALID",
  "cancellation": null
}
```

Mã giao dịch trong ví dụ chỉ minh họa; quy tắc đánh mã được nhóm thống nhất riêng.

Response không có `remainingAmount` hoặc số nợ, vì giao dịch tự nguyện không gắn nghĩa vụ phải đóng.

### 6.7. Phản hồi khi gửi lại

Cùng khóa và cùng nội dung hợp lệ:

```http
200 OK
```

Trả giao dịch cũ theo cùng cấu trúc response, không tạo thêm bản ghi.

`status` phản ánh trạng thái hiện tại:

| Giá trị | Ý nghĩa |
|---|---|
| `VALID` | Giao dịch còn hiệu lực |
| `CANCELLED` | Giao dịch đã bị hủy |

## 7. API xem chi tiết đóng góp

### 7.1. Phương thức và đường dẫn

```http
GET /api/voluntary-contributions/{contributionId}
```

`contributionId` là ID giao dịch thu tự nguyện, tương ứng `giao_dich_thu.id_giao_dich`.

### 7.2. Quy tắc

- Yêu cầu quyền đọc theo mục 4.2.
- Không thay đổi dữ liệu.
- Chỉ trả giao dịch thuộc khoản thu tự nguyện.
- ID không tồn tại hoặc thuộc giao dịch bắt buộc trả `404 VOLUNTARY_CONTRIBUTION_NOT_FOUND`.

### 7.3. Phản hồi

Trả `200` với cấu trúc như phản hồi tạo mới.

Nếu đã hủy:

```json
{
  "id": 1001,
  "transactionCode": "GD-TN-000001",
  "householdId": 101,
  "feeId": 12,
  "periodId": 25,
  "amount": 100000,
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng góp quỹ khuyến học.",
  "collectedAt": "2026-12-09T15:30:00+07:00",
  "collectedBy": {
    "id": 3,
    "username": "thuphi01"
  },
  "status": "CANCELLED",
  "cancellation": {
    "cancelledAt": "2026-12-09T16:00:00+07:00",
    "cancelledBy": {
      "id": 1,
      "username": "admin"
    },
    "reason": "Ghi nhận nhầm giao dịch."
  }
}
```

## 8. API tra cứu danh sách đóng góp

### 8.1. Phương thức và đường dẫn

```http
GET /api/voluntary-contributions
```

### 8.2. Tham số

| Tham số | Bắt buộc | Ý nghĩa |
|---|---|---|
| `householdId` | Không | Lọc theo hộ |
| `feeId` | Không | Lọc theo khoản thu tự nguyện |
| `periodId` | Không | Lọc theo đợt |
| `status` | Không | `VALID` hoặc `CANCELLED`; bỏ trống lấy cả hai |
| `fromDate` | Không | Ngày bắt đầu tra cứu |
| `toDate` | Không | Ngày kết thúc tra cứu |
| `page` | Không | Mặc định 0; không âm |
| `size` | Không | Mặc định 20; từ 1 đến 100 |

Các bộ lọc được kết hợp bằng AND.

Nếu cùng có hai ngày, `fromDate <= toDate`.

Lọc theo ngày thu, sử dụng múi giờ `Asia/Ho_Chi_Minh`, bao gồm toàn bộ ngày bắt đầu và ngày kết thúc.

Ví dụ:

```http
GET /api/voluntary-contributions?householdId=101&periodId=25&status=VALID&page=0&size=20
```

### 8.3. Phản hồi

```json
{
  "items": [
    {
      "id": 1001,
      "transactionCode": "GD-TN-000001",
      "householdId": 101,
      "feeId": 12,
      "periodId": 25,
      "amount": 100000,
      "paymentMethod": "CASH",
      "collectedAt": "2026-12-09T15:30:00+07:00",
      "status": "VALID"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Sắp xếp theo thời điểm thu giảm dần, sau đó theo ID giảm dần.

Không có kết quả trả `200` với `items: []`.

Danh sách này không phải API thống kê tổng tiền. Không cộng riêng dữ liệu một trang để kết luận tổng đóng góp toàn đợt.

## 9. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai kiểu, sai số tiền hoặc tham số |
| `400` | `IDEMPOTENCY_KEY_REQUIRED` | Thiếu khóa request |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ không tồn tại |
| `400` | `INVALID_FEE_REFERENCE` | Khoản thu không tồn tại |
| `400` | `INVALID_PERIOD_REFERENCE` | Đợt không tồn tại hoặc không thuộc khoản thu |
| `400` | `FEE_NOT_VOLUNTARY` | Chọn khoản thu bắt buộc |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `FORBIDDEN` | Thiếu quyền |
| `403` | `CSRF_INVALID` | CSRF token thiếu/sai theo cơ chế bảo mật |
| `404` | `VOLUNTARY_CONTRIBUTION_NOT_FOUND` | Không tìm thấy giao dịch tự nguyện |
| `409` | `CONTRIBUTION_PERIOD_NOT_OPEN` | Đợt không được phép nhận đóng góp |
| `409` | `FEE_INACTIVE` | Khoản thu không còn hoạt động |
| `409` | `IDEMPOTENCY_KEY_CONFLICT` | Khóa đã dùng cho nội dung hoặc ngữ cảnh khác |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Ví dụ lỗi số tiền:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Số tiền đóng góp chưa hợp lệ.",
  "fieldErrors": {
    "amount": "Số tiền phải lớn hơn 0 và có tối đa 2 chữ số thập phân."
  }
}
```

Ví dụ lỗi khóa:

```json
{
  "code": "IDEMPOTENCY_KEY_CONFLICT",
  "message": "Khóa yêu cầu đã được sử dụng cho một thao tác khác. Vui lòng kiểm tra giao dịch trước khi tiếp tục.",
  "fieldErrors": {}
}
```

Không trả SQL, stack trace hoặc cấu hình nội bộ.

## 10. Transaction, hủy và thống kê

### 10.1. Transaction

Lưu giao dịch và nhật ký trong cùng transaction.

Nếu lỗi trước khi commit:

- Không giữ giao dịch dở dang.
- Không thông báo thành công.
- Không tạo nghĩa vụ phải thu.

### 10.2. Hủy giao dịch

Giao dịch sai được xử lý bằng nghiệp vụ US-14:

- Kiểm tra quyền hủy.
- Bắt buộc lý do.
- Giữ bản ghi gốc.
- Lưu người hủy và thời điểm.
- Không hủy hai lần.
- Loại tiền giao dịch đã hủy khỏi tổng đóng góp hợp lệ.

Tài liệu này không tạo một API hủy riêng trùng với API giao dịch chung.

### 10.3. Biên nhận

Biên nhận lấy từ giao dịch đã commit, thuộc thiết kế US-13.

- Xem hoặc in lại không tạo thêm giao dịch.
- Giao dịch đã hủy không được thể hiện như còn hiệu lực.
- Không tạo khóa request thu tiền mới chỉ để in chứng từ.

### 10.4. Thống kê

- Tổng hợp riêng với khoản thu bắt buộc.
- Chỉ cộng giao dịch còn hiệu lực.
- Hộ không đóng góp không phát sinh nợ.
- Không có số “còn phải đóng” cho khoản tự nguyện.
- Hủy một lần đóng chỉ loại số tiền của giao dịch đó; các lần đóng khác giữ nguyên.

## 11. Đối chiếu database

| Trường API | Cột DB |
|---|---|
| `id` | `giao_dich_thu.id_giao_dich` |
| `transactionCode` | `ma_giao_dich` |
| `householdId` | `id_ho` |
| `feeId` | `id_khoan_thu` |
| `periodId` | `id_ky_thu` |
| `amount` | `so_tien` |
| `paymentMethod` | `hinh_thuc_thu` |
| `referenceCode` | `ma_tham_chieu` |
| `note` | `ghi_chu` |
| `collectedAt` | `ngay_thu` |
| `collectedBy.id` | `nguoi_thu_id` |
| Header `Idempotency-Key` | `request_id` |

Các nguyên tắc tích hợp:

- Dùng bảng `giao_dich_thu`, không bắt buộc tạo bảng đóng góp riêng.
- `id_khoan_phai_thu` phải là `NULL`.
- Trạng thái hủy được xác định từ `huy_giao_dich`.
- Không cộng/trừ bộ đếm thu bắt buộc cho giao dịch tự nguyện.
- Không trả `request_id` trong response chỉ để phục vụ hiển thị.
- Tên bảng tiếng Việt và tên trường API tiếng Anh được ánh xạ tại backend.

## 12. Hướng dẫn frontend

### 12.1. Biểu mẫu

- Chọn hộ.
- Chọn khoản thu tự nguyện.
- Chọn đợt thuộc khoản thu đó.
- Nhập số tiền.
- Chọn hình thức thu.
- Nhập mã tham chiếu và ghi chú nếu có.

Danh sách hộ, khoản thu và đợt lấy từ API quản lý tương ứng sau khi hợp đồng chung được chốt. Không lấy trực tiếp từ database và không hard-code ID.

### 12.2. Khi gửi

1. Kiểm tra dữ liệu cơ bản.
2. Tạo khóa cho thao tác mới.
3. Gửi request kèm cookie, CSRF và `Idempotency-Key`.
4. Vô hiệu hóa nút trong lúc xử lý.
5. Thành công thì hiển thị mã giao dịch và tải lại danh sách.

Không tự hiển thị “đã thu thành công” trước phản hồi backend.

### 12.3. Khi mất kết nối

Không mặc định giao dịch đã thất bại.

- Giữ khóa và nội dung của thao tác đang chưa rõ kết quả.
- Cho phép thử lại cùng khóa.
- Nếu muốn thay đổi dữ liệu, phải xác minh kết quả thao tác cũ trước khi bắt đầu thao tác mới.

## 13. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| VOL-01 | Đóng góp 100.000 đồng hợp lệ | Tạo một giao dịch, trả `201` |
| VOL-02 | Đóng nhiều lần, dùng khóa khác nhau | Tạo các giao dịch riêng |
| VOL-03 | Số tiền bằng 0 hoặc âm | Trả `400`, không lưu |
| VOL-04 | Số tiền quá độ chính xác/giới hạn lưu | Trả `400` |
| VOL-05 | Hộ không tồn tại | Từ chối |
| VOL-06 | Chọn khoản bắt buộc | Từ chối |
| VOL-07 | Đợt không thuộc khoản thu | Từ chối |
| VOL-08 | Đợt chưa mở hoặc đã kết thúc | Từ chối theo quy tắc được duyệt |
| VOL-09 | Thiếu khóa request | Trả `400` |
| VOL-10 | Cùng khóa, cùng nội dung | Trả giao dịch cũ, không thu hai lần |
| VOL-11 | Cùng khóa, khác nội dung | Trả `409` |
| VOL-12 | Hai request cùng khóa đồng thời | Chỉ tạo một giao dịch |
| VOL-13 | Retry giao dịch đã hủy | Không tạo lại; trả trạng thái đã hủy |
| VOL-14 | Thiếu quyền hoặc CSRF không hợp lệ | Bị từ chối |
| VOL-15 | Lỗi ghi nhật ký | Rollback giao dịch |
| VOL-16 | Hộ không tham gia | Không có khoản phải thu/công nợ tự nguyện |
| VOL-17 | Hủy một lần đóng | Chỉ loại tiền của giao dịch bị hủy |
| VOL-18 | In lại biên nhận | Không tạo giao dịch mới |
| VOL-19 | Danh sách không có kết quả | Trả `200`, danh sách rỗng |
| VOL-20 | Xem ID giao dịch bắt buộc qua API này | Trả `404` |

## 14. Nội dung cần nhóm xác nhận

1. Quyền xem danh sách và chi tiết giao dịch.
2. Chỉ nhận đóng góp khi đợt `DANG_THU` và khoản thu đang hoạt động.
3. Có cho nhận đóng góp của hộ ngừng hoạt động hay không.
4. Nhận số nguyên đồng hay tối đa hai chữ số thập phân.
5. Quy tắc sinh mã giao dịch.
6. Nguồn đồng hồ và cách lưu, trả thời điểm theo múi giờ chung.
7. Cách nhận diện người tạo request và xử lý khóa trùng giữa các module.
8. Chính sách xử lý request còn đang thực hiện, lock timeout và deadlock.
9. API cung cấp danh sách khoản thu, đợt cho form.
10. Hành vi điều chỉnh hoặc nhập bổ sung giao dịch quá khứ nếu có nhu cầu.

## 15. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/voluntary-contributions` | Ghi nhận đóng góp |
| `GET` | `/api/voluntary-contributions/{contributionId}` | Xem chi tiết |
| `GET` | `/api/voluntary-contributions` | Tra cứu danh sách |

Tài liệu ghi nhận thiết kế API đề xuất, chưa xác nhận các endpoint đã được triển khai hoặc kiểm thử hoàn tất.
