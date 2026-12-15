

# Thiết kế API quản lý chuyển đến và chuyển đi

## 1. Mục đích và phạm vi

Tài liệu mô tả API ghi nhận biến động cư trú thuộc **US-06**, bao gồm:

- Ghi nhận cư dân chuyển đến một hộ gia đình.
- Ghi nhận cư dân chuyển khỏi hộ gia đình hiện tại.
- Cập nhật trạng thái liên kết cư trú.
- Lưu lịch sử để phục vụ tra cứu.

Mỗi biến động phải có ngày hiệu lực. Việc cập nhật liên kết cư trú và lưu lịch sử phải bảo đảm tính nhất quán.

Tài liệu không bao gồm tạm trú, tạm vắng thuộc US-07.

**Trạng thái:** bản thiết kế đề xuất; cần đối chiếu ERD và thống nhất các quyết định nghiệp vụ tại mục 10 trước khi triển khai.

## 2. Căn cứ yêu cầu

| Mã yêu cầu | Nội dung áp dụng |
|---|---|
| US-06 | Ghi nhận chuyển đến, chuyển đi và lưu lịch sử theo ngày hiệu lực |
| US-04 | Hộ gia đình liên quan phải tồn tại |
| US-05 | Hồ sơ cư dân liên quan phải tồn tại |
| US-15 | Cung cấp dữ liệu phục vụ tra cứu lịch sử biến động |
| NFR-002 | Kiểm tra xác thực và phân quyền tại backend |
| NFR-005 | Ghi nhận người thao tác, thời điểm và nội dung thay đổi |
| NFR-007 | Thông báo lỗi tiếng Việt rõ ràng |

## 3. Quy ước chung

### 3.1. Xác thực và phân quyền

Các endpoint yêu cầu:

- Phiên đăng nhập hợp lệ.
- Quyền quản lý biến động cư trú.
- Kiểm tra CSRF đối với request thay đổi dữ liệu.

Backend phải kiểm tra quyền trước khi xử lý nghiệp vụ.

Tên quyền trong tài liệu là mô tả nghiệp vụ. Mã quyền và cách gán cho từng vai trò được xác định trong ma trận phân quyền.

### 3.2. Định dạng dữ liệu

- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- Ngày hiệu lực sử dụng `YYYY-MM-DD`.
- ID là số nguyên lớn hơn `0`.
- Ngày hiệu lực là ngày nghiệp vụ, không phải thời điểm nhập dữ liệu.

Ví dụ, biến động xảy ra ngày `2026-11-10` nhưng được nhập ngày `2026-11-12` phải lưu riêng hai thông tin:

| Thông tin | Giá trị |
|---|---|
| Ngày hiệu lực | `2026-11-10` |
| Thời điểm ghi nhận | Do hệ thống xác định khi lưu |

### 3.3. Phương án xử lý ngày hiệu lực

Đề xuất cho v1.0:

- Không ghi nhận biến động có ngày hiệu lực trong tương lai.
- Cho phép nhập bổ sung biến động trong quá khứ nếu không làm sai thứ tự lịch sử.
- Biến động mới không được có ngày hiệu lực trước biến động cư trú gần nhất của cư dân.
- Không cho phép sửa ngược lịch sử bằng các API này.

Theo phương án trên, request thành công sẽ cập nhật ngay liên kết cư trú hiện tại. Nhóm cần chốt phương án này trước khi triển khai; đây là quyết định thiết kế bổ sung cho yêu cầu về ngày hiệu lực.

## 4. Mô hình xử lý nghiệp vụ

### 4.1. Phân biệt hồ sơ và biến động

| Thao tác | Mục đích |
|---|---|
| Thêm hồ sơ cư dân — US-05 | Tạo thông tin định danh và hồ sơ ban đầu |
| Chuyển đến — US-06 | Ghi nhận một sự kiện cư trú và thiết lập liên kết hộ |
| Chuyển đi — US-06 | Kết thúc liên kết cư trú hiện tại và lưu sự kiện |
| Tra cứu lịch sử — US-15 | Đọc các sự kiện đã ghi nhận |

API chuyển đến sử dụng hồ sơ cư dân đã tồn tại, không tự tạo hồ sơ cư dân mới.

Cư dân được tạo ban đầu với một hộ theo US-05 không tự phát sinh thêm một sự kiện chuyển đến. Không gọi API chuyển đến lần nữa chỉ để hoàn tất thao tác tạo hồ sơ.

