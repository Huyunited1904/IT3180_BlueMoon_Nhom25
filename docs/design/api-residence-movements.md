# Thiết kế API quản lý chuyển đến và chuyển đi

## 1. Mục đích và phạm vi

Tài liệu mô tả API ghi nhận biến động cư trú thuộc **US-06**, bao gồm:

- Ghi nhận cư dân chuyển đến một hộ gia đình.
- Ghi nhận cư dân chuyển khỏi hộ gia đình hiện tại.
- Cập nhật liên kết cư trú và bảo toàn lịch sử.
- Ghi nhật ký người thao tác, thời điểm và nội dung thay đổi.

Tài liệu không triển khai nghiệp vụ đăng ký tạm trú/tạm vắng của US-07, nhưng quy định kiểm tra xung đột tạm vắng khi chuyển đi.

**Trạng thái:** Đã thống nhất quy tắc triển khai v1.0. Tài liệu không đồng nghĩa chức năng đã được triển khai hoặc kiểm thử hoàn tất.

## 2. Căn cứ yêu cầu

| Mã yêu cầu | Nội dung áp dụng |
|---|---|
| US-06 | Ghi nhận chuyển đến, chuyển đi theo ngày hiệu lực |
| US-04 | Hộ gia đình liên quan phải tồn tại |
| US-05 | Hồ sơ cư dân liên quan phải tồn tại |
| US-07 | Kiểm tra đăng ký tạm vắng gắn với hộ nguồn |
| US-15 | Tra cứu lịch sử biến động cư trú |
| NFR-002 | Xác thực và phân quyền tại backend |
| NFR-005 | Ghi nhật ký người thao tác và nội dung thay đổi |
| NFR-007 | Thông báo lỗi tiếng Việt rõ ràng |

## 3. Quy ước chung

### 3.1. Xác thực và phân quyền

Các endpoint yêu cầu:

- Có phiên đăng nhập hợp lệ.
- Có quyền `RESIDENT_CHANGE_WRITE`.
- Gửi cookie phiên và header `X-XSRF-TOKEN` theo thiết kế xác thực chung.

Backend kiểm tra xác thực, quyền và CSRF trước khi xử lý nghiệp vụ.

Người ghi nhận được lấy từ tài khoản đang đăng nhập, không nhận từ request body.

### 3.2. Định dạng dữ liệu

- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- Ngày hiệu lực sử dụng `YYYY-MM-DD`.
- Các ID là số nguyên lớn hơn `0`.
- `note` không bắt buộc, tối đa 255 ký tự.
- Chuỗi ghi chú được loại bỏ khoảng trắng đầu/cuối; nếu rỗng thì lưu `null`.
- Ngày hiệu lực là ngày nghiệp vụ, khác với thời điểm hệ thống ghi nhận thao tác.

Ví dụ:

| Thông tin | Giá trị |
|---|---|
| Ngày cư dân thực tế chuyển đi | `2026-12-10` |
| Thời điểm nhập thao tác | `2026-12-12T09:30:00+07:00` |

### 3.3. Quy tắc ngày hiệu lực

Áp dụng cho v1.0:

- Không nhận ngày hiệu lực trong tương lai.
- Ngày hiện tại được xác định theo múi giờ `Asia/Ho_Chi_Minh`.
- Cho phép nhập bổ sung ngày quá khứ nếu không làm sai thứ tự lịch sử và không tạo khoảng cư trú chồng lấn.
- Biến động mới không được có ngày hiệu lực trước biến động cư trú gần nhất của cư dân.
- Không cho phép sửa ngược hoặc hủy lịch sử bằng hai endpoint này.

**Trong cùng một lượt cư trú:**

```text
ngay_chuyen_di > ngay_chuyen_den
```

Không cho phép chuyển đến và chuyển đi cùng ngày trong cùng một lượt cư trú.

**Khi chuyển giữa hai hộ:**

