# Thiết kế API thông báo thu tiền và biên nhận

## 1. Mục đích và phạm vi

Tài liệu mô tả API cung cấp dữ liệu cho hai loại chứng từ:

- **US-12:** thông báo thu tiền của một hộ cho một khoản phải thu.
- **US-13:** biên nhận của một giao dịch thu tiền đã được ghi nhận.

Biên nhận hỗ trợ cả:

- Thu phí bắt buộc.
- Đóng góp tự nguyện.

Backend trả JSON. Frontend dựng mẫu xem trước và sử dụng chức năng in của trình duyệt.

**Trạng thái:** bản thiết kế đề xuất, cần đối chiếu schema, ma trận quyền và mẫu chứng từ trước khi triển khai.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-09 | Cung cấp khoản phải thu và căn cứ tính phí |
| US-10 | Cung cấp giao dịch đóng tiền bắt buộc |
| US-11 | Cung cấp giao dịch đóng góp tự nguyện |
| US-12 | Xem và in thông báo thu tiền |
| US-13 | Xem, in và in lại biên nhận |
| US-14 | Thể hiện đúng giao dịch đã hủy |
| NFR-002 | Kiểm tra xác thực và quyền tại backend |
| NFR-007 | Hiển thị tiếng Việt, tiền và thông báo rõ ràng |

## 3. Nguyên tắc chung

### 3.1. Chứng từ không tạo giao dịch

Các endpoint trong tài liệu sử dụng `GET` và không làm thay đổi dữ liệu nghiệp vụ.

Xem, tải lại hoặc in chứng từ không được:

- Tạo khoản phải thu mới.
- Tạo giao dịch thu tiền mới.
- Thay đổi số tiền đã thu.
- Hủy hoặc khôi phục giao dịch.
- Sinh lại mã giao dịch.

Không yêu cầu `Idempotency-Key` cho các API đọc này.

### 3.2. Không nhận số tiền từ frontend để dựng chứng từ

Frontend chỉ gửi ID đối tượng cần xem.

Backend tự truy vấn và xác định:

- Hộ liên quan.
- Khoản thu và kỳ/đợt.
- Số tiền.
- Người thu.
- Trạng thái thanh toán hoặc trạng thái hủy.

Không tin các trường số tiền, chủ hộ hoặc trạng thái do frontend tự truyền để tạo nội dung chính thức.

### 3.3. Phân biệt dữ liệu gốc và dữ liệu hiện tại

| Dữ liệu | Nguồn sử dụng |
|---|---|
| Diện tích tính khoản phải thu | Snapshot tại thời điểm lập khoản phải thu |
| Đơn giá tính khoản phải thu | Snapshot tại thời điểm lập khoản phải thu |
| Hạn đóng | Giá trị áp dụng đã lưu trên khoản phải thu |
| Số tiền một lần đóng | Giao dịch gốc |
| Ngày thu, người thu | Giao dịch gốc và tài khoản liên quan |
| Số đã thu/còn phải thu hiện tại | Các giao dịch còn hiệu lực tại thời điểm đọc |
| Trạng thái hủy | Bản ghi hủy giao dịch |
| Tên chủ hộ, tên khoản thu | Dữ liệu hiện tại nếu chưa có snapshot lịch sử |

Không dùng diện tích hiện tại của căn hộ để tính lại một khoản phải thu cũ.

Không mô tả tên hoặc số dư hiện tại như dữ liệu đã được lưu nguyên trạng tại thời điểm phát hành nếu database chưa hỗ trợ việc đó.

### 3.4. In lại và lưu trữ bản phát hành

Thiết kế này cho phép dựng lại chứng từ từ dữ liệu đang lưu, không lưu riêng mỗi lần phát hành thành một chứng từ bất biến.

Do đó:

