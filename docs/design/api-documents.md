# Thiết kế API thông báo thu tiền và biên nhận

## 1. Mục đích và phạm vi

Tài liệu mô tả API cung cấp dữ liệu cho:

- **US-12:** xem và in thông báo thu tiền.
- **US-13:** xem, in và in lại biên nhận.

Biên nhận hỗ trợ giao dịch thu bắt buộc và đóng góp tự nguyện.

Backend trả JSON. Frontend dựng bản xem trước và sử dụng chức năng in của trình duyệt.

**Trạng thái:** hợp đồng thiết kế phục vụ triển khai. Chưa xác nhận các endpoint đã được lập trình hoặc kiểm thử hoàn tất.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-09 | Khoản phải thu và căn cứ tính phí |
| US-10 | Giao dịch thu tiền bắt buộc |
| US-11 | Giao dịch đóng góp tự nguyện |
| US-12 | Thông báo thu tiền |
| US-13 | Biên nhận và in lại |
| US-14 | Trạng thái và thông tin hủy giao dịch |
| NFR-002 | Kiểm tra xác thực và quyền |
| NFR-007 | Hiển thị tiếng Việt, số tiền và lỗi rõ ràng |

## 3. Nguyên tắc nghiệp vụ

### 3.1. Xem hoặc in không tạo giao dịch

Các endpoint sử dụng GET và không thay đổi dữ liệu nghiệp vụ.

Xem, tải lại hoặc in không được:

- Tạo khoản phải thu mới.
- Tạo giao dịch thu tiền mới.
- Thay đổi số tiền đã thu.
- Sinh lại mã giao dịch.
- Hủy hoặc khôi phục giao dịch.

Không yêu cầu `Idempotency-Key` cho các endpoint đọc chứng từ.

### 3.2. Backend xác định nội dung chứng từ

Frontend chỉ gửi ID đối tượng cần xem.

Backend truy vấn và xác định thông tin hộ, khoản thu, kỳ/đợt, số tiền, người thu và trạng thái.

Không nhận số tiền hoặc trạng thái do frontend tự cung cấp để dựng chứng từ chính thức.

### 3.3. Nguồn dữ liệu

| Nội dung | Nguồn |
|---|---|
| Diện tích và đơn giá áp dụng | Snapshot khoản phải thu |
| Hạn đóng | Giá trị đã lưu trên khoản phải thu |
| Tiền một lần đóng | Giao dịch gốc |
| Thời điểm và tài khoản thu | Giao dịch gốc |
| Tổng đã thu/còn phải thu | Giao dịch còn hiệu lực tại thời điểm đọc |
| Trạng thái hủy | Bản ghi hủy |
| Tên chủ hộ, khoản thu, người thu | Dữ liệu hiện có nếu chưa lưu snapshot |

Không dùng diện tích hiện tại để tính lại khoản phải thu cũ.

Thông tin tên hiển thị chưa có snapshot không được mô tả như bản lưu bất biến tại thời điểm phát hành.

### 3.4. Giới hạn in lại

Thiết kế hiện tại dựng chứng từ từ dữ liệu đang lưu, chưa lưu riêng từng phiên bản phát hành.

Do đó:

- Mã giao dịch và số tiền giao dịch giữ nguyên.
- Trạng thái hủy có thể thay đổi.
- Số dư hiện tại có thể thay đổi sau các lần đóng tiếp theo.
- Tên hiển thị có thể thay đổi nếu hồ sơ nguồn được sửa.

Yêu cầu in lại đúng hoàn toàn bản phát hành ban đầu cần thiết kế snapshot hoặc phiên bản chứng từ riêng.

## 4. Quy ước và quyền truy cập

### 4.1. Dữ liệu

