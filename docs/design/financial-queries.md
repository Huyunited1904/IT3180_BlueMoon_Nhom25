# Thiết kế API tra cứu dữ liệu tài chính

## 1. Mục đích và phạm vi

Tài liệu mô tả các API đọc dữ liệu phục vụ:

- Chọn khoản thu và kỳ/đợt trên biểu mẫu.
- Tra cứu khoản phải thu của hộ.
- Tra cứu lịch sử giao dịch.
- Lấy ID để mở thông báo thu tiền, biên nhận hoặc thực hiện nghiệp vụ liên quan.

Các endpoint trong tài liệu không tạo, sửa hoặc hủy dữ liệu.

**Trạng thái:** hợp đồng thiết kế phục vụ triển khai. Chưa xác nhận các endpoint đã được lập trình hoặc kiểm thử hoàn tất.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-08 | Khoản thu và kỳ/đợt |
| US-09 | Khoản phải thu |
| US-10 | Giao dịch thu bắt buộc |
| US-11 | Giao dịch đóng góp tự nguyện |
| US-12 | Lấy khoản phải thu để mở thông báo |
| US-13 | Lấy giao dịch để mở biên nhận |
| US-14 | Tra cứu giao dịch và trạng thái hủy |
| US-16 | Đối chiếu số liệu trong cùng phạm vi lọc |
| NFR-002 | Kiểm tra xác thực và quyền |
| NFR-007 | Nhãn hiển thị và thông báo rõ ràng |

API danh sách không thay thế API thống kê tổng hợp.

## 3. Quy ước chung

### 3.1. Giao thức và dữ liệu

