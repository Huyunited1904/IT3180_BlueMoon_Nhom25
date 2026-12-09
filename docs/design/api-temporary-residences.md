# Thiết kế API đăng ký tạm trú và tạm vắng

## 1. Mục đích và phạm vi

Tài liệu mô tả các API phục vụ **US-07 — Ghi nhận tạm trú và tạm vắng**:

- Tạo đăng ký tạm trú hoặc tạm vắng.
- Xem chi tiết đăng ký.
- Cập nhật ngày kết thúc và thông tin bổ sung.
- Cung cấp dữ liệu phục vụ tra cứu lịch sử thuộc US-15.

Đăng ký tạm trú hoặc tạm vắng không tự động tạo sự kiện chuyển đến/chuyển đi và không xóa lịch sử cư trú chính.

**Trạng thái:** bản thiết kế đề xuất. Các quyết định tại mục 11 cần được nhóm xác nhận trước khi triển khai.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-07 | Ghi nhận tạm trú/tạm vắng, ngày bắt đầu và ngày kết thúc nếu có |
| US-15 | Tra cứu lịch sử theo cư dân và hộ gia đình |
| NFR-002 | Xác thực và kiểm tra quyền tại backend |
| NFR-005 | Ghi nhật ký các thao tác thay đổi dữ liệu |
| NFR-007 | Thông báo tiếng Việt rõ nguyên nhân và cách xử lý |

## 3. Quy ước chung

### 3.1. Định dạng dữ liệu

- Các endpoint bắt đầu bằng `/api`.
- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- Ngày nghiệp vụ sử dụng định dạng `YYYY-MM-DD`.
- ID là số nguyên lớn hơn `0`.
- Trường văn bản được loại bỏ khoảng trắng đầu và cuối.
- Trường tùy chọn để trống được chuẩn hóa thành `null`.
- Backend trả DTO, không trả trực tiếp toàn bộ Entity.

Ngày bắt đầu và ngày kết thúc là ngày nghiệp vụ do người dùng cung cấp. Thời điểm ghi nhận và người thao tác do backend xác định và lưu riêng.

### 3.2. Xác thực và phân quyền

Các API tạo và cập nhật yêu cầu:

- Phiên đăng nhập hợp lệ.
- Quyền `RESIDENT_CHANGE_WRITE` theo ma trận quyền được nhóm duyệt.
- CSRF token hợp lệ theo cơ chế bảo mật chung.

API xem chi tiết yêu cầu quyền tra cứu hồ sơ cư trú; không bắt buộc có quyền sửa.

Người thực hiện được lấy từ phiên đăng nhập. Frontend không gửi ID người ghi nhận để quyết định actor.

Frontend gửi kèm cookie phiên bằng `credentials: 'include'`. Cách lấy và gửi CSRF token được quy định trong tài liệu xác thực chung.

### 3.3. Loại đăng ký

| Giá trị API | Ý nghĩa | Giá trị DB hiện tại |
|---|---|---|
| `TEMPORARY_RESIDENCE` | Tạm trú tại hộ được chọn | `TAM_TRU` |
| `TEMPORARY_ABSENCE` | Tạm vắng khỏi hộ được chọn | `TAM_VANG` |

Backend chịu trách nhiệm ánh xạ giữa enum API và enum trong database.

### 3.4. Quy tắc ngày

- `startDate` bắt buộc.
- `endDate` có thể là `null` khi chưa xác định.
- Nếu có ngày kết thúc, phải thỏa mãn `endDate >= startDate`.
- Cho phép bắt đầu và kết thúc trong cùng ngày.
- Khoảng đăng ký bao gồm cả ngày bắt đầu và ngày kết thúc.
- Khi cần xác định “hôm nay”, sử dụng múi giờ `Asia/Ho_Chi_Minh`.

Ví dụ đăng ký từ ngày 10 đến ngày 15:

| Ngày xem | Tình trạng theo thời gian |
|---|---|
| Trước ngày 10 | Chưa bắt đầu |
| Ngày 10 đến hết ngày 15 | Đang trong thời gian đăng ký |
| Sau ngày 15 | Đã kết thúc |

Không xác định một đăng ký đang có hiệu lực chỉ dựa trên `endDate = null`; còn phải kiểm tra ngày bắt đầu.