Cho phép ngày chuyển khỏi hộ A bằng ngày chuyển đến hộ B, với điều kiện lượt cư trú ở A đã bắt đầu trước ngày đó.

Ví dụ hợp lệ:

```text
Chuyển đến hộ A: 2026-12-01
Chuyển khỏi hộ A: 2026-12-10
Chuyển đến hộ B: 2026-12-10
```

Khoảng cư trú được hiểu là:

```text
[ngay_chuyen_den, ngay_chuyen_di)
```

Ngày chuyển đi không còn thuộc khoảng cư trú của hộ cũ. Vì vậy, chuyển khỏi hộ A và đến hộ B cùng ngày không tạo chồng lấn.

Request thành công cập nhật ngay liên kết cư trú hiện tại.

## 4. Mô hình xử lý và lưu dữ liệu

### 4.1. Phân biệt hồ sơ và biến động

| Thao tác | Mục đích |
|---|---|
| Thêm hồ sơ cư dân — US-05 | Tạo thông tin nhân thân; có thể chưa có hộ cư trú chính |
| Chuyển đến — US-06 | Tạo lượt cư trú cho hồ sơ cư dân đã tồn tại |
| Chuyển đi — US-06 | Kết thúc lượt cư trú hiện tại |
| Tra cứu lịch sử — US-15 | Đọc các biến động đã ghi nhận |

API chuyển đến không tự tạo hồ sơ cư dân mới.

Nếu thao tác US-05 đã tạo liên kết cư trú ban đầu, không gọi thêm API chuyển đến cho cùng liên kết đó.

### 4.2. Quy tắc liên kết cư trú

- Mỗi cư dân có tối đa một hộ cư trú hiện tại.
- Chuyển đến chỉ hợp lệ khi cư dân chưa có hộ cư trú hiện tại.
- Chuyển đi chỉ hợp lệ khi cư dân đang thuộc hộ được chỉ định.
- Chuyển đi không xóa hồ sơ cư dân.
- Lịch sử cư trú cũ phải được giữ lại.
- Chuyển giữa hai hộ được thực hiện bằng hai request độc lập: chuyển khỏi hộ cũ, sau đó chuyển đến hộ mới.
- Nếu request chuyển đi thành công nhưng chuyển đến thất bại, cư dân tạm thời không có hộ cư trú chính. Không tự rollback request chuyển đi đã hoàn tất.

### 4.3. Ánh xạ với database

Sử dụng bảng `lich_su_cu_tru` hiện tại, không tạo thêm bảng sự kiện riêng.

| Thao tác | Cách lưu |
|---|---|
| Chuyển đến | Thêm một bản ghi lượt cư trú, ngày chuyển đi để `null` |
| Chuyển đi | Cập nhật ngày chuyển đi và lý do trên lượt cư trú đang mở |
| Ghi chú chuyển đến | Lưu trong `audit_logs.details_json` |
| Ghi chú chuyển đi | Lưu vào `ly_do_chuyen_di` và ghi audit |
| Người/thời điểm chuyển đến | Các cột người ghi nhận, thời điểm tạo của lượt cư trú và audit |
| Người/thời điểm thao tác chuyển đi | Ghi trong audit |

Không ghi đè người ghi nhận hoặc thời điểm tạo của lượt cư trú bằng thông tin thao tác chuyển đi.

Một bản ghi lượt cư trú có thể cung cấp hai sự kiện lịch sử: `MOVE_IN` và `MOVE_OUT`.

## 5. API ghi nhận chuyển đến

### 5.1. Phương thức và đường dẫn