- Sử dụng phương thức GET.
- Không có request body.
- Response là JSON, tên trường `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Ngày sử dụng `YYYY-MM-DD`.
- Thời điểm sử dụng ISO 8601 có múi giờ.
- Quy ước múi giờ: `Asia/Ho_Chi_Minh`.
- Tiền sử dụng VND và kiểu số chính xác.

Các API chỉ đọc, không cập nhật bộ đếm, trạng thái hoặc phát sinh giao dịch.

### 3.2. Phân trang

| Tham số | Mặc định | Quy tắc |
|---|---|---|
| `page` | `0` | Số nguyên không âm |
| `size` | `20` | Số nguyên từ 1 đến 100 |

Cấu trúc response:

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

- Không có kết quả trả `200 OK` với `items: []`.
- Trang vượt dữ liệu trả danh sách rỗng và tổng số đúng với bộ lọc.
- Không tải toàn bộ dữ liệu về frontend để tự phân trang.

### 3.3. Bộ lọc

- Các bộ lọc khác nhau kết hợp bằng AND.
- Bộ lọc không được truyền thì không áp dụng.
- Chuỗi từ khóa được trim đầu/cuối.
- Từ khóa rỗng được hiểu là không tìm theo từ khóa.
- Tìm từ khóa theo chuỗi con, không phân biệt hoa/thường.
- Quy tắc phân biệt dấu tiếng Việt phải thống nhất với cấu hình truy vấn chung.
- ID không tồn tại trong bộ lọc danh sách trả kết quả rỗng nếu tham số đúng định dạng.

Riêng endpoint có ID khoản thu trên đường dẫn phải kiểm tra khoản thu tồn tại và trả 404 nếu không có.

### 3.4. Quyền truy cập

Tất cả endpoint yêu cầu phiên đăng nhập hợp lệ.

| API | Có ít nhất một quyền |
|---|---|
| Danh sách khoản thu | `FEE_CONFIG`, `PAYMENT_RECORD`, `REPORT_VIEW` |
| Danh sách kỳ/đợt | `FEE_CONFIG`, `PAYMENT_RECORD`, `REPORT_VIEW` |
| Danh sách khoản phải thu | `FEE_CONFIG`, `PAYMENT_RECORD`, `REPORT_VIEW` |
| Danh sách giao dịch | `PAYMENT_RECORD`, `PAYMENT_CANCEL`, `REPORT_VIEW` |

ADMIN được truy cập thông qua các quyền đã gán.

Quyền đọc dữ liệu không đồng nghĩa quyền tạo, sửa hoặc hủy. Backend phải kiểm tra quyền riêng tại các endpoint thay đổi dữ liệu.

Nếu có giới hạn phạm vi dữ liệu theo người dùng, backend phải áp dụng giới hạn đó cùng bộ lọc.

### 3.5. Enum dùng chung

#### Loại khoản thu

| API | Database |
|---|---|
| `MANDATORY` | `BAT_BUOC` |
| `VOLUNTARY` | `TU_NGUYEN` |

#### Cách tính

| API | Database |
|---|---|
| `AREA_BASED` | `THEO_DIEN_TICH` |
| `FIXED_PER_HOUSEHOLD` | `CO_DINH_MOI_HO` |
| `ACTUAL_AMOUNT` | `THEO_SO_TIEN_THUC_TE` |

#### Trạng thái kỳ/đợt

| API | Database |
|---|---|
| `DRAFT` | `CHUAN_BI` |
| `OPEN` | `DANG_THU` |
| `CLOSED` | `DA_KET_THUC` |

#### Trạng thái giao dịch

| API | Ý nghĩa |
|---|---|
| `VALID` | Chưa bị hủy |
| `CANCELLED` | Đã bị hủy |

Backend thực hiện ánh xạ enum, frontend không cần sử dụng tên enum nội bộ của database.

## 4. API danh sách khoản thu

### 4.1. Endpoint

```http
GET /api/fees
```

### 4.2. Tham số

| Tham số | Kiểu | Bắt buộc | Ý nghĩa |
|---|---|---|---|
| `keyword` | Chuỗi | Không | Tìm theo mã hoặc tên khoản thu; tối đa 120 ký tự |
| `type` | Enum | Không | `MANDATORY` hoặc `VOLUNTARY` |
| `active` | Boolean | Không | `true` hoặc `false` |
| `page` | Số nguyên | Không | Theo quy ước phân trang |
| `size` | Số nguyên | Không | Theo quy ước phân trang |

Không truyền `active` thì lấy cả khoản đang và ngừng hoạt động theo quyền.

### 4.3. Ví dụ nạp dropdown đóng góp

```http
GET /api/fees?type=VOLUNTARY&active=true&page=0&size=20
```

### 4.4. Response

```json
{
  "items": [
    {
      "id": 12,
      "code": "KT-KH",
      "name": "Quỹ khuyến học",
      "type": "VOLUNTARY",
      "calculationMethod": "ACTUAL_AMOUNT",
      "active": true,
      "description": "Đóng góp tự nguyện theo đợt."
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### 4.5. Quy tắc

- Sắp xếp theo mã khoản thu tăng dần, sau đó ID tăng dần.
- Chỉ trả dữ liệu cần cho lựa chọn và danh sách.
- Khoản thu có nhiều kỳ vẫn chỉ xuất hiện một lần trong danh sách khoản thu.
- Không tự cộng giao dịch hoặc trả số công nợ trong API này.

## 5. API danh sách kỳ/đợt thuộc khoản thu

### 5.1. Endpoint

```http
GET /api/fees/{feeId}/periods
```

### 5.2. Tham số

| Tham số | Vị trí | Kiểu | Bắt buộc | Ý nghĩa |
|---|---|---|---|---|
| `feeId` | Path | Số nguyên | Có | Khoản thu phải tồn tại |
| `keyword` | Query | Chuỗi | Không | Tìm theo mã hoặc tên kỳ; tối đa 120 ký tự |
| `status` | Query | Enum | Không | `DRAFT`, `OPEN`, `CLOSED` |
| `page` | Query | Số nguyên | Không | Phân trang |
| `size` | Query | Số nguyên | Không | Phân trang |

### 5.3. Ví dụ

```http
GET /api/fees/12/periods?status=OPEN&page=0&size=20
```

### 5.4. Response đợt tự nguyện

```json
{
  "items": [
    {
      "id": 25,
      "feeId": 12,
      "code": "KH-2026",
      "name": "Đợt vận động quỹ khuyến học 2026",
      "startDate": "2026-12-01",
      "endDate": "2026-12-31",
      "dueDate": "2026-12-31",
      "unitPrice": null,
      "unit": null,
      "status": "OPEN"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### 5.5. Response kỳ bắt buộc

Một item minh họa:

```json
{
  "id": 26,
  "feeId": 13,
  "code": "2026-12",
  "name": "Phí quản lý tháng 12/2026",
  "startDate": "2026-12-01",
  "endDate": "2026-12-31",
  "dueDate": "2026-12-31",
  "unitPrice": 10000,
  "unit": "VND/m2",
  "status": "OPEN"
}
```

### 5.6. Quy tắc

- Chỉ trả kỳ thuộc `feeId` trên đường dẫn.
- Khoản thu không tồn tại trả `404 FEE_NOT_FOUND`.
- Khoản thu tồn tại nhưng không có kỳ phù hợp trả danh sách rỗng.
- Sắp xếp ngày bắt đầu giảm dần, sau đó ID giảm dần.
- `OPEN` là trạng thái đã lưu, không tự suy ra chỉ từ ngày hiện tại.
- Nếu cần tự chuyển trạng thái theo lịch, phải có thiết kế nghiệp vụ riêng.

`dueDate` của đợt tự nguyện không tạo nghĩa vụ phải đóng cho hộ.

## 6. API danh sách khoản phải thu

### 6.1. Endpoint

```http
GET /api/receivables
```

### 6.2. Mục đích

- Chọn khoản phải thu khi ghi nhận thu bắt buộc.
- Xem số phải thu, đã thu và còn thiếu.
- Mở thông báo thu tiền bằng ID khoản phải thu.

Chỉ có khoản thu bắt buộc trong danh sách này.

### 6.3. Tham số

| Tham số | Kiểu | Bắt buộc | Ý nghĩa |
|---|---|---|---|
| `householdId` | Số nguyên | Không | Theo hộ |
| `feeId` | Số nguyên | Không | Theo khoản thu |
| `periodId` | Số nguyên | Không | Theo kỳ |
| `paymentStatus` | Enum | Không | Trạng thái thanh toán |
| `outstandingOnly` | Boolean | Không | `true`: chỉ còn số tiền phải thu lớn hơn 0 |
| `overdueOnly` | Boolean | Không | `true`: chỉ khoản còn thiếu đã quá hạn |
| `page` | Số nguyên | Không | Phân trang |
| `size` | Số nguyên | Không | Phân trang |

Với hai cờ `outstandingOnly`, `overdueOnly`, giá trị `false` hoặc không truyền được hiểu là không áp dụng điều kiện đó.

### 6.4. Trạng thái thanh toán

| Giá trị | Điều kiện |
|---|---|
| `UNPAID` | Đã thu bằng 0 |
| `PARTIALLY_PAID` | Đã thu lớn hơn 0, nhỏ hơn phải thu |
| `PAID` | Đã thu bằng phải thu |
| `OVERPAID` | Đã thu lớn hơn phải thu, cần kiểm tra bất thường |

Không coi `OVERPAID` là cho phép thu vượt.

### 6.5. Ví dụ

```http
GET /api/receivables?householdId=101&periodId=26&outstandingOnly=true&page=0&size=20
```

### 6.6. Response

```json
{
  "items": [
    {
      "id": 201,
      "householdId": 101,
      "householdCode": "HO-001",
      "apartmentCode": "A1201",
      "headOfHouseholdName": "Nguyễn Văn An",
      "feeId": 13,
      "feeCode": "KT-QL",
      "feeName": "Phí quản lý chung cư",
      "periodId": 26,
      "periodCode": "2026-12",
      "periodName": "Phí quản lý tháng 12/2026",
      "calculationMethod": "AREA_BASED",
      "areaApplied": 70,
      "unitPriceApplied": 10000,
      "amountDue": 700000,
      "paidAmount": 300000,
      "remainingAmount": 400000,
      "dueDate": "2026-12-31",
      "paymentStatus": "PARTIALLY_PAID",
      "isOverdue": false,
      "currency": "VND"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### 6.7. Quy tắc dữ liệu

```text
paidAmount = Tổng giao dịch hợp lệ chưa bị hủy

remainingAmount = amountDue - paidAmount

isOverdue = Hôm nay > dueDate và remainingAmount > 0
```

- Diện tích, đơn giá và hạn đóng lấy từ snapshot khoản phải thu.
- Giao dịch đã hủy không cộng vào `paidAmount`.
- Không ép số còn thiếu âm về 0.
- Chủ hộ không có dữ liệu trả `null`, frontend hiển thị “—”.
- Sắp xếp hạn đóng tăng dần, sau đó ID tăng dần.
- Khoản phải thu cũ vẫn tra cứu được khi hộ, khoản thu hoặc kỳ đã ngừng hoạt động.
- Backend của API ghi thu phải kiểm tra lại điều kiện tại thời điểm lưu; danh sách không bảo đảm số dư vẫn giữ nguyên khi người dùng bấm thu.

### 6.8. Mở thông báo

Dùng `items[].id`:

```http
GET /api/receivables/{receivableId}/notice
```

Hợp đồng chứng từ được mô tả trong `api-documents.md`.

## 7. API danh sách giao dịch

### 7.1. Endpoint

```http
GET /api/transactions
```

### 7.2. Mục đích

- Xem giao dịch bắt buộc và tự nguyện.
- Xem trạng thái còn hiệu lực hoặc đã hủy.
- Lấy ID để mở biên nhận.
- Chọn giao dịch cho nghiệp vụ hủy nếu có quyền.

### 7.3. Tham số

| Tham số | Kiểu | Bắt buộc | Ý nghĩa |
|---|---|---|---|
| `keyword` | Chuỗi | Không | Tìm theo mã giao dịch; tối đa 40 ký tự |
| `householdId` | Số nguyên | Không | Theo hộ |
| `feeId` | Số nguyên | Không | Theo khoản thu |
| `periodId` | Số nguyên | Không | Theo kỳ/đợt |
| `receivableId` | Số nguyên | Không | Theo khoản phải thu bắt buộc |
| `feeType` | Enum | Không | `MANDATORY` hoặc `VOLUNTARY` |
| `status` | Enum | Không | `VALID` hoặc `CANCELLED` |
| `fromDate` | Ngày | Không | Ngày đầu khoảng thu |
| `toDate` | Ngày | Không | Ngày cuối khoảng thu |
| `page` | Số nguyên | Không | Phân trang |
| `size` | Số nguyên | Không | Phân trang |

Không truyền loại hoặc trạng thái thì lấy cả hai theo quyền.

Các bộ lọc mâu thuẫn nhưng đúng định dạng trả danh sách rỗng. Ví dụ `feeType=VOLUNTARY` đồng thời lọc một khoản phải thu bắt buộc.

### 7.4. Quy tắc lọc ngày

Lọc theo thời điểm thu `collectedAt`, không phải thời điểm hủy.

- `fromDate`, `toDate` sử dụng `YYYY-MM-DD`.
- Nếu có đủ hai ngày: `fromDate <= toDate`.
- Bao gồm toàn bộ hai ngày đầu và cuối theo múi giờ Việt Nam.
- Chỉ có một phía thì không giới hạn phía còn lại.

Khi chuyển thành điều kiện thời điểm, có thể sử dụng khoảng từ đầu ngày bắt đầu đến trước đầu ngày sau ngày kết thúc.

### 7.5. Ví dụ

```http
GET /api/transactions?feeType=MANDATORY&periodId=26&status=VALID&fromDate=2026-12-01&toDate=2026-12-31&page=0&size=20
```

### 7.6. Response

```json
{
  "items": [
    {
      "id": 1001,
      "transactionCode": "GD-000001",
      "receivableId": 201,
      "householdId": 101,
      "householdCode": "HO-001",
      "apartmentCode": "A1201",
      "feeId": 13,
      "feeName": "Phí quản lý chung cư",
      "feeType": "MANDATORY",
      "periodId": 26,
      "periodName": "Phí quản lý tháng 12/2026",
      "amount": 300000,
      "currency": "VND",
      "paymentMethod": "CASH",
      "referenceCode": null,
      "note": null,
      "collectedAt": "2026-12-10T09:00:00+07:00",
      "collectedBy": {
        "id": 3,
        "username": "thuphi01",
        "fullName": "Nguyễn Văn Bình"
      },
      "status": "VALID",
      "cancellation": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### 7.7. Giao dịch tự nguyện

- `feeType = VOLUNTARY`.
- `receivableId = null`.
- Các trường hộ, khoản, đợt và người thu vẫn được trả đầy đủ.
- Không trả số nợ của khoản tự nguyện.

API này là danh sách giao dịch dùng chung. API chuyên biệt trong `api-voluntary-contributions.md` tiếp tục phục vụ màn hình đóng góp với DTO đã quy định tại tài liệu đó.

### 7.8. Giao dịch đã hủy

Giữ số tiền gốc, trả `status = CANCELLED` và:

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

Đối tượng trên là giá trị của trường `cancellation`.

- Không đổi tiền giao dịch thành 0.
- Không ẩn lịch sử chỉ vì giao dịch đã hủy.
- Không cho nút hủy lần nữa trên giao diện.
- Backend vẫn phải kiểm tra trạng thái khi nhận yêu cầu hủy.

### 7.9. Sắp xếp và mở chứng từ

- Sắp xếp `collectedAt` giảm dần, sau đó ID giảm dần.
- Sử dụng `items[].id` để gọi:

```http
GET /api/transactions/{transactionId}/receipt
```

Không dùng `transactionCode` thay cho ID trên đường dẫn.

## 8. Phân biệt danh sách và thống kê

Các trường tổng số phân trang chỉ mô tả số bản ghi phù hợp:

- `totalElements`: số bản ghi.
- `totalPages`: số trang.

Chúng không phải tổng tiền.

Không cộng các item của một trang để kết luận tổng thu toàn bộ bộ lọc.

API thống kê US-16 cần hợp đồng riêng, sử dụng cùng nguyên tắc loại giao dịch đã hủy và tách đóng góp tự nguyện.

## 9. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Sai ID, enum, ngày, độ dài hoặc phân trang |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `FORBIDDEN` | Không có quyền đọc |
| `404` | `FEE_NOT_FOUND` | Khoản thu trên path của API kỳ/đợt không tồn tại |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Ví dụ:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Tham số tra cứu chưa hợp lệ.",
  "fieldErrors": {
    "toDate": "Ngày kết thúc không được trước ngày bắt đầu.",
    "size": "Số bản ghi mỗi trang phải từ 1 đến 100."
  }
}
```

Không có kết quả tìm kiếm không phải lỗi 404.

Không trả SQL, stack trace, password hash, mã phiên hoặc khóa idempotency trong danh sách.

## 10. Đối chiếu database

| Dữ liệu | Nguồn |
|---|---|
| Khoản thu | `khoan_thu` |
| Kỳ/đợt | `ky_thu` |
| Khoản phải thu, snapshot | `khoan_phai_thu` |
| Tổng thu/còn thiếu | `v_tong_hop_khoan_phai_thu` hoặc truy vấn tương đương |
| Giao dịch | `giao_dich_thu` |
| Trạng thái hủy | `huy_giao_dich`, `v_giao_dich_thu` |
| Mã hộ/căn hộ | `ho_gia_dinh`, `can_ho` |
| Chủ hộ | Mô hình chủ hộ đã được nhóm thống nhất |
| Người thu/người hủy | `users` theo FK đã tích hợp |

Tên hiện tại của các đối tượng có thể thay đổi khi hồ sơ nguồn được sửa. Các nhãn này không mặc nhiên là snapshot lịch sử.

Yêu cầu triển khai:

- Phân trang tại database.
- Tránh truy vấn lặp từng dòng chỉ để lấy tên hộ, khoản hoặc người thu.
- Đếm đúng bản ghi gốc khi JOIN, tránh nhân số dòng.
- Tính số dư từ dữ liệu nhất quán.
- Không cập nhật bộ đếm khi tra cứu.
- Đánh giá chỉ mục theo bộ lọc và truy vấn thực tế.

## 11. Hướng dẫn frontend

### 11.1. Dropdown phụ thuộc

1. Nạp khoản thu theo loại và trạng thái.
2. Khi chọn khoản thu, nạp kỳ/đợt thuộc khoản đó.
3. Khi đổi khoản thu, xóa lựa chọn kỳ cũ.
4. Có trạng thái loading, không có lựa chọn và lỗi tải.
5. Hỗ trợ tải thêm trang.
6. Trước khi gửi form, dùng ID của lựa chọn đã xác nhận.

### 11.2. Danh sách khoản phải thu

- Hiển thị mã hộ, căn hộ, tên khoản và kỳ.
- Hiển thị số phải thu, đã thu, còn thiếu và hạn đóng.
- Mở thông báo bằng `id`.
- Nút thu tiền chỉ hiện khi người dùng có quyền và có số còn thiếu.
- Điều kiện hiển thị nút không thay thế kiểm tra tại backend.

### 11.3. Danh sách giao dịch

- Hiển thị mã giao dịch, hộ, khoản, kỳ/đợt, tiền và người thu.
- Phân biệt giao dịch còn hiệu lực và đã hủy.
- Mở biên nhận bằng `id`.
- Chỉ hiện thao tác hủy khi có quyền và giao dịch chưa hủy.
- Sau thu/hủy thành công, tải lại danh sách và các số liệu liên quan.

### 11.4. Dữ liệu thay đổi

Danh sách phản ánh trạng thái tại thời điểm truy vấn, không bảo đảm số dư hoặc trạng thái giữ nguyên đến lúc người dùng thao tác.

Khi backend báo dữ liệu đã thay đổi, frontend tải lại và hướng dẫn người dùng kiểm tra, không tự bỏ qua lỗi.

## 12. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| FIN-Q01 | Lọc khoản VOLUNTARY đang hoạt động | Chỉ trả đúng loại và trạng thái |
| FIN-Q02 | Tìm khoản theo mã/tên | Kết quả đúng quy tắc từ khóa |
| FIN-Q03 | Lấy đợt OPEN của khoản | Không lẫn đợt khoản khác |
| FIN-Q04 | Khoản trên path không tồn tại | Trả 404 |
| FIN-Q05 | Khoản có nhưng không có đợt phù hợp | Trả danh sách rỗng |
| FIN-Q06 | Người thu tiền nạp dropdown | Không cần quyền sửa cấu hình |
| FIN-Q07 | Khoản phải thu đóng một phần | Số tiền và trạng thái chính xác |
| FIN-Q08 | Giao dịch bị hủy | Không cộng vào số đã thu |
| FIN-Q09 | Đổi diện tích hiện tại | Khoản cũ vẫn hiển thị snapshot |
| FIN-Q10 | Lọc outstandingOnly | Chỉ trả số còn phải thu lớn hơn 0 |
| FIN-Q11 | Lọc overdueOnly | Chỉ trả khoản quá hạn còn thiếu |
| FIN-Q12 | Chủ hộ không có dữ liệu | Trả null, giao diện hiển thị phù hợp |
| FIN-Q13 | Lọc giao dịch bắt buộc/tự nguyện | Đúng loại, không lẫn |
| FIN-Q14 | Giao dịch tự nguyện | receivableId là null |
| FIN-Q15 | Giao dịch đã hủy | Giữ tiền gốc, có thông tin hủy |
| FIN-Q16 | Lọc ngày đầu/cuối | Bao gồm toàn bộ hai ngày theo múi giờ |
| FIN-Q17 | Phân trang | Đúng tổng số, thứ tự ổn định trên dữ liệu không đổi |
| FIN-Q18 | Không có kết quả | Trả 200 và items rỗng |
| FIN-Q19 | Sai enum/ngày/page/size | Trả 400 |
| FIN-Q20 | Chưa đăng nhập/thiếu quyền | Bị từ chối |
| FIN-Q21 | Hộ hoặc đợt ngừng hoạt động | Lịch sử vẫn tra cứu theo quyền |
| FIN-Q22 | Mở chứng từ từ item | ID trỏ đúng khoản phải thu/giao dịch |
| FIN-Q23 | JOIN nhiều giao dịch | Không nhân trùng khoản phải thu hoặc tổng số |
| FIN-Q24 | Gọi GET nhiều lần | Không phát sinh thay đổi nghiệp vụ |

## 13. Yêu cầu đồng bộ tài liệu

- `api-voluntary-contributions.md`: sử dụng hai API khoản thu và kỳ/đợt cho dropdown.
- `api-documents.md`: sử dụng ID từ danh sách khoản phải thu/giao dịch.
- `api-search.md`: bổ sung bộ lọc hộ đang hoạt động để phục vụ form tạo giao dịch.
- Các API ghi thu và hủy dùng chung ID, enum và quy tắc quyền.
- API thống kê cần thống nhất cách lọc và tính tiền với các danh sách này.
- Frontend không tự chuyển các enum API sang tên cột database.

## 14. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/api/fees` | Danh sách khoản thu |
| `GET` | `/api/fees/{feeId}/periods` | Danh sách kỳ/đợt |
| `GET` | `/api/receivables` | Danh sách khoản phải thu |
| `GET` | `/api/transactions` | Danh sách giao dịch |

Tài liệu này chỉ thiết kế API đọc. Không thay thế hợp đồng tạo/sửa khoản thu, lập khoản phải thu, ghi nhận thu bắt buộc, hủy giao dịch hoặc thống kê.