Quy tắc trên thuộc US-07, độc lập với quy tắc ngày chuyển đến/chuyển đi của US-06.

### 3.5. Hộ liên quan

**Đề xuất:** `householdId` bắt buộc.

- Tạm trú: hộ tiếp nhận người tạm trú.
- Tạm vắng: hộ mà cư dân tạm vắng khỏi đó.
- Hộ được lưu cùng đăng ký để bảo toàn bối cảnh lịch sử.
- Không tự đổi hộ của đăng ký cũ khi cư dân chuyển hộ sau này.

Quyết định bắt buộc hộ cần được đối chiếu với database, vì cột `id_ho` hiện cho phép `NULL`.

## 4. API tạo đăng ký

### 4.1. Phương thức và đường dẫn

```http
POST /api/temporary-residences
Content-Type: application/json
```

### 4.2. Request tạm vắng

```json
{
  "residentId": 501,
  "householdId": 101,
  "recordType": "TEMPORARY_ABSENCE",
  "startDate": "2026-12-10",
  "endDate": "2026-12-15",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác."
}
```

### 4.3. Request tạm trú

```json
{
  "residentId": 502,
  "householdId": 101,
  "recordType": "TEMPORARY_RESIDENCE",
  "startDate": "2026-12-10",
  "endDate": null,
  "locationAddress": null,
  "reason": "Tạm trú cùng người thân."
}
```

Các ID trong ví dụ chỉ dùng minh họa, phải thay bằng dữ liệu thực tế khi kiểm thử.

### 4.4. Dữ liệu đầu vào

| Trường | Kiểu | Bắt buộc | Quy tắc |
|---|---|---|---|
| `residentId` | Số nguyên | Có | Cư dân phải tồn tại |
| `householdId` | Số nguyên | Có | Hộ liên quan phải tồn tại |
| `recordType` | Chuỗi | Có | Một trong hai loại đăng ký hợp lệ |
| `startDate` | Ngày | Có | Đúng định dạng `YYYY-MM-DD` |
| `endDate` | Ngày hoặc `null` | Không | Không trước ngày bắt đầu |
| `locationAddress` | Chuỗi hoặc `null` | Không | Tối đa 255 ký tự |
| `reason` | Chuỗi hoặc `null` | Không | Tối đa 255 ký tự theo schema hiện tại |

`locationAddress` là địa chỉ bổ sung, không thay thế `householdId`.

- Với tạm vắng: có thể ghi nơi đến.
- Với tạm trú: có thể ghi địa chỉ cư trú trước đó nếu nhóm cần thu thập.

### 4.5. Quy tắc nghiệp vụ

Backend kiểm tra:

1. Xác thực, quyền và CSRF.
2. Trường bắt buộc, kiểu dữ liệu, độ dài và khoảng ngày.
3. Cư dân và hộ được chọn tồn tại.
4. Hộ liên quan phù hợp với loại đăng ký.
5. Đăng ký không vi phạm quy tắc trùng hoặc chồng lấn đã được nhóm duyệt.

**Đề xuất kiểm tra:**

- Tạm vắng phải phù hợp với giai đoạn cư trú của cư dân tại hộ được chọn.
- Tạm trú phải xác định được hộ tiếp nhận hợp lệ; không yêu cầu người tạm trú đã là thành viên cư trú chính của hộ.
- Không cho hai đăng ký cùng cư dân, cùng hộ, cùng loại có khoảng thời gian chồng lấn.
- Nếu đã có đăng ký phù hợp, hướng dẫn người dùng kiểm tra hoặc cập nhật bản ghi hiện có.

Quy tắc xung đột giữa các loại khác nhau hoặc giữa các hộ khác nhau cần được nhóm xác định riêng.

API không tự tạo hồ sơ cư dân. Luồng tạo hồ sơ cho người tạm trú chưa có trong hệ thống phải được thống nhất với US-05, tránh tạo trùng người hoặc gán sai hộ cư trú chính.

### 4.6. Transaction

Trong cùng transaction:

1. Kiểm tra và kiểm soát đồng thời đối với dữ liệu liên quan.
2. Tạo đăng ký.
3. Ghi nhật ký thao tác.
4. Commit.