### 4.2. Quy tắc liên kết cư trú

Đề xuất mỗi cư dân có tối đa một hộ cư trú hiện tại trong phạm vi hệ thống.

- Chuyển đến chỉ hợp lệ khi cư dân chưa có hộ hiện tại.
- Chuyển đi chỉ hợp lệ khi cư dân đang thuộc hộ được chỉ định.
- Chuyển đi không xóa hồ sơ cư dân.
- Lịch sử cũ phải được giữ lại sau khi thay đổi hộ.
- Chuyển giữa hai hộ được ghi nhận bằng hai sự kiện: chuyển khỏi hộ cũ và chuyển đến hộ mới.

Hai sự kiện chuyển giữa các hộ là hai thao tác độc lập trong thiết kế này. Nếu nhóm cần chuyển hộ bằng một thao tác nguyên tử, phải bổ sung hợp đồng API riêng.

## 5. API ghi nhận chuyển đến

### 5.1. Phương thức và đường dẫn

```http
POST /api/residents/{residentId}/move-ins
Content-Type: application/json
```

### 5.2. Tham số đường dẫn

| Tham số | Kiểu dữ liệu | Quy tắc |
|---|---|---|
| `residentId` | Số nguyên | ID cư dân đã tồn tại; lớn hơn `0` |

### 5.3. Dữ liệu đầu vào

```json
{
  "householdId": 101,
  "effectiveDate": "2026-11-10",
  "relationshipToHead": "Con",
  "note": "Chuyển đến sinh sống cùng gia đình."
}
```

| Trường | Kiểu dữ liệu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `householdId` | Số nguyên | Có | Hộ đích phải tồn tại |
| `effectiveDate` | Ngày | Có | Hợp lệ theo quy tắc thời gian |
| `relationshipToHead` | Chuỗi | Có | Thuộc danh mục quan hệ đã thống nhất |
| `note` | Chuỗi | Không | Ghi chú nghiệp vụ |

`"Con"` là giá trị minh họa. Hợp đồng cuối cùng phải dùng chung danh mục với API quản lý cư dân.

### 5.4. Quy tắc xử lý

1. Kiểm tra phiên đăng nhập, quyền thao tác và CSRF.
2. Kiểm tra dữ liệu đầu vào.
3. Kiểm tra cư dân và hộ đích tồn tại.
4. Kiểm tra cư dân chưa có hộ hiện tại.
5. Kiểm tra ngày hiệu lực không mâu thuẫn với lịch sử.
6. Kiểm tra quan hệ với chủ hộ.
7. Tạo sự kiện chuyển đến.
8. Thiết lập hộ hiện tại và quan hệ với chủ hộ của cư dân.
9. Ghi nhật ký thao tác.
10. Commit transaction và trả kết quả.

Nếu cư dân đang thuộc một hộ, backend từ chối request. Không tự động chuyển khỏi hộ cũ.

Việc ghi nhận quan hệ là chủ hộ phải tuân theo quy tắc chủ hộ đã thống nhất với thiết kế hộ gia đình; không tự thay thế chủ hộ đang có.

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
  "effectiveDate": "2026-11-10",
  "relationshipToHead": "Con",
  "note": "Chuyển đến sinh sống cùng gia đình."
}
```

`eventId` được sử dụng cùng `eventType` khi đối chiếu với DTO lịch sử của US-15.

### 5.6. Các lỗi chính

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai định dạng hoặc ngày tương lai |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ đích không tồn tại |
| `404` | `RESIDENT_NOT_FOUND` | Cư dân không tồn tại |
| `409` | `RESIDENT_ALREADY_ASSIGNED` | Cư dân đã có hộ hiện tại |
| `409` | `RESIDENCE_DATE_CONFLICT` | Ngày hiệu lực mâu thuẫn với lịch sử |
| `409` | `HOUSEHOLD_HEAD_CONFLICT` | Quan hệ chủ hộ gây xung đột theo quy tắc đã chốt |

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
```

### 6.2. Dữ liệu đầu vào

```json
{
  "householdId": 101,
  "effectiveDate": "2026-11-20",
  "note": "Chuyển khỏi hộ gia đình."
}
```

| Trường | Kiểu dữ liệu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `householdId` | Số nguyên | Có | Phải khớp hộ hiện tại của cư dân |
| `effectiveDate` | Ngày | Có | Hợp lệ theo quy tắc thời gian |
| `note` | Chuỗi | Không | Ghi chú nghiệp vụ |