- Mã giao dịch, số tiền giao dịch và thời điểm thu được giữ theo bản ghi gốc.
- Trạng thái hủy và số dư hiện tại có thể thay đổi giữa hai lần xem.
- Tên hiển thị có thể thay đổi nếu hồ sơ nguồn được sửa và chưa có snapshot.

Nếu nhóm yêu cầu in lại đúng hoàn toàn bản phát hành ban đầu, phải bổ sung thiết kế lưu snapshot hoặc phiên bản chứng từ riêng.

## 4. Quy ước dữ liệu và bảo mật

### 4.1. Định dạng

- Endpoint bắt đầu bằng `/api`.
- Response sử dụng JSON, tên trường `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Ngày dùng `YYYY-MM-DD`.
- Thời điểm dùng ISO 8601 có thông tin múi giờ.
- Tiền sử dụng đơn vị VND.
- Backend xử lý tiền bằng kiểu số chính xác.

Các ví dụ sử dụng múi giờ `Asia/Ho_Chi_Minh`.

`generatedAt` là thời điểm backend dựng phản hồi, không phải thời điểm thu tiền hoặc thời điểm máy in thực sự in.

### 4.2. Xác thực và phân quyền

Tất cả endpoint yêu cầu phiên đăng nhập hợp lệ.

Quyền đọc chứng từ được đề xuất như sau:

| Chứng từ | Có ít nhất một quyền |
|---|---|
| Thông báo thu tiền | `FEE_CONFIG`, `PAYMENT_RECORD`, `REPORT_VIEW` |
| Biên nhận | `PAYMENT_RECORD`, `REPORT_VIEW` |

Ma trận quyền cần được nhóm duyệt. Nếu hệ thống có giới hạn phạm vi dữ liệu theo người dùng, backend phải áp dụng giới hạn đó khi đọc chứng từ.

Ẩn nút in trên frontend không thay thế kiểm tra quyền tại backend.

### 4.3. Bộ nhớ đệm

Đề xuất phản hồi:

```http
Cache-Control: no-store
```

Mục đích là tránh dùng lại dữ liệu chứng từ cũ sau khi đăng xuất hoặc sau khi giao dịch đã thay đổi trạng thái.

Không dùng các API GET này để thực hiện thao tác thay đổi nghiệp vụ.

## 5. API thông báo thu tiền

### 5.1. Phương thức và đường dẫn

```http
GET /api/receivables/{receivableId}/notice
```

### 5.2. Phạm vi

Một thông báo tương ứng:

- Một hộ.
- Một khoản thu bắt buộc.
- Một kỳ thu.
- Một khoản phải thu đã được lập.

Thông báo nhiều khoản hoặc in hàng loạt chưa được thiết kế trong endpoint này.

Đóng góp tự nguyện không có khoản phải thu nên không sử dụng endpoint này để tạo thông báo công nợ.

### 5.3. Đầu vào

| Tham số | Vị trí | Quy tắc |
|---|---|---|
| `receivableId` | Path | ID khoản phải thu; lớn hơn `0` |

Không có request body.

### 5.4. Luồng xử lý

1. Kiểm tra xác thực và quyền.
2. Kiểm tra ID.
3. Tìm khoản phải thu.
4. Lấy thông tin hộ, khoản thu và kỳ thu.
5. Lấy snapshot diện tích, đơn giá và hạn đóng.
6. Tính tổng tiền các giao dịch còn hiệu lực.
7. Xác định số còn phải thu và trạng thái thanh toán.
8. Trả DTO thông báo.

Các trường tiền trong cùng response phải được đọc/tính nhất quán. Không trả số đã thu từ một thời điểm và số còn thiếu từ một thời điểm khác do thao tác đồng thời.

### 5.5. Phản hồi thành công

```http
200 OK
Content-Type: application/json
Cache-Control: no-store
```

```json
{
  "documentType": "PAYMENT_NOTICE",
  "generatedAt": "2026-12-09T15:30:00+07:00",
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

### 5.6. Ý nghĩa dữ liệu

| Trường | Ý nghĩa |
|---|---|
| `issuer` | Đơn vị hiển thị trên chứng từ, lấy từ cấu hình đã thống nhất |
| `receivableId` | Khoản phải thu được thông báo |
| `household` | Hộ liên quan |
| `calculation` | Căn cứ tính phí đã áp dụng |
| `amountDue` | Tổng số tiền phải thu |
| `paidAmount` | Tổng đã thu hợp lệ tại thời điểm đọc |
| `remainingAmount` | Số còn phải thu tại thời điểm đọc |
| `dueDate` | Hạn đóng đã lưu trên khoản phải thu |
| `paymentStatus` | Trạng thái thanh toán |
| `isOverdue` | Đã qua hạn và vẫn còn phải thu |
| `currency` | Đơn vị tiền |

Công thức:

```text
paidAmount = Tổng giao dịch hợp lệ, chưa bị hủy

remainingAmount = amountDue - paidAmount

isOverdue = Hôm nay > dueDate và remainingAmount > 0
```

Không ép chênh lệch âm về 0 để che dữ liệu thu vượt.

### 5.7. Trạng thái thanh toán

| Giá trị API | Điều kiện |
|---|---|
| `UNPAID` | Chưa có tiền thu hợp lệ |
| `PARTIALLY_PAID` | Đã thu lớn hơn 0 và nhỏ hơn phải thu |
| `PAID` | Đã thu bằng phải thu |
| `OVERPAID` | Đã thu lớn hơn phải thu, cần kiểm tra bất thường |

`OVERPAID` là trạng thái phát hiện dữ liệu bất thường, không phải cho phép thu vượt.

Nếu đã đóng đủ, API vẫn cho xem thông báo với số còn phải thu bằng 0; frontend thể hiện rõ “Đã đóng đủ”.

### 5.8. Cách tính khác

| Giá trị API | Giá trị DB | Dữ liệu |
|---|---|---|
| `AREA_BASED` | `THEO_DIEN_TICH` | Có diện tích và đơn giá áp dụng |
| `FIXED_PER_HOUSEHOLD` | `CO_DINH_MOI_HO` | Diện tích là `null`, số tiền theo mức áp dụng |

Frontend không mặc định mọi khoản đều có công thức diện tích nhân đơn giá.

## 6. API biên nhận thu tiền

### 6.1. Phương thức và đường dẫn

```http
GET /api/transactions/{transactionId}/receipt
```

### 6.2. Đầu vào

| Tham số | Vị trí | Quy tắc |
|---|---|---|
| `transactionId` | Path | ID giao dịch; lớn hơn `0` |

Không có request body.

Một biên nhận tương ứng một giao dịch đã lưu. Hai lần đóng tiền là hai giao dịch và có hai biên nhận tương ứng.

### 6.3. Luồng xử lý

1. Kiểm tra xác thực và quyền.
2. Kiểm tra ID.
3. Tìm giao dịch đã commit.
4. Lấy hộ, khoản thu, kỳ/đợt và người thu.
5. Xác định trạng thái hủy.
6. Nếu là thu bắt buộc, lấy khoản phải thu và số dư hiện tại.
7. Trả DTO biên nhận.

Mã dùng trên biên nhận là mã giao dịch đã có. Không sinh mã giao dịch mới khi xem hoặc in.

### 6.4. Biên nhận thu bắt buộc

```http
200 OK
```

```json
{
  "documentType": "PAYMENT_RECEIPT",
  "generatedAt": "2026-12-09T15:30:00+07:00",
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
    "balanceAsOf": "2026-12-09T15:30:00+07:00"
  },
  "cancellation": null
}
```

### 6.5. Phân biệt tiền giao dịch và số dư

- `amount`: số tiền của riêng lần đóng được in biên nhận.
- `receivableSummary`: tình hình khoản phải thu tại thời điểm dựng phản hồi.
- `balanceAsOf`: thời điểm số dư được xác định.

Ví dụ:

- Lần đầu đóng 300.000 đồng.
- Sau đó đóng tiếp 400.000 đồng.
- Khi xem lại biên nhận lần đầu, `amount` vẫn là 300.000 đồng.
- Tổng đã thu hiện tại có thể là 700.000 đồng.

Frontend phải ghi rõ “Tình hình thanh toán tại thời điểm tra cứu”, không ghi số dư này thành “Còn thiếu ngay sau lần đóng” nếu chưa có dữ liệu lịch sử chứng minh.

Nếu mẫu biên nhận không cần số dư hiện tại, có thể không hiển thị khối `receivableSummary`.

### 6.6. Biên nhận đóng góp tự nguyện

```json
{
  "documentType": "PAYMENT_RECEIPT",
  "generatedAt": "2026-12-09T15:30:00+07:00",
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
    "headOfHouseholdName": "Nguyễn Văn An"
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
  "currency": "VND",
  "paymentMethod": "CASH",
  "referenceCode": null,
  "collectedAt": "2026-12-09T14:00:00+07:00",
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

Với đóng góp tự nguyện:

- `receivableSummary = null`.
- Không hiển thị số còn nợ hoặc số còn phải đóng.
- Mỗi lần đóng góp có biên nhận theo giao dịch riêng.

### 6.7. Hình thức thu

| Giá trị API | Ý nghĩa |
|---|---|
| `CASH` | Tiền mặt |
| `BANK_TRANSFER` | Chuyển khoản |
| `OTHER` | Hình thức khác |

### 6.8. Giao dịch đã hủy

API vẫn cho phép người có quyền xem biên nhận, nhưng phải trả:

```json
{
  "transactionStatus": "CANCELLED",
  "cancellation": {
    "cancelledAt": "2026-12-09T16:00:00+07:00",
    "cancelledBy": {
      "id": 1,
      "username": "admin",
      "fullName": "Quản trị viên"
    },
    "reason": "Ghi nhận nhầm giao dịch."
  }
}
```

Các trường còn lại giữ theo cấu trúc biên nhận đầy đủ.

Frontend phải hiển thị rõ “GIAO DỊCH ĐÃ HỦY” trên cả bản xem và bản in. Không được thể hiện như một giao dịch còn hiệu lực.

Không đổi số tiền giao dịch gốc thành 0; trạng thái hủy giải thích vì sao giao dịch không được tính vào tổng thu hợp lệ.

## 7. Hướng dẫn frontend và in

### 7.1. Luồng xem và in

1. Người dùng chọn khoản phải thu hoặc giao dịch.
2. Frontend gọi endpoint tương ứng.
3. Hiển thị trạng thái đang tải.
4. Nhận JSON và dựng bản xem trước.
5. Cho phép in khi dữ liệu hợp lệ đã tải xong.
6. Gọi chức năng in của trình duyệt.

Không cần gọi API tạo giao dịch khi bấm in.

### 7.2. Nội dung thông báo thu tiền

Tối thiểu thể hiện:

- Đơn vị thông báo.
- Hộ, căn hộ và tên chủ hộ theo dữ liệu có sẵn.
- Khoản thu, kỳ thu.
- Căn cứ tính phí.
- Số phải thu, đã thu, còn phải thu.
- Hạn đóng.
- Thời điểm dựng thông báo.
- Trạng thái đã đóng đủ hoặc quá hạn nếu có.

### 7.3. Nội dung biên nhận

Tối thiểu thể hiện:

- Đơn vị thu.
- Mã giao dịch.
- Hộ liên quan.
- Khoản thu và kỳ/đợt.
- Số tiền của lần đóng.
- Hình thức thu.
- Ngày, thời điểm thu và người thu.
- Trạng thái hủy nếu có.
- Khu vực ký theo mẫu nhóm duyệt.

Không tự lấy tên chủ hộ làm tên người trực tiếp nộp tiền nếu hệ thống chưa thu thập thông tin người nộp.

Nếu cần in số tiền bằng chữ, phải thống nhất bộ chuyển đổi và kiểm tra khớp với `amount`, không dùng chuỗi viết sẵn trong giao diện.

### 7.4. Định dạng bản in

- Khổ A4, bố cục đọc được.
- Ẩn menu, nút thao tác và thông tin debug.
- Không cắt mất mã giao dịch, số tiền hoặc trạng thái hủy.
- Dữ liệu giả phải có nhãn “BẢN MẪU” trên bản in.
- Giữ nguyên trạng thái hủy khi in.
- Kiểm tra tên dài, tiếng Việt có dấu, số tiền lớn và ngắt trang.

### 7.5. Giới hạn của chức năng in trình duyệt

Việc gọi `window.print()` không chứng minh giấy đã được in thành công.

Không tự ghi “đã in thành công” hoặc cập nhật trạng thái phát hành chỉ vì hộp thoại in đã mở.

Nếu in lỗi hoặc người dùng hủy hộp thoại, giao dịch thu tiền đã lưu không bị thay đổi.

### 7.6. Dữ liệu thay đổi trong lúc đang xem

Thông tin phản ánh trạng thái tại `generatedAt` hoặc `balanceAsOf`.

Có thể tải lại trước khi in để lấy dữ liệu mới nhất. Tuy nhiên, giao dịch vẫn có thể bị hủy sau khi dữ liệu đã được tải.

Không cam kết bản giấy luôn phản ánh mọi thay đổi xảy ra sau thời điểm dựng chứng từ.

## 8. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | ID không đúng định dạng hoặc không hợp lệ |
| `401` | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên không hợp lệ |
| `403` | `FORBIDDEN` | Không có quyền xem chứng từ |
| `404` | `RECEIVABLE_NOT_FOUND` | Không tìm thấy khoản phải thu |
| `404` | `TRANSACTION_NOT_FOUND` | Không tìm thấy giao dịch |
| `500` | `DOCUMENT_DATA_INCONSISTENT` | Thiếu hoặc mâu thuẫn dữ liệu bắt buộc để dựng chứng từ |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Giao dịch đã hủy không phải lỗi `404`; trả nội dung với trạng thái `CANCELLED`.

Ví dụ:

```json
{
  "code": "RECEIVABLE_NOT_FOUND",
  "message": "Không tìm thấy khoản phải thu để lập thông báo.",
  "fieldErrors": {}
}
```

Khi thiếu dữ liệu quan trọng như số tiền hoặc quan hệ khoản thu, backend không tự điền 0 hay chuỗi giả để báo thành công.

Chi tiết kỹ thuật được ghi trong log phù hợp, không trả SQL hoặc stack trace cho người dùng.

## 9. Đối chiếu database

| Nội dung chứng từ | Nguồn dữ liệu |
|---|---|
| Khoản phải thu | `khoan_phai_thu` |
| Diện tích, đơn giá, hạn đóng áp dụng | Snapshot trong `khoan_phai_thu` |
| Số đã thu và còn thiếu | `v_tong_hop_khoan_phai_thu` hoặc truy vấn tương đương |
| Giao dịch gốc | `giao_dich_thu` |
| Trạng thái và lý do hủy | `huy_giao_dich`, `v_giao_dich_thu` |
| Hộ và căn hộ | `ho_gia_dinh`, `can_ho` |
| Chủ hộ hiện tại | Mô hình cư trú/chủ hộ sau khi nhóm chốt |
| Tên khoản thu và kỳ | `khoan_thu`, `ky_thu` |
| Người thu/người hủy | `users` theo FK đã tích hợp |
| Tên đơn vị | Cấu hình chung của ứng dụng |

Các lưu ý:

- Không cần tạo bảng chứng từ mới chỉ để phục vụ xem và in theo thiết kế hiện tại.
- Không cập nhật bộ đếm tiền khi gọi GET.
- Không dùng tên chủ hộ hiện tại như một snapshot lịch sử nếu chưa lưu snapshot.
- Không trả các thông tin nhạy cảm của tài khoản khi lấy thông tin người thu.
- Nhiều truy vấn trong một lần dựng chứng từ cần bảo đảm tính nhất quán dữ liệu.

## 10. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| DOC-01 | Xem thông báo khoản chưa đóng | Đã thu 0, còn đúng số phải thu |
| DOC-02 | Xem thông báo sau đóng một phần | Các số tiền khớp giao dịch hợp lệ |
| DOC-03 | Xem thông báo đã đóng đủ | Còn 0, trạng thái đã đóng đủ |
| DOC-04 | Đổi diện tích hiện tại của căn hộ | Thông báo khoản cũ vẫn dùng snapshot |
| DOC-05 | Qua hạn nhưng đã đóng đủ | Không báo còn nợ quá hạn |
| DOC-06 | Xem biên nhận thu bắt buộc | Đúng giao dịch, số tiền và người thu |
| DOC-07 | Xem biên nhận đóng góp tự nguyện | Không hiển thị công nợ |
| DOC-08 | Xem lại biên nhận sau lần đóng tiếp theo | Tiền giao dịch gốc giữ nguyên; số dư hiện tại được ghi rõ |
| DOC-09 | Xem/in giao dịch đã hủy | Thể hiện rõ đã hủy |
| DOC-10 | In nhiều lần | Không tạo khoản phải thu hoặc giao dịch mới |
| DOC-11 | Người dùng hủy hộp thoại in | Dữ liệu nghiệp vụ giữ nguyên |
| DOC-12 | ID không tồn tại | Trả `404` phù hợp |
| DOC-13 | Chưa đăng nhập hoặc thiếu quyền | Trả `401`/`403` theo cơ chế bảo mật |
| DOC-14 | Tên dài, tiền lớn, tiếng Việt | Hiển thị và in không mất nội dung |
| DOC-15 | Dữ liệu mẫu | Bản in có nhãn “BẢN MẪU” |
| DOC-16 | Dữ liệu tiền bất thường | Không che thu vượt hoặc tự điền dữ liệu giả |
| DOC-17 | Có thu/hủy trong lúc đọc chứng từ | Response nhất quán tại thời điểm đọc |
| DOC-18 | Gọi GET nhiều lần | Không thay đổi số dư hoặc mã giao dịch |

## 11. Nội dung cần nhóm xác nhận

1. Quyền xem và in từng loại chứng từ.
2. Tên đơn vị và mẫu trình bày chính thức.
3. Giữ số dư hiện tại trên biên nhận hay chỉ hiển thị thông tin giao dịch.
4. Có cần lưu snapshot tên chủ hộ, khoản thu và người thu tại thời điểm phát hành hay không.
5. Có cần bản phát hành bất biến hoặc số chứng từ riêng ngoài mã giao dịch hay không.
6. Trường thông tin người trực tiếp nộp tiền nếu cần.
7. Quy tắc tiền bằng chữ.
8. Có cần in nhiều khoản hoặc in hàng loạt trong phạm vi hiện tại hay không.
9. Cách hiển thị khi thiếu dữ liệu hồ sơ cũ.

Các nội dung chưa được duyệt không được tự coi là chức năng đã triển khai.

## 12. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/api/receivables/{receivableId}/notice` | Dữ liệu thông báo thu tiền |
| `GET` | `/api/transactions/{transactionId}/receipt` | Dữ liệu biên nhận của giao dịch |

Hai endpoint trả JSON để frontend dựng mẫu và in. Chưa thiết kế endpoint xuất PDF phía server hoặc gửi chứng từ qua email.

Tài liệu ghi nhận hợp đồng API đề xuất, chưa xác nhận các endpoint đã được triển khai hoặc kiểm thử hoàn tất.