Nếu lưu đăng ký hoặc nhật ký thất bại, rollback toàn bộ.

Kiểm tra chồng lấn phải được bảo vệ trước các request đồng thời; không chỉ kiểm tra trên frontend.

### 4.7. Phản hồi thành công

```http
201 Created
```

```json
{
  "id": 801,
  "residentId": 501,
  "householdId": 101,
  "recordType": "TEMPORARY_ABSENCE",
  "startDate": "2026-12-10",
  "endDate": "2026-12-15",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác."
}
```

## 5. API xem chi tiết đăng ký

### 5.1. Phương thức và đường dẫn

```http
GET /api/temporary-residences/{registrationId}
```

### 5.2. Quy tắc

- `registrationId` là ID đăng ký, lớn hơn `0`.
- Yêu cầu phiên hợp lệ và quyền tra cứu.
- Không làm thay đổi dữ liệu.
- Trả `404` nếu đăng ký không tồn tại.

### 5.3. Phản hồi thành công

```http
200 OK
```

```json
{
  "id": 801,
  "residentId": 501,
  "householdId": 101,
  "recordType": "TEMPORARY_ABSENCE",
  "startDate": "2026-12-10",
  "endDate": "2026-12-15",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác."
}
```

Frontend dùng endpoint này để lấy đủ dữ liệu trước khi mở form cập nhật.

## 6. API cập nhật đăng ký

### 6.1. Phương thức và đường dẫn

```http
PUT /api/temporary-residences/{registrationId}
Content-Type: application/json
```

### 6.2. Phạm vi cập nhật

Cho phép sửa:

- Ngày kết thúc.
- Địa chỉ liên quan.
- Lý do.

Không cho sửa qua endpoint này:

- Cư dân.
- Hộ liên quan.
- Loại đăng ký.
- Ngày bắt đầu.
- Người và thời điểm tạo.

Sửa sai các thông tin không được phép cập nhật cần quy trình điều chỉnh riêng do nhóm thống nhất.

### 6.3. Request

```json
{
  "endDate": "2026-12-14",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác, kết thúc sớm hơn dự kiến."
}
```

Đây là cập nhật đầy đủ các trường được phép sửa:

- Request phải chứa cả ba trường.
- Trường tùy chọn không có giá trị sử dụng `null`.
- `endDate` không được trước `startDate` đã lưu.
- Địa chỉ và lý do không vượt giới hạn tại mục 4.4.

### 6.4. Luồng xử lý

1. Kiểm tra xác thực, quyền và CSRF.
2. Kiểm tra ID và đăng ký tồn tại.
3. Kiểm tra các trường được phép sửa.
4. Kiểm tra lại khoảng ngày và các xung đột nghiệp vụ.
5. Cập nhật dữ liệu.
6. Ghi nhật ký giá trị trước và sau.
7. Commit và trả dữ liệu sau cập nhật.

Nếu cập nhật thất bại, giữ nguyên dữ liệu cũ.

Backend cần có cơ chế xử lý hai người cùng sửa một bản ghi. Nếu sử dụng trường phiên bản, hợp đồng request/response phải được bổ sung trước khi tích hợp.

### 6.5. Phản hồi thành công

```http
200 OK
```

```json
{
  "id": 801,
  "residentId": 501,
  "householdId": 101,
  "recordType": "TEMPORARY_ABSENCE",
  "startDate": "2026-12-10",
  "endDate": "2026-12-14",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác, kết thúc sớm hơn dự kiến."
}
```

## 7. Tra cứu lịch sử

Sử dụng các endpoint thuộc US-15 đã mô tả trong `api-search.md`:

```http
GET /api/residents/{residentId}/residence-history
GET /api/households/{householdId}/residence-history
```

Lọc theo loại:

```text
eventType=TEMPORARY_RESIDENCE
eventType=TEMPORARY_ABSENCE
```

### 7.1. Ánh xạ dữ liệu

| Đăng ký | DTO lịch sử |
|---|---|
| `id` | `eventId` |
| `recordType` | `eventType` |
| `residentId` | `residentId` |
| `householdId` | `householdId` |
| `startDate` | `effectiveDate` |
| `endDate` | `endDate` |

### 7.2. Lọc theo thời gian