```http
POST /api/residents/{residentId}/move-ins
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

### 5.2. Tham số đường dẫn

| Tham số | Kiểu dữ liệu | Quy tắc |
|---|---|---|
| `residentId` | Số nguyên | ID cư dân đã tồn tại; lớn hơn `0` |

### 5.3. Dữ liệu đầu vào

```json
{
  "householdId": 101,
  "effectiveDate": "2026-12-10",
  "relationshipToHead": "CON",
  "note": "Chuyển đến sinh sống cùng gia đình."
}
```

| Trường | Kiểu dữ liệu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `householdId` | Số nguyên | Có | Hộ đích phải tồn tại |
| `effectiveDate` | Ngày | Có | Tuân thủ mục 3.3 |
| `relationshipToHead` | Enum | Có | Thuộc danh mục bên dưới |
| `note` | Chuỗi | Không | Tối đa 255 ký tự |

Danh mục `relationshipToHead` thống nhất với API cư dân:

```text
CHU_HO
VO_CHONG
CON
CHA_ME
ANH_CHI_EM
KHAC
```

### 5.4. Quy tắc xử lý

1. Kiểm tra phiên đăng nhập, quyền thao tác và CSRF.
2. Kiểm tra dữ liệu đầu vào.
3. Kiểm tra cư dân và hộ đích tồn tại.
4. Kiểm tra cư dân chưa có hộ cư trú hiện tại.
5. Kiểm tra ngày hiệu lực theo mục 3.3.
6. Kiểm tra quan hệ với chủ hộ.
7. Thêm lượt cư trú vào `lich_su_cu_tru`, lưu người ghi nhận từ tài khoản đăng nhập.
8. Ghi audit, bao gồm ghi chú chuyển đến nếu có.
9. Commit transaction và trả kết quả.

Nếu cư dân đang thuộc một hộ, từ chối request; không tự chuyển khỏi hộ cũ.

Nếu `relationshipToHead = CHU_HO`, hộ không được có chủ hộ hiện tại khác. Không tự thay thế chủ hộ đang có.

`note` chuyển đến chỉ lưu trong audit và trả lại ở response tạo thành công; không thêm cột vào bảng cư trú.

### 5.5. Phản hồi thành công

```http
201 Created
```

```json
{
  "eventId": 9001,
  "eventType": "MOVE_IN",
  "residentId": 501,
  "householdId": 101,
  "effectiveDate": "2026-12-10",
  "relationshipToHead": "CON",
  "note": "Chuyển đến sinh sống cùng gia đình."
}
```

Quy định:

- `eventId` là ID lượt cư trú vừa tạo.
- Sử dụng cặp `eventType` và `eventId` để phân biệt sự kiện.
- `note` trả `null` nếu không có ghi chú.
- Không mặc định bổ sung ghi chú từ audit vào DTO lịch sử US-15.

### 5.6. Các lỗi chính

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai định dạng, enum không hợp lệ, ghi chú quá dài hoặc ngày tương lai |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ đích không tồn tại |
| `404` | `RESIDENT_NOT_FOUND` | Cư dân không tồn tại |
| `409` | `RESIDENT_ALREADY_ASSIGNED` | Cư dân đã có hộ hiện tại |
| `409` | `RESIDENCE_DATE_CONFLICT` | Ngày hiệu lực sai thứ tự hoặc gây chồng lấn |
| `409` | `HOUSEHOLD_HEAD_CONFLICT` | Hộ đã có chủ hộ hiện tại khác |

Ví dụ:

```json
{
  "code": "RESIDENT_ALREADY_ASSIGNED",
  "message": "Cư dân đang thuộc một hộ gia đình. Vui lòng ghi nhận chuyển đi trước khi chuyển đến hộ mới.",
  "fieldErrors": {}
}
```

## 6. API ghi nhận chuyển đi

### 6.1. Phương thức và đường dẫn

```http
POST /api/residents/{residentId}/move-outs
Content-Type: application/json
X-XSRF-TOKEN: <csrf-token>
```

`residentId` là ID cư dân đã tồn tại, lớn hơn `0`.

### 6.2. Dữ liệu đầu vào

```json
{
  "householdId": 101,
  "effectiveDate": "2026-12-10",
  "note": "Chuyển khỏi hộ gia đình."
}
```

| Trường | Kiểu dữ liệu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `householdId` | Số nguyên | Có | Phải khớp hộ hiện tại của cư dân |
| `effectiveDate` | Ngày | Có | Tuân thủ mục 3.3 |
| `note` | Chuỗi | Không | Tối đa 255 ký tự; lưu vào `ly_do_chuyen_di` |

`householdId` giúp phát hiện trường hợp dữ liệu hộ đã thay đổi sau khi người dùng mở giao diện.

### 6.3. Quy tắc xử lý

1. Kiểm tra phiên đăng nhập, quyền thao tác và CSRF.
2. Kiểm tra dữ liệu đầu vào.
3. Kiểm tra cư dân tồn tại.
4. Kiểm tra cư dân có lượt cư trú đang mở.
5. Đối chiếu `householdId` với hộ hiện tại.
6. Kiểm tra ngày hiệu lực theo mục 3.3.
7. Kiểm tra điều kiện chủ hộ theo mục 6.4.
8. Kiểm tra đăng ký tạm vắng theo mục 6.5.
9. Cập nhật ngày chuyển đi và lý do trên lượt cư trú hiện tại.
10. Ghi audit với người thao tác, thời điểm ghi nhận và nội dung chuyển đi.
11. Commit transaction và trả kết quả.

Sau khi chuyển đi:

- Hồ sơ cư dân vẫn tồn tại.
- Cư dân không còn trong danh sách thành viên hiện tại của hộ.
- Hộ nguồn và lịch sử cư trú được giữ lại.
- Không xóa hoặc thay đổi khoản phải thu, giao dịch thu tiền đã ghi nhận.

### 6.4. Chủ hộ chuyển đi

Nếu cư dân đang có quan hệ `CHU_HO` trong lượt cư trú hiện tại, từ chối:

```http
409 Conflict
```

```json
{
  "code": "HOUSEHOLD_HEAD_CHANGE_REQUIRED",
  "message": "Cần xử lý thông tin chủ hộ trước khi ghi nhận chuyển đi.",
  "fieldErrors": {}
}
```

Quy tắc áp dụng kể cả hộ chỉ còn một người.

API chuyển đi không:

- Tự chọn chủ hộ thay thế.
- Tự đổi quan hệ với chủ hộ.
- Tự ngừng hoạt động hộ.

Trường hợp chủ hộ cuối cùng rời hộ chưa được giải quyết bằng endpoint này trong v1.0.

### 6.5. Xung đột với đăng ký tạm vắng

Kiểm tra các đăng ký `TAM_VANG` của cùng cư dân, gắn với hộ nguồn.

Từ chối chuyển đi nếu tồn tại đăng ký có:

```text
ngay_ket_thuc IS NULL
hoặc ngay_ket_thuc >= effectiveDate
```

Điều kiện này bao gồm:

- Đăng ký tạm vắng còn hiệu lực tại ngày chuyển đi.
- Đăng ký bắt đầu sau ngày chuyển đi.
- Đăng ký có ngày kết thúc đúng ngày chuyển đi.

Ngày kết thúc tạm vắng được tính bao gồm ngày đó, khác với ngày chuyển đi của lượt cư trú.

Trả lỗi:

```json
{
  "code": "TEMPORARY_ABSENCE_CONFLICT",
  "message": "Cư dân còn đăng ký tạm vắng gắn với hộ này. Vui lòng xử lý đăng ký trước khi chuyển đi.",
  "fieldErrors": {}
}
```

HTTP status: `409 Conflict`.

API chuyển đi không tự đóng hoặc sửa đăng ký tạm vắng.

Đăng ký đã kết thúc trước ngày chuyển đi không gây xung đột theo quy tắc này.

### 6.6. Phản hồi thành công

```http
201 Created
```

```json
{
  "eventId": 9001,
  "eventType": "MOVE_OUT",
  "residentId": 501,
  "householdId": 101,
  "effectiveDate": "2026-12-10",
  "note": "Chuyển khỏi hộ gia đình."
}
```

Quy định:

- `eventId` là ID lượt cư trú vừa được kết thúc.
- `householdId` là hộ nguồn, không phải hộ hiện tại sau chuyển đi.
- `note` trả `null` nếu không có ghi chú.
- Cùng một lượt cư trú có thể có `MOVE_IN` và `MOVE_OUT` dùng chung `eventId`; phân biệt bằng `eventType`.

### 6.7. Các lỗi chính

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai định dạng, ghi chú quá dài hoặc ngày tương lai |
| `404` | `RESIDENT_NOT_FOUND` | Cư dân không tồn tại |
| `409` | `RESIDENT_NOT_ASSIGNED` | Cư dân không có hộ hiện tại |
| `409` | `HOUSEHOLD_ASSIGNMENT_CHANGED` | Hộ gửi lên không khớp hộ hiện tại |
| `409` | `RESIDENCE_DATE_CONFLICT` | Ngày chuyển đi không lớn hơn ngày chuyển đến hoặc mâu thuẫn lịch sử |
| `409` | `HOUSEHOLD_HEAD_CHANGE_REQUIRED` | Cư dân đang là chủ hộ |
| `409` | `TEMPORARY_ABSENCE_CONFLICT` | Còn đăng ký tạm vắng xung đột |

Ví dụ:

```json
{
  "code": "HOUSEHOLD_ASSIGNMENT_CHANGED",
  "message": "Thông tin hộ hiện tại của cư dân đã thay đổi. Vui lòng tải lại hồ sơ trước khi tiếp tục.",
  "fieldErrors": {}
}
```

## 7. Transaction và kiểm soát đồng thời

### 7.1. Phạm vi transaction

Mỗi request thực hiện các thay đổi sau trong cùng transaction:

- Thêm hoặc cập nhật lượt cư trú.
- Cập nhật các dữ liệu liên quan nếu có theo quy tắc đã quy định.
- Ghi audit.

Nếu một bước thất bại, rollback toàn bộ request.

Không được để xảy ra:

- Đã thay đổi cư trú nhưng thiếu audit bắt buộc.
- Có lịch sử chuyển đi nhưng liên kết cư trú hiện tại chưa kết thúc.
- Một cư dân có hai lượt cư trú hiện tại.

Hai request chuyển khỏi hộ cũ và chuyển đến hộ mới là hai transaction độc lập.

### 7.2. Request đồng thời

Việc đọc và kiểm tra trạng thái cư trú phải được bảo vệ bằng cơ chế kiểm soát đồng thời phù hợp, ví dụ khóa bản ghi liên quan trong transaction.

Các thao tác có thể làm thay đổi cùng một điều kiện nghiệp vụ phải phối hợp cùng cách khóa, bao gồm:

- Thay đổi cư trú của cùng cư dân.
- Gán chủ hộ cho cùng hộ.
- Đăng ký tạm vắng và chuyển đi của cùng cư dân.

Ràng buộc và trigger database là lớp bảo vệ bổ sung, không thay thế toàn bộ kiểm tra nghiệp vụ tại Service.

Ví dụ hai request chuyển đến cùng một cư dân:

- Chỉ một request được tạo liên kết hiện tại hợp lệ.
- Request còn lại kiểm tra lại trạng thái và trả lỗi xung đột.
- Không tạo hai liên kết cư trú hiện tại.

Các endpoint không mặc định có tính idempotent.

Nếu mất kết nối sau khi gửi request, frontend cần tải lại hồ sơ và lịch sử để xác định thao tác trước đã thành công hay chưa trước khi gửi lại.

### 7.3. Nhật ký và lịch sử US-15

Audit ghi người thao tác, thời điểm hệ thống ghi nhận, đối tượng và nội dung thay đổi theo thiết kế audit chung.

Phân biệt:

| Thông tin | Nguồn |
|---|---|
| Ngày hiệu lực chuyển đến/chuyển đi | Ngày nghiệp vụ trên lượt cư trú |
| Người ghi nhận và thời điểm tạo lượt cư trú | `nguoi_ghi_nhan_id`, `tao_luc` |
| Người và thời điểm thao tác chuyển đi | Audit của thao tác chuyển đi |
| Ghi chú chuyển đến | Audit của thao tác chuyển đến |
| Lý do chuyển đi | `ly_do_chuyen_di` và audit |

Không diễn giải `nguoi_ghi_nhan_id` hoặc `tao_luc` thành người/thời điểm ghi nhận chuyển đi.

API lịch sử US-15 trả đúng DTO tại mục 7.7 của `api-search.md`. Trong v1.0, chưa bổ sung trường người/thời điểm chuyển đi hoặc ghi chú chuyển đến từ audit vào DTO này.

## 8. Lỗi dùng chung

| HTTP | Mã lỗi | Ý nghĩa |
|---|---|---|
| `401` | `UNAUTHENTICATED` | Phiên đăng nhập không hợp lệ |
| `403` | `FORBIDDEN` | Không có quyền `RESIDENT_CHANGE_WRITE` |
| `403` | `CSRF_INVALID` | Kiểm tra CSRF thất bại |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Cấu trúc phản hồi:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Dữ liệu ghi nhận biến động chưa hợp lệ.",
  "fieldErrors": {
    "effectiveDate": "Ngày hiệu lực không được ở tương lai."
  }
}
```