- JSON, tên trường `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Ngày sử dụng `YYYY-MM-DD`.
- Thời điểm sử dụng ISO 8601 có múi giờ.
- Quy ước múi giờ: `Asia/Ho_Chi_Minh`.
- Tiền sử dụng VND và kiểu số chính xác.
- Với giao dịch tạo mới theo hợp đồng hiện tại, số tiền là số nguyên đồng.

`generatedAt` là thời điểm backend dựng phản hồi, không phải thời điểm thu hoặc xác nhận máy in đã in thành công.

### 4.2. Quyền

Tất cả endpoint yêu cầu phiên hợp lệ.

| Chứng từ | Có ít nhất một quyền |
|---|---|
| Thông báo thu tiền | `FEE_CONFIG`, `PAYMENT_RECORD`, `REPORT_VIEW` |
| Biên nhận | `PAYMENT_RECORD`, `REPORT_VIEW` |

Backend kiểm tra quyền và phạm vi dữ liệu trước khi trả chứng từ.

### 4.3. Bộ nhớ đệm

Response sử dụng:

```http
Cache-Control: no-store
```

Frontend không giữ chứng từ nhạy cảm như dữ liệu dùng chung sau khi đăng xuất.

## 5. Nguồn ID để mở chứng từ

Các danh sách dùng chung được mô tả trong `api-financial-queries.md`:

| Nguồn | Trường sử dụng | Chứng từ |
|---|---|---|
| `GET /api/receivables` | `items[].id` | Thông báo thu tiền |
| `GET /api/transactions` | `items[].id` | Biên nhận |
| Response ghi nhận thu bắt buộc | ID giao dịch được trả về | Biên nhận |
| `GET /api/voluntary-contributions` hoặc response tạo đóng góp | `id` giao dịch | Biên nhận tự nguyện |

`id` của đóng góp tự nguyện là ID trong bảng giao dịch chung, không phải ID của một bảng đóng góp riêng.

Frontend không tự suy ra ID từ mã hiển thị và không hard-code ID.

Các API danh sách phải được triển khai trước khi chuyển các màn hình chọn dữ liệu từ mock sang dữ liệu thật.

## 6. API thông báo thu tiền

### 6.1. Endpoint

```http
GET /api/receivables/{receivableId}/notice
```

### 6.2. Phạm vi

Một thông báo tương ứng một khoản phải thu:

- Một hộ.
- Một khoản thu bắt buộc.
- Một kỳ thu.

Endpoint chưa thiết kế thông báo gộp nhiều khoản hoặc in hàng loạt.

Khoản tự nguyện không tạo công nợ và không dùng endpoint này để thông báo số tiền bắt buộc phải đóng.

### 6.3. Request

`receivableId` là ID khoản phải thu, lớn hơn `0`.

Không có request body.

### 6.4. Luồng xử lý

1. Kiểm tra xác thực và quyền.
2. Kiểm tra ID và khoản phải thu.
3. Lấy thông tin hộ, khoản thu và kỳ.
4. Lấy snapshot diện tích, đơn giá và hạn đóng.
5. Tính tổng giao dịch còn hiệu lực.
6. Xác định số còn phải thu và trạng thái.
7. Trả DTO.

Số tiền trong cùng response phải nhất quán. Không đọc số đã thu và số còn thiếu từ các trạng thái dữ liệu khác nhau do thao tác đồng thời.

### 6.5. Response

```http
200 OK
Content-Type: application/json
Cache-Control: no-store
```

```json
{
  "documentType": "PAYMENT_NOTICE",
  "generatedAt": "2026-12-10T09:30:00+07:00",
  "issuer": {
    "name": "Ban quản trị chung cư BlueMoon"
  },
  "receivableId": 201,
  "household": {
    "id": 101,
    "householdCode": "HO-001",
    "apartmentCode": "A1201",
    "headOfHouseholdName": "Nguyễn Văn An"
  },
  "fee": {
    "id": 12,
    "name": "Phí quản lý chung cư",
    "type": "MANDATORY"
  },
  "period": {
    "id": 25,
    "code": "2026-11",
    "name": "Tháng 11/2026"
  },
  "calculation": {
    "method": "AREA_BASED",
    "areaApplied": 70,
    "unitPriceApplied": 10000,
    "unit": "VND/m2"
  },
  "amountDue": 700000,
  "paidAmount": 300000,
  "remainingAmount": 400000,
  "dueDate": "2026-11-30",
  "paymentStatus": "PARTIALLY_PAID",
  "isOverdue": true,
  "currency": "VND"
}
```

### 6.6. Công thức và trạng thái

```text
paidAmount = Tổng giao dịch hợp lệ, chưa bị hủy

remainingAmount = amountDue - paidAmount