`householdId` xác nhận hộ mà người dùng đang thao tác. Trường này giúp phát hiện trường hợp dữ liệu đã thay đổi sau khi người dùng mở giao diện.

### 6.3. Quy tắc xử lý

1. Kiểm tra phiên đăng nhập, quyền thao tác và CSRF.
2. Kiểm tra dữ liệu đầu vào.
3. Kiểm tra cư dân tồn tại.
4. Kiểm tra cư dân có hộ hiện tại.
5. Đối chiếu `householdId` với hộ hiện tại.
6. Kiểm tra ngày hiệu lực.
7. Kiểm tra các điều kiện liên quan đến chủ hộ.
8. Tạo sự kiện chuyển đi, lưu đúng hộ nguồn.
9. Kết thúc liên kết cư trú hiện tại.
10. Ghi nhật ký và commit transaction.

Sau khi chuyển đi:

- Hồ sơ cư dân vẫn tồn tại.
- Cư dân không còn xuất hiện trong danh sách thành viên hiện tại của hộ.
- Hộ nguồn vẫn xuất hiện trong lịch sử của sự kiện.
- Không xóa hoặc thay đổi khoản thu, giao dịch thu tiền đã ghi nhận.

### 6.4. Xử lý trường hợp chủ hộ chuyển đi

Đề xuất từ chối thao tác nếu cư dân đang là chủ hộ và chưa hoàn tất việc cập nhật chủ hộ theo quy tắc của hệ thống.

Không tự chọn một thành viên khác làm chủ hộ.

Nhóm cần thống nhất cách xử lý hộ không còn thành viên và cách cho phép để trống chủ hộ trước khi chốt điều kiện này.

### 6.5. Phản hồi thành công

```http
201 Created
```

```json
{
  "eventId": 9002,
  "eventType": "MOVE_OUT",
  "residentId": 501,
  "householdId": 101,
  "effectiveDate": "2026-11-20",
  "note": "Chuyển khỏi hộ gia đình."
}
```

`householdId` trong phản hồi là hộ nguồn của sự kiện, không phải hộ hiện tại sau chuyển đi.

### 6.6. Các lỗi chính

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Dữ liệu hoặc ngày không hợp lệ |
| `404` | `RESIDENT_NOT_FOUND` | Cư dân không tồn tại |
| `409` | `RESIDENT_NOT_ASSIGNED` | Cư dân không có hộ hiện tại |
| `409` | `HOUSEHOLD_ASSIGNMENT_CHANGED` | Hộ gửi lên không khớp hộ hiện tại |
| `409` | `RESIDENCE_DATE_CONFLICT` | Ngày hiệu lực mâu thuẫn với lịch sử |
| `409` | `HOUSEHOLD_HEAD_CHANGE_REQUIRED` | Cần xử lý chủ hộ trước khi chuyển đi |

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

Các thay đổi sau phải được thực hiện trong cùng transaction khi được lưu trong cùng cơ sở dữ liệu:

- Tạo sự kiện biến động.
- Cập nhật liên kết cư trú.
- Cập nhật các dữ liệu liên quan đã được quy định.
- Ghi nhật ký thao tác.

Nếu một bước thất bại, rollback toàn bộ.

Không được để xảy ra tình trạng:

- Có lịch sử chuyển đi nhưng cư dân vẫn thuộc hộ hiện tại.
- Đã đổi hộ nhưng không có lịch sử tương ứng.
- Có thay đổi nghiệp vụ nhưng thiếu nhật ký bắt buộc.

### 7.2. Request đồng thời

Việc đọc và kiểm tra liên kết hiện tại phải được bảo vệ bằng cơ chế kiểm soát đồng thời phù hợp, chẳng hạn khóa bản ghi hoặc kiểm tra phiên bản.

Ví dụ hai request chuyển đến cùng một cư dân:

- Chỉ một request được thiết lập liên kết hợp lệ.
- Request còn lại phải kiểm tra lại trạng thái và trả lỗi xung đột.
- Không tạo hai liên kết cư trú hiện tại.

Thiết kế không mặc định các endpoint có tính idempotent. Nếu người dùng gửi lại request sau khi mất kết nối, frontend cần tải lại hồ sơ và lịch sử để xác định thao tác trước đã thành công hay chưa.