Backend không trả stack trace, SQL hoặc thông tin cấu hình nội bộ.

## 9. Tình huống kiểm thử

Các ca nghiệp vụ dưới đây giả định người dùng đã đăng nhập, có quyền và gửi CSRF hợp lệ, trừ khi ca kiểm thử quy định khác.

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| MOVE-01 | Chuyển đến hợp lệ | `201`; tạo lượt cư trú và audit |
| MOVE-02 | Chuyển đi hợp lệ | `201`; kết thúc lượt cư trú và ghi audit |
| MOVE-03 | Cư dân không tồn tại | `404 RESIDENT_NOT_FOUND` |
| MOVE-04 | Hộ đích không tồn tại | `400 INVALID_HOUSEHOLD_REFERENCE` |
| MOVE-05 | Chuyển đến khi đã có hộ hiện tại | `409 RESIDENT_ALREADY_ASSIGNED` |
| MOVE-06 | Chuyển đi khi không có hộ hiện tại | `409 RESIDENT_NOT_ASSIGNED` |
| MOVE-07 | Hộ nguồn không khớp | `409 HOUSEHOLD_ASSIGNMENT_CHANGED` |
| MOVE-08 | Ngày sai định dạng hoặc ở tương lai | `400 VALIDATION_ERROR` |
| MOVE-09 | Ngày trước biến động gần nhất hoặc gây chồng lấn | `409 RESIDENCE_DATE_CONFLICT` |
| MOVE-10 | Chuyển đi cùng ngày chuyển đến của cùng lượt cư trú | `409 RESIDENCE_DATE_CONFLICT` |
| MOVE-11 | Chủ hộ chuyển đi, kể cả hộ chỉ có một người | `409 HOUSEHOLD_HEAD_CHANGE_REQUIRED` |
| MOVE-12 | Hai request chuyển đến cùng cư dân đồng thời | Chỉ một request thành công; không tạo hai liên kết hiện tại |
| MOVE-13 | Lỗi khi lưu cư trú hoặc audit | Rollback toàn bộ request |
| MOVE-14 | Tra cứu sau chuyển đi | Giữ hồ sơ và lịch sử; không còn là thành viên hiện tại |
| MOVE-15 | Kiểm tra dữ liệu tài chính sau biến động | Khoản phải thu và giao dịch cũ giữ nguyên |
| MOVE-16 | Chưa đăng nhập hoặc thiếu quyền | `401` hoặc `403` theo thiết kế bảo mật |
| MOVE-17 | CSRF không hợp lệ | `403 CSRF_INVALID`; không thay đổi dữ liệu |
| MOVE-18 | Rời A rồi đến B cùng ngày; lượt ở A bắt đầu trước đó | Hai thao tác hợp lệ nếu đáp ứng các điều kiện còn lại |
| MOVE-19 | Chuyển đến với `CHU_HO` khi hộ đã có chủ hộ | `409 HOUSEHOLD_HEAD_CONFLICT` |
| MOVE-20 | Tạm vắng hộ cũ không có ngày kết thúc hoặc kết thúc sau ngày chuyển đi | `409 TEMPORARY_ABSENCE_CONFLICT` |
| MOVE-21 | Tạm vắng hộ cũ kết thúc đúng ngày chuyển đi | `409 TEMPORARY_ABSENCE_CONFLICT` |
| MOVE-22 | Đăng ký tạm vắng hộ cũ bắt đầu sau ngày chuyển đi | `409 TEMPORARY_ABSENCE_CONFLICT` |
| MOVE-23 | Tạm vắng hộ cũ kết thúc trước ngày chuyển đi | Không bị chặn bởi điều kiện tạm vắng |
| MOVE-24 | `note` vượt 255 ký tự hoặc quan hệ không thuộc enum | `400 VALIDATION_ERROR` |
| MOVE-25 | Chuyển đến có ghi chú | Ghi chú có trong audit và response `201` |
| MOVE-26 | Ghi nhận chuyển đi | Không ghi đè người ghi nhận hoặc thời điểm tạo lượt cư trú |