isOverdue = Hôm nay > dueDate và remainingAmount > 0
```

| Giá trị API | Điều kiện |
|---|---|
| `UNPAID` | Đã thu bằng 0 |
| `PARTIALLY_PAID` | Đã thu lớn hơn 0 và nhỏ hơn phải thu |
| `PAID` | Đã thu bằng phải thu |
| `OVERPAID` | Đã thu lớn hơn phải thu |

`OVERPAID` dùng phát hiện dữ liệu bất thường, không phải cho phép thu vượt.

Không ép số còn phải thu âm về 0 để che sai lệch.

Khoản đã đóng đủ vẫn xem được thông báo; giao diện thể hiện rõ còn 0 và đã đóng đủ.

### 6.7. Cách tính

| API | Database | Dữ liệu |
|---|---|---|
| `AREA_BASED` | `THEO_DIEN_TICH` | Diện tích và đơn giá áp dụng |
| `FIXED_PER_HOUSEHOLD` | `CO_DINH_MOI_HO` | Diện tích là null, số tiền theo mức áp dụng |

Frontend không mặc định mọi khoản đều tính theo diện tích.

## 7. API biên nhận

### 7.1. Endpoint

```http
GET /api/transactions/{transactionId}/receipt
```

### 7.2. Request và phạm vi

- `transactionId` lớn hơn `0`.
- Không có request body.
- Một biên nhận tương ứng một giao dịch đã commit.
- Hỗ trợ giao dịch bắt buộc và tự nguyện.

Hai lần đóng tiền là hai giao dịch với hai biên nhận tương ứng.

### 7.3. Luồng xử lý

1. Kiểm tra xác thực và quyền.
2. Tìm giao dịch.
3. Lấy hộ, khoản thu, kỳ/đợt và người thu.
4. Xác định trạng thái hủy.
5. Với thu bắt buộc, lấy tình hình khoản phải thu hiện tại.
6. Sinh chuỗi tiền bằng chữ từ số tiền giao dịch.
7. Trả DTO.

Không tạo mã giao dịch mới khi xem hoặc in.

### 7.4. Response thu bắt buộc

```json
{
  "documentType": "PAYMENT_RECEIPT",
  "generatedAt": "2026-12-10T09:30:00+07:00",
  "issuer": {
    "name": "Ban quản trị chung cư BlueMoon"
  },
  "transactionId": 1001,
  "transactionCode": "GD-000001",
  "transactionStatus": "VALID",
  "household": {
    "id": 101,
    "householdCode": "HO-001",
    "apartmentCode": "A1201",
    "headOfHouseholdName": "Nguyễn Văn An"
  },
  "fee": {
    "id": 12,
    "name": "Phí quản lý chung cư",
    "type": "MANDATORY"
  },
  "period": {
    "id": 25,
    "code": "2026-11",
    "name": "Tháng 11/2026"
  },
  "amount": 300000,
  "amountInWords": "Ba trăm nghìn đồng chẵn.",
  "currency": "VND",
  "paymentMethod": "CASH",
  "referenceCode": null,
  "collectedAt": "2026-11-15T09:00:00+07:00",
  "collectedBy": {
    "id": 3,
    "username": "thuphi01",
    "fullName": "Nguyễn Văn Bình"
  },
  "note": null,
  "receivableSummary": {
    "receivableId": 201,
    "amountDue": 700000,
    "paidAmount": 300000,
    "remainingAmount": 400000,
    "balanceAsOf": "2026-12-10T09:30:00+07:00"
  },
  "cancellation": null
}
```

### 7.5. Số tiền bằng chữ

`amountInWords`:

- Do backend sinh từ chính trường `amount`.
- Không nhận từ frontend.
- Không lấy từ chuỗi mẫu viết sẵn.
- Sử dụng tiếng Việt và đơn vị đồng.
- Phải khớp số tiền giao dịch.
- Không thay đổi số tiền gốc để phục vụ chuyển đổi.

Frontend hiển thị chuỗi backend trả về, không triển khai bộ chuyển đổi độc lập.

Nếu có dữ liệu cũ chứa phần lẻ, backend phải xử lý theo quy tắc được nhóm thống nhất trước khi hỗ trợ in; không âm thầm làm tròn hoặc bỏ phần lẻ.

### 7.6. Tiền giao dịch và số dư hiện tại

| Trường | Ý nghĩa |
|---|---|
| `amount` | Tiền của riêng lần đóng |
| `amountInWords` | Cách đọc số tiền của riêng lần đóng |
| `receivableSummary` | Tình hình khoản phải thu tại thời điểm đọc |
| `balanceAsOf` | Thời điểm xác định tình hình thanh toán |

Ví dụ:

- Giao dịch đầu là 300.000 đồng.
- Sau đó hộ đóng thêm 400.000 đồng.
- Khi mở lại biên nhận đầu, `amount` vẫn là 300.000 đồng.
- `paidAmount` hiện tại có thể là 700.000 đồng.

Nếu hiển thị số dư, frontend ghi rõ “Tình hình thanh toán tại thời điểm tra cứu”.

Không ghi “Còn thiếu ngay sau lần đóng” khi chưa lưu và xác định được số dư lịch sử tương ứng.

### 7.7. Response đóng góp tự nguyện

```json
{
  "documentType": "PAYMENT_RECEIPT",
  "generatedAt": "2026-12-10T09:30:00+07:00",
  "issuer": {
    "name": "Ban quản trị chung cư BlueMoon"
  },
  "transactionId": 1002,
  "transactionCode": "GD-TN-000001",
  "transactionStatus": "VALID",
  "household": {
    "id": 101,
    "householdCode": "HO-001",
    "apartmentCode": "A1201",
    "headOfHouseholdName": null
  },
  "fee": {
    "id": 13,
    "name": "Quỹ khuyến học",
    "type": "VOLUNTARY"
  },
  "period": {
    "id": 26,
    "code": "KH-2026",
    "name": "Đợt vận động quỹ khuyến học 2026"
  },
  "amount": 100000,
  "amountInWords": "Một trăm nghìn đồng chẵn.",
  "currency": "VND",
  "paymentMethod": "CASH",
  "referenceCode": null,
  "collectedAt": "2026-12-10T09:00:00+07:00",
  "collectedBy": {
    "id": 3,
    "username": "thuphi01",
    "fullName": "Nguyễn Văn Bình"
  },
  "note": "Đóng góp quỹ khuyến học.",
  "receivableSummary": null,
  "cancellation": null
}
```

Với tự nguyện:

- `receivableSummary = null`.
- Không hiển thị số nợ hoặc số còn phải đóng.
- Không tạo khoản phải thu để dựng biên nhận.

### 7.8. Giao dịch đã hủy

Vẫn cho người có quyền xem, nhưng response phải thể hiện:

```json
{
  "transactionStatus": "CANCELLED",
  "cancellation": {
    "cancelledAt": "2026-12-10T10:00:00+07:00",
    "cancelledBy": {
      "id": 1,
      "username": "admin",
      "fullName": "Quản trị viên"
    },
    "reason": "Ghi nhận nhầm giao dịch."
  }
}
```

Đoạn trên chỉ minh họa các trường thay đổi; response thực tế giữ đầy đủ cấu trúc biên nhận.

Quy tắc:

- Giữ số tiền giao dịch gốc, không đổi thành 0.
- Bản xem và bản in đều ghi rõ “GIAO DỊCH ĐÃ HỦY”.
- Không thể hiện giao dịch như còn hiệu lực.
- Nếu có `receivableSummary`, tổng đã thu hiện tại không bao gồm giao dịch đã hủy.

## 8. Chủ hộ, người nộp và người thu

### 8.1. Chủ hộ

`household.headOfHouseholdName`:

- Là tên chủ hộ hiện tại theo dữ liệu truy vấn.
- Trả `null` nếu không có chủ hộ hiện tại.
- Frontend hiển thị “—” khi null.
- Không coi việc thiếu tên chủ hộ là lý do tự điền tên giả.
- Không mô tả đây là tên chủ hộ tại thời điểm thu nếu chưa lưu snapshot.

### 8.2. Người trực tiếp nộp tiền

V1.0 chưa bổ sung `payerName`.

Phần ký:

```text
Người nộp tiền
(Ký, ghi rõ họ tên)
```

được để trống cho ký tay.

Không tự lấy tên chủ hộ làm tên người trực tiếp nộp thay.

### 8.3. Người thu

Sử dụng:

```json
{
  "id": 3,
  "username": "thuphi01",
  "fullName": "Nguyễn Văn Bình"
}
```

- ID người thu lấy từ giao dịch gốc.
- Tên hiển thị lấy từ tài khoản liên quan nếu chưa có snapshot.
- Không dùng người đang mở hoặc in chứng từ thay cho người đã thu.
- Không trả password hash hoặc dữ liệu xác thực của tài khoản.

## 9. Hướng dẫn frontend và bản in

### 9.1. Luồng thao tác

1. Chọn khoản phải thu hoặc giao dịch từ danh sách.
2. Gọi endpoint chứng từ.
3. Hiển thị loading.
4. Dựng mẫu từ response hợp lệ.
5. Cho phép in.
6. Gọi chức năng in trình duyệt.

Không tự tính lại tiền chính thức trên frontend.

### 9.2. Thông báo thu tiền

Thể hiện:

- Đơn vị.
- Mã hộ, căn hộ và chủ hộ nếu có.
- Khoản thu và kỳ.
- Căn cứ tính phí.
- Phải thu, đã thu, còn phải thu.
- Hạn đóng.
- Thời điểm dựng thông báo.
- Trạng thái thanh toán và quá hạn phù hợp.

### 9.3. Biên nhận

Thể hiện:

- Đơn vị.
- Mã giao dịch.
- Hộ và khoản thu/kỳ.
- Số tiền lần đóng và `amountInWords`.
- Hình thức, thời điểm và người thu.
- Trạng thái hủy nếu có.
- Khu vực ký người nộp, người thu theo mẫu.

Số dư hiện tại là phần bổ sung; nếu hiển thị phải ghi đúng ý nghĩa thời điểm.

### 9.4. Trình bày bản in

- Khổ A4, chữ đọc được.
- Ẩn menu, nút và debug.
- Không cắt mã giao dịch, số tiền, tiền bằng chữ hoặc trạng thái hủy.
- Dữ liệu giả phải có nhãn “BẢN MẪU” trên bản in.
- Kiểm tra tên dài, tiền lớn, dấu tiếng Việt và ngắt trang.
- Không bỏ nhãn hủy khi in.

### 9.5. Giới hạn xác nhận in

`window.print()` chỉ mở chức năng in, không chứng minh đã in giấy thành công.

Không tự ghi trạng thái “đã in thành công” chỉ vì hộp thoại đã mở.

Người dùng hủy in hoặc máy in lỗi không làm thay đổi giao dịch đã lưu.

### 9.6. Thay đổi dữ liệu khi đang xem

Response phản ánh dữ liệu tại thời điểm đọc.

Có thể tải lại trước khi in để lấy trạng thái mới nhất, nhưng không cam kết bản giấy phản ánh mọi thay đổi xảy ra sau đó.

Nếu muốn lưu chứng từ bất biến, cần thiết kế phát hành riêng.

## 10. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | ID sai định dạng hoặc không hợp lệ |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `FORBIDDEN` | Thiếu quyền xem |
| `404` | `RECEIVABLE_NOT_FOUND` | Khoản phải thu không tồn tại |
| `404` | `TRANSACTION_NOT_FOUND` | Giao dịch không tồn tại |
| `500` | `DOCUMENT_DATA_INCONSISTENT` | Dữ liệu bắt buộc thiếu hoặc mâu thuẫn |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Giao dịch đã hủy không phải lỗi 404; trả dữ liệu với `CANCELLED`.

Thiếu chủ hộ hiện tại là trường hợp được hỗ trợ bằng null, không tự coi là dữ liệu chứng từ lỗi.

Thiếu số tiền, mã giao dịch hoặc dữ liệu tài chính bắt buộc không được tự điền 0 hoặc chuỗi giả để báo thành công.

Ví dụ:

```json
{
  "code": "RECEIVABLE_NOT_FOUND",
  "message": "Không tìm thấy khoản phải thu để lập thông báo.",
  "fieldErrors": {}
}
```

Không trả SQL, stack trace hoặc cấu hình nội bộ.

## 11. Đối chiếu database

| Nội dung | Nguồn |
|---|---|
| Khoản phải thu và snapshot | `khoan_phai_thu` |
| Tổng đã thu/còn thiếu | View hoặc truy vấn tổng hợp giao dịch hiệu lực |
| Giao dịch gốc | `giao_dich_thu` |
| Hủy | `huy_giao_dich`, `v_giao_dich_thu` |
| Hộ/căn hộ | `ho_gia_dinh`, `can_ho` |
| Chủ hộ hiện tại | Mô hình chủ hộ/cư trú đã thống nhất |
| Khoản thu và kỳ | `khoan_thu`, `ky_thu` |
| Người thu/người hủy | `users` theo FK đã tích hợp |
| `amountInWords` | Backend sinh từ số tiền |
| Tên đơn vị | Cấu hình chung |

Không cần thêm bảng chỉ để lưu chuỗi tiền bằng chữ.

Không cập nhật bộ đếm tiền hoặc trạng thái giao dịch khi gọi GET.

Các truy vấn dựng cùng một chứng từ phải bảo đảm tính nhất quán dữ liệu.

## 12. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| DOC-01 | Thông báo chưa đóng | Đã thu 0, còn đúng phải thu |
| DOC-02 | Thông báo đóng một phần | Các số khớp giao dịch hiệu lực |
| DOC-03 | Đã đóng đủ | Còn 0, trạng thái PAID |
| DOC-04 | Diện tích hiện tại thay đổi | Khoản cũ dùng snapshot |
| DOC-05 | Quá hạn nhưng đã đóng đủ | Không báo còn nợ quá hạn |
| DOC-06 | Biên nhận bắt buộc | Đúng giao dịch, tiền và người thu |
| DOC-07 | Biên nhận tự nguyện | Không hiển thị công nợ |
| DOC-08 | Có lần đóng tiếp theo | Tiền giao dịch cũ giữ nguyên; số dư hiện tại ghi rõ |
| DOC-09 | Giao dịch đã hủy | Bản xem/in thể hiện đã hủy |
| DOC-10 | Xem/in nhiều lần | Không tạo giao dịch mới |
| DOC-11 | Hủy hộp thoại in | Dữ liệu giữ nguyên |
| DOC-12 | ID không tồn tại | Trả 404 phù hợp |
| DOC-13 | Thiếu quyền/phiên | Bị từ chối |
| DOC-14 | Tiền bằng chữ | Khớp amount, đúng các trường hợp đọc tiền |
| DOC-15 | Chủ hộ null | Hiển thị “—”, vẫn xem được |
| DOC-16 | Người nộp chưa được lưu | Dòng ký để trống, không lấy nhầm tên chủ hộ |
| DOC-17 | Người đang in khác người thu | Hiển thị đúng người thu gốc |
| DOC-18 | Tên dài, tiền lớn | Bản in không cắt nội dung |
| DOC-19 | Dữ liệu giả | Bản in có “BẢN MẪU” |
| DOC-20 | Thu/hủy đồng thời khi đọc | Response nhất quán |
| DOC-21 | Thu vượt do dữ liệu bất thường | Không ép số dư về 0 để che lỗi |
| DOC-22 | Mở từ danh sách tài chính | Dùng đúng ID của khoản/giao dịch |

## 13. Yêu cầu tích hợp tiếp theo

- Hoàn thiện hợp đồng danh sách trong `api-financial-queries.md`.
- Đồng bộ trường người thu với API giao dịch và đóng góp.
- Triển khai bộ chuyển đổi tiền bằng chữ dùng chung tại backend.
- Kiểm tra null chủ hộ và dữ liệu cũ.
- Kiểm tra mẫu A4 thực tế.
- Thống nhất tên đơn vị và quy tắc hiển thị số.
- Nếu phát sinh yêu cầu snapshot hoặc số chứng từ riêng, cập nhật thiết kế trước khi triển khai.

## 14. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/api/receivables/{receivableId}/notice` | JSON thông báo thu tiền |
| `GET` | `/api/transactions/{transactionId}/receipt` | JSON biên nhận |

Chưa thiết kế xuất PDF phía server, gửi email hoặc lưu phiên bản phát hành bất biến.

Tài liệu mô tả hợp đồng API, không xác nhận chức năng hoặc dữ liệu đã được kiểm thử hoàn tất.