## 8. Lỗi dùng chung

| HTTP | Mã lỗi | Ý nghĩa |
|---|---|---|
| `401` | `UNAUTHENTICATED` | Phiên đăng nhập không hợp lệ |
| `403` | `FORBIDDEN` | Không có quyền quản lý biến động |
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

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| MOVE-01 | Chuyển đến hợp lệ | Tạo sự kiện và thiết lập hộ hiện tại |
| MOVE-02 | Chuyển đi hợp lệ | Tạo sự kiện và kết thúc liên kết hộ |
| MOVE-03 | Cư dân không tồn tại | Trả `404` |
| MOVE-04 | Hộ đích không tồn tại | Trả `400`, không lưu thay đổi |
| MOVE-05 | Chuyển đến khi đã có hộ | Trả `409` |
| MOVE-06 | Chuyển đi khi không có hộ | Trả `409` |
| MOVE-07 | Hộ nguồn không khớp dữ liệu hiện tại | Trả `409`, yêu cầu tải lại |
| MOVE-08 | Ngày sai định dạng hoặc ở tương lai | Trả `400` |
| MOVE-09 | Ngày trước biến động gần nhất | Trả `409` |
| MOVE-10 | Chuyển đi cùng ngày chuyển đến | Xử lý theo thứ tự sự kiện và quy tắc ngày đã chốt |
| MOVE-11 | Chủ hộ chuyển đi khi chưa xử lý chủ hộ | Từ chối theo quy tắc đã thống nhất |
| MOVE-12 | Hai request chuyển đến đồng thời | Chỉ một liên kết hiện tại được tạo |
| MOVE-13 | Lỗi khi lưu lịch sử hoặc nhật ký | Rollback toàn bộ |
| MOVE-14 | Tra cứu sau chuyển đi | Hồ sơ và lịch sử vẫn tồn tại; không còn trong thành viên hiện tại |
| MOVE-15 | Kiểm tra dữ liệu tài chính sau biến động | Khoản phải thu và giao dịch cũ được giữ nguyên |
| MOVE-16 | Chưa đăng nhập hoặc thiếu quyền | Trả `401` hoặc `403` |
| MOVE-17 | CSRF không hợp lệ | Trả `403`, không thay đổi dữ liệu |

## 10. Các quyết định cần thống nhất với ERD và nhóm

| Nội dung | Phương án đề xuất |
|---|---|
| Số hộ hiện tại của một cư dân | Tối đa một hộ |
| Lưu hộ hiện tại | Cho phép không có hộ sau khi chuyển đi |
| Ngày hiệu lực tương lai | Chưa hỗ trợ trong v1.0 |
| Ghi nhận bổ sung quá khứ | Cho phép nếu không phá vỡ thứ tự lịch sử |
| Chuyển giữa hai hộ | Hai sự kiện chuyển đi và chuyển đến |
| Chủ hộ chuyển đi | Xử lý chủ hộ trước; không tự chọn người thay thế |
| Sửa hoặc hủy biến động đã ghi | Chưa thuộc hai endpoint này; cần quy trình điều chỉnh nếu có nhu cầu |
| Tạm trú/tạm vắng đang tồn tại | Cần thống nhất với US-07 để tránh dữ liệu không nhất quán khi chuyển đi |
| Cư dân được tạo ban đầu theo US-05 | Không tự tạo thêm sự kiện chuyển đến |
| Lưu ngày và thứ tự sự kiện | Phải phân biệt ngày hiệu lực với thời điểm ghi nhận |

## 11. Đối chiếu API với yêu cầu

| Nội dung US-06 | API hoặc cơ chế đáp ứng |
|---|---|
| Ghi nhận chuyển đến | `POST /api/residents/{residentId}/move-ins` |
| Ghi nhận chuyển đi | `POST /api/residents/{residentId}/move-outs` |
| Lưu ngày hiệu lực | Trường `effectiveDate` |
| Bảo toàn lịch sử | Lưu sự kiện độc lập với liên kết hiện tại |
| Cập nhật tình trạng cư trú | Thiết lập hoặc kết thúc liên kết hộ trong transaction |
| Tra cứu biến động đã ghi | Các API lịch sử thuộc US-15 |

Tài liệu ghi nhận thiết kế API của US-06, chưa xác nhận chức năng đã được triển khai hoặc kiểm thử hoàn tất.