Đăng ký được đưa vào kết quả nếu khoảng đăng ký giao với khoảng tra cứu.

Khi có đủ `fromDate` và `toDate`:

```text
startDate <= toDate
AND
(endDate IS NULL OR endDate >= fromDate)
```

Hộ trong kết quả phải là hộ gắn với đăng ký đã lưu, không lấy hộ hiện tại của cư dân để thay thế.

## 8. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai kiểu, sai ngày, vượt độ dài hoặc gửi trường không được sửa |
| `400` | `INVALID_RESIDENT_REFERENCE` | Cư dân được chọn không tồn tại |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ được chọn không tồn tại |
| `401` | `UNAUTHENTICATED` | Phiên đăng nhập không hợp lệ |
| `403` | `FORBIDDEN` | Thiếu quyền |
| `403` | `CSRF_INVALID` | CSRF token thiếu hoặc sai theo cấu hình bảo mật |
| `404` | `TEMPORARY_REGISTRATION_NOT_FOUND` | Không tìm thấy đăng ký theo ID |
| `409` | `TEMPORARY_REGISTRATION_OVERLAP` | Chồng lấn theo quy tắc đã được duyệt |
| `409` | `RESIDENCE_CONTEXT_CONFLICT` | Không phù hợp với hộ hoặc lịch sử cư trú |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