## 10. Các quyết định đã thống nhất cho v1.0

| Nội dung | Quyết định |
|---|---|
| Số hộ hiện tại của một cư dân | Tối đa một hộ |
| Sau khi chuyển đi | Được phép chưa có hộ cư trú chính |
| Ngày hiệu lực tương lai | Không hỗ trợ |
| Ghi nhận quá khứ | Cho phép nếu đúng thứ tự và không chồng lấn |
| Ngày chuyển đi trong cùng lượt cư trú | Phải lớn hơn ngày chuyển đến |
| Rời A và đến B cùng ngày | Cho phép nếu lượt ở A bắt đầu trước đó |
| Chuyển giữa hai hộ | Hai request độc lập, chuyển đi trước và chuyển đến sau |
| Chủ hộ chuyển đi | Từ chối, kể cả chủ hộ là thành viên cuối cùng |
| Tạm vắng gắn với hộ cũ | Phải xử lý đăng ký xung đột trước khi chuyển đi |
| Ghi chú chuyển đến | Tối đa 255 ký tự; lưu audit, không đổi schema |
| Ghi chú chuyển đi | Tối đa 255 ký tự; lưu `ly_do_chuyen_di` và audit |
| Quan hệ với chủ hộ | Dùng enum chung với API cư dân |
| Lưu biến động | Thêm/kết thúc lượt cư trú trong `lich_su_cu_tru` |
| Người/thời điểm thao tác chuyển đi | Lưu trong audit |
| Lịch sử US-15 | Giữ DTO mục 7.7 `api-search.md` |
| Sửa hoặc hủy biến động đã ghi | Chưa thuộc hai endpoint này |
| Hồ sơ được tạo kèm cư trú ban đầu tại US-05 | Không gọi thêm move-in cho cùng liên kết |

## 11. Đối chiếu API với yêu cầu

| Nội dung US-06 | API hoặc cơ chế đáp ứng |
|---|---|
| Ghi nhận chuyển đến | `POST /api/residents/{residentId}/move-ins` |
| Ghi nhận chuyển đi | `POST /api/residents/{residentId}/move-outs` |
| Lưu ngày hiệu lực | Trường `effectiveDate` |
| Bảo toàn lịch sử | Giữ các lượt cư trú và ngày kết thúc |
| Cập nhật cư trú hiện tại | Thêm hoặc kết thúc lượt cư trú trong transaction |
| Truy vết người thao tác | Audit và người ghi nhận lượt cư trú |
| Tra cứu biến động | API lịch sử thuộc US-15 |