### 8.1. Ví dụ lỗi dữ liệu

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Khoảng thời gian đăng ký chưa hợp lệ.",
  "fieldErrors": {
    "endDate": "Ngày kết thúc không được trước ngày bắt đầu."
  }
}
```

### 8.2. Ví dụ lỗi chồng lấn

```json
{
  "code": "TEMPORARY_REGISTRATION_OVERLAP",
  "message": "Cư dân đã có đăng ký cùng loại tại hộ này trong khoảng thời gian được chọn. Vui lòng kiểm tra đăng ký hiện có.",
  "fieldErrors": {}
}
```

Với lỗi không gắn với trường cụ thể, `fieldErrors` là đối tượng rỗng.

Không trả câu lệnh SQL, stack trace hoặc thông tin cấu hình nội bộ.

## 9. Hướng dẫn giao diện

### 9.1. Form tạo

| Thành phần | Hành vi |
|---|---|
| Cư dân | Chọn hồ sơ tồn tại |
| Hộ liên quan | Bắt buộc chọn theo đề xuất thiết kế |
| Loại đăng ký | Chọn tạm trú hoặc tạm vắng |
| Ngày bắt đầu | Bắt buộc |
| Ngày kết thúc | Cho phép để trống |
| Địa chỉ liên quan | Tùy chọn |
| Lý do | Tùy chọn |

Với tạm vắng, có thể gợi ý hộ theo dữ liệu cư trú. Backend vẫn kiểm tra lại theo ngày đăng ký.

### 9.2. Form cập nhật

- Lấy dữ liệu bằng API chi tiết.
- Cư dân, hộ, loại và ngày bắt đầu hiển thị chỉ đọc.
- Cho phép sửa ngày kết thúc, địa chỉ và lý do.
- Giữ dữ liệu đã nhập khi có lỗi để người dùng điều chỉnh.

### 9.3. Trạng thái tương tác

- Có trạng thái đang tải và đang lưu.
- Vô hiệu hóa nút lưu trong lúc gửi request.
- Chỉ báo thành công sau phản hồi thành công từ backend.
- Tải lại dữ liệu sau khi lưu.
- Hiển thị `fieldErrors` tại trường tương ứng.
- Phân biệt lỗi dữ liệu, thiếu quyền và mất kết nối.
- Nếu đang dùng mock, ghi rõ dữ liệu giả lập.

## 10. Đối chiếu database

| Trường API | Cột trong schema hiện tại |
|---|---|
| `id` | `id_dang_ky` |
| `residentId` | `id_cu_dan` |
| `householdId` | `id_ho` |
| `recordType` | `loai_dang_ky` |
| `startDate` | `ngay_bat_dau` |
| `endDate` | `ngay_ket_thuc` |
| `locationAddress` | `dia_chi_lien_quan` |
| `reason` | `ly_do` |
| Người tạo lấy từ session | `nguoi_ghi_nhan_id` và nhật ký chung |

Các yêu cầu tích hợp:

- Thống nhất việc bắt buộc `id_ho` theo hợp đồng API.
- Bảo đảm FK đến cư dân, hộ và tài khoản.
- Lưu được người và thời điểm cập nhật qua nhật ký.
- Dùng một mô hình dữ liệu chung, không duy trì hai bộ bảng độc lập cho cùng nghiệp vụ.
- Backend ánh xạ enum và tên trường giữa API với DB.

## 11. Các quyết định cần nhóm xác nhận

1. Bắt buộc hộ liên quan cho mọi đăng ký qua API này.
2. Cho phép nhập đăng ký quá khứ và tương lai, với hiệu lực được xác định theo ngày.
3. Không cho đăng ký cùng cư dân, cùng hộ, cùng loại có khoảng chồng lấn.
4. Cách tạo hồ sơ người tạm trú chưa có trong hệ thống.
5. Xử lý đăng ký tạm vắng chưa kết thúc khi cư dân chuyển đi.
6. Quy trình sửa sai cư dân, hộ, loại hoặc ngày bắt đầu.
7. Cách điều chỉnh đăng ký đã kết thúc và kiểm soát cập nhật đồng thời.

Tài liệu chưa thiết kế chức năng hủy đăng ký. Không tự bổ sung trạng thái `CANCELLED` vào hợp đồng API khi quy trình này chưa được thống nhất.

## 12. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| TEMP-01 | Tạo tạm trú hợp lệ | Trả `201`, lưu đúng hộ tiếp nhận |
| TEMP-02 | Tạo tạm vắng hợp lệ | Trả `201`, gắn đúng hộ liên quan |
| TEMP-03 | Không có ngày kết thúc | Chấp nhận nếu các điều kiện khác hợp lệ |
| TEMP-04 | Bắt đầu và kết thúc cùng ngày | Chấp nhận |
| TEMP-05 | Ngày kết thúc trước ngày bắt đầu | Trả `400`, không lưu |
| TEMP-06 | Thiếu trường bắt buộc | Trả `400`, chỉ rõ trường |
| TEMP-07 | Cư dân hoặc hộ không tồn tại | Từ chối, không tạo bản ghi |
| TEMP-08 | Tạm vắng không phù hợp lịch sử cư trú | Trả `409` |
| TEMP-09 | Đăng ký chồng lấn theo quy tắc được duyệt | Trả `409` |
| TEMP-10 | Cập nhật ngày kết thúc hợp lệ | Trả `200`, lưu đúng dữ liệu |
| TEMP-11 | Cập nhật tạo ra chồng lấn | Trả `409`, giữ dữ liệu cũ |
| TEMP-12 | Sửa trường không được phép | Trả `400` |
| TEMP-13 | Xem hoặc sửa ID không tồn tại | Trả `404` |
| TEMP-14 | Chưa đăng nhập hoặc thiếu quyền | Bị từ chối theo cơ chế bảo mật |
| TEMP-15 | CSRF không hợp lệ khi tạo/sửa | Bị từ chối |
| TEMP-16 | Lỗi ghi nhật ký trong transaction | Rollback |
| TEMP-17 | Hai request tạo chồng lấn đồng thời | Không lưu cả hai bản ghi vi phạm |
| TEMP-18 | Cư dân chuyển hộ sau đăng ký | Đăng ký cũ vẫn giữ hộ liên quan ban đầu |
| TEMP-19 | Lọc đúng ngày đầu hoặc ngày cuối | Kết quả bao gồm hai đầu mút |
| TEMP-20 | Có quyền đọc nhưng không có quyền sửa | Được xem, không được cập nhật |

## 13. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/temporary-residences` | Tạo đăng ký |
| `GET` | `/api/temporary-residences/{registrationId}` | Xem chi tiết |
| `PUT` | `/api/temporary-residences/{registrationId}` | Cập nhật thông tin được phép sửa |
| `GET` | `/api/residents/{residentId}/residence-history` | Lịch sử theo cư dân, thuộc US-15 |
| `GET` | `/api/households/{householdId}/residence-history` | Lịch sử theo hộ, thuộc US-15 |

Tài liệu ghi nhận thiết kế API đề xuất, chưa xác nhận các endpoint đã được triển khai hoặc kiểm thử hoàn tất.
