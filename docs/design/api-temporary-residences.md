# Thiết kế API đăng ký tạm trú và tạm vắng

## 1. Mục đích và phạm vi

Tài liệu mô tả các API phục vụ **US-07 — Ghi nhận tạm trú và tạm vắng**:

- Tạo đăng ký.
- Tra cứu danh sách đăng ký.
- Xem chi tiết đăng ký.
- Cập nhật ngày kết thúc và thông tin bổ sung.
- Cung cấp dữ liệu cho lịch sử biến động thuộc US-15.

Đăng ký tạm trú/tạm vắng không tự động tạo sự kiện chuyển đến/chuyển đi và không xóa lịch sử cư trú chính.

**Trạng thái:** hợp đồng thiết kế phục vụ triển khai. Các yêu cầu thay đổi schema cần được tích hợp và kiểm thử trước khi xác nhận chức năng hoàn thành.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-07 | Ghi nhận tạm trú/tạm vắng và khoảng thời gian |
| US-15 | Tra cứu lịch sử theo cư dân hoặc hộ |
| NFR-002 | Xác thực và phân quyền tại backend |
| NFR-005 | Ghi nhật ký thay đổi |
| NFR-007 | Thông báo tiếng Việt rõ ràng |

## 3. Quy ước chung

### 3.1. Dữ liệu

- Đường dẫn bắt đầu bằng `/api`.
- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Ngày nghiệp vụ sử dụng `YYYY-MM-DD`, lưu bằng kiểu ngày.
- Không thay ngày nghiệp vụ bằng `NOW()` hoặc thời điểm tạo bản ghi.
- Khi xác định ngày hiện tại, sử dụng múi giờ `Asia/Ho_Chi_Minh`.
- Văn bản được trim đầu/cuối; trường tùy chọn rỗng được chuẩn hóa thành `null`.

### 3.2. Xác thực và quyền

| Thao tác | Quyền |
|---|---|
| Xem danh sách, chi tiết | `HOUSEHOLD_READ` |
| Tạo, cập nhật | `RESIDENT_CHANGE_WRITE` |

Các API yêu cầu phiên đăng nhập hợp lệ.

Request thay đổi dữ liệu phải gửi CSRF token theo hợp đồng xác thực chung.

Người thao tác được lấy từ phiên đăng nhập. Không nhận ID người tạo hoặc người sửa do frontend tự quyết định.

### 3.3. Loại đăng ký

| Giá trị API | Ý nghĩa | Giá trị DB |
|---|---|---|
| `TEMPORARY_RESIDENCE` | Tạm trú | `TAM_TRU` |
| `TEMPORARY_ABSENCE` | Tạm vắng | `TAM_VANG` |

Backend thực hiện ánh xạ enum giữa API và database.

### 3.4. Quy tắc ngày

- Ngày bắt đầu bắt buộc.
- Ngày kết thúc có thể để trống.
- Nếu có ngày kết thúc: `endDate >= startDate`.
- Cho phép bắt đầu và kết thúc cùng ngày.
- Khoảng đăng ký bao gồm cả ngày bắt đầu và ngày kết thúc.
- Hỗ trợ ghi nhận khoảng thời gian quá khứ hoặc tương lai nếu phù hợp các điều kiện nghiệp vụ.

Quy tắc này thuộc US-07, không thay thế quy tắc ngày chuyển đến/chuyển đi của US-06.

### 3.5. Hộ liên quan

`householdId` bắt buộc khi tạo:

- Tạm trú: hộ tiếp nhận người tạm trú.
- Tạm vắng: hộ mà cư dân tạm vắng khỏi đó.

Hộ được lưu cùng đăng ký để giữ bối cảnh lịch sử. Không tự đổi hộ của đăng ký cũ khi cư dân chuyển hộ sau này.

Hộ liên quan của đăng ký tạm trú không đồng nghĩa hộ cư trú chính.

## 4. Cấu trúc dữ liệu trả về

POST, GET chi tiết và PUT sử dụng cùng cấu trúc:

```json
{
  "id": 801,
  "residentId": 501,
  "residentCode": "CD-001",
  "residentFullName": "Nguyễn Văn An",
  "householdId": 101,
  "householdCode": "HO-001",
  "apartmentCode": "A1201",
  "recordType": "TEMPORARY_ABSENCE",
  "startDate": "2026-12-10",
  "endDate": "2026-12-15",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác.",
  "version": 0
}
```

| Trường | Ý nghĩa |
|---|---|
| `id` | ID đăng ký |
| `residentId` | ID cư dân |
| `residentCode` | Mã cư dân để hiển thị |
| `residentFullName` | Họ tên cư dân để hiển thị |
| `householdId` | ID hộ liên quan |
| `householdCode` | Mã hộ để hiển thị |
| `apartmentCode` | Mã căn hộ liên quan đến hộ |
| `recordType` | Loại đăng ký |
| `startDate`, `endDate` | Khoảng thời gian nghiệp vụ |
| `locationAddress` | Địa chỉ bổ sung |
| `reason` | Lý do |
| `version` | Phiên bản bản ghi để kiểm soát cập nhật đồng thời |

Các trường mã/tên do backend truy vấn, không nhận từ frontend khi tạo hoặc sửa.

Thông tin mã/tên là dữ liệu hiển thị hiện có, chưa phải snapshot bất biến tại thời điểm đăng ký. Quan hệ hộ của đăng ký phải được giữ theo bản ghi đã lưu.

## 5. API tạo đăng ký

### 5.1. Endpoint

```http
POST /api/temporary-residences
Content-Type: application/json
```

### 5.2. Request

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

### 5.3. Kiểm tra đầu vào

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `residentId` | Có | Cư dân tồn tại |
| `householdId` | Có | Hộ liên quan tồn tại |
| `recordType` | Có | Enum hợp lệ |
| `startDate` | Có | Ngày hợp lệ |
| `endDate` | Không | Không trước ngày bắt đầu |
| `locationAddress` | Không | Tối đa 255 ký tự |
| `reason` | Không | Tối đa 255 ký tự |

Không gửi `id`, `version`, người tạo, thời điểm tạo hoặc các trường mã/tên hiển thị trong request tạo.

### 5.4. Kiểm tra nghiệp vụ

- Tạm vắng phải phù hợp giai đoạn cư trú của cư dân tại hộ đã chọn.
- Nếu ngày kết thúc cư trú đã xác định, ngày cuối tạm vắng phải nằm trước ngày cư dân không còn thuộc hộ.
- Không cho đăng ký tạm vắng không có ngày kết thúc khi giai đoạn cư trú liên quan đã có ngày kết thúc.
- Tạm trú không yêu cầu người đó đã là thành viên cư trú chính của hộ tiếp nhận.
- Không tạo hai đăng ký cùng cư dân, cùng hộ, cùng loại có khoảng thời gian chồng lấn.

Hai khoảng có chung ngày đầu/cuối được tính là giao nhau vì khoảng đăng ký bao gồm cả hai đầu mút.

Các xung đột giữa hai loại khác nhau hoặc giữa các hộ khác nhau cần được xác định trong quy tắc nghiệp vụ chung, không suy diễn rằng mọi trường hợp đều không hợp lệ.

### 5.5. Luồng lưu

1. Kiểm tra phiên, quyền và CSRF.
2. Kiểm tra đầu vào và các đối tượng tham chiếu.
3. Kiểm tra quan hệ cư trú, khoảng ngày và chồng lấn.
4. Kiểm soát đồng thời đối với các đăng ký liên quan.
5. Tạo đăng ký với phiên bản ban đầu `0`.
6. Ghi nhật ký.
7. Commit rồi trả kết quả.

Lưu đăng ký và nhật ký trong cùng transaction. Lỗi thì rollback toàn bộ.

`version` trên từng bản ghi không tự ngăn hai request tạo mới chồng lấn. Backend cần cơ chế khóa hoặc kiểm soát tương ứng cho bước kiểm tra này.

### 5.6. Response

Trả `201 Created` với cấu trúc tại mục 4.

## 6. API xem chi tiết

### 6.1. Endpoint

```http
GET /api/temporary-residences/{registrationId}
```

### 6.2. Quy tắc

- ID phải lớn hơn `0`.
- Yêu cầu quyền đọc.
- Trả `200` với cấu trúc tại mục 4.
- Không tồn tại trả `404 TEMPORARY_REGISTRATION_NOT_FOUND`.
- Không thay đổi dữ liệu.

Frontend sử dụng response này để mở form cập nhật; không cần gọi thêm API hộ và cư dân chỉ để lấy nhãn chỉ đọc.

## 7. API cập nhật đăng ký

### 7.1. Endpoint

```http
PUT /api/temporary-residences/{registrationId}
Content-Type: application/json
```

### 7.2. Request

```json
{
  "endDate": "2026-12-14",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác, kết thúc sớm hơn dự kiến.",
  "version": 0
}
```

### 7.3. Trường được sửa

- `endDate`.
- `locationAddress`.
- `reason`.

Request phải chứa đủ ba trường trên; trường tùy chọn không có giá trị dùng `null`.

`version` bắt buộc, là số nguyên không âm lấy từ lần đọc bản ghi.

Không sửa qua endpoint này:

- Cư dân.
- Hộ liên quan.
- Loại đăng ký.
- Ngày bắt đầu.
- Người hoặc thời điểm tạo.

Nếu cần sửa sai các thông tin không được phép cập nhật, sử dụng quy trình điều chỉnh được nhóm thống nhất riêng.

### 7.4. Kiểm soát cập nhật đồng thời

Ví dụ:

1. Người A và B cùng đọc `version = 0`.
2. A cập nhật thành công, bản ghi chuyển thành `version = 1`.
3. B gửi cập nhật với `version = 0`.
4. Backend trả `409 CONCURRENT_MODIFICATION`, không ghi đè thay đổi của A.

Việc kiểm tra và cập nhật phiên bản phải thực hiện nguyên tử, chẳng hạn bằng cơ chế optimistic locking.

Không chỉ đọc phiên bản, so sánh trong Java rồi cập nhật mà thiếu điều kiện bảo vệ ở lúc ghi.

### 7.5. Luồng xử lý

1. Kiểm tra phiên, quyền và CSRF.
2. Tìm đăng ký.
3. Kiểm tra trường được sửa và phiên bản.
4. Kiểm tra lại khoảng ngày và các xung đột.
5. Cập nhật dữ liệu, tăng phiên bản.
6. Ghi nhật ký giá trị trước và sau.
7. Commit và trả bản ghi mới.

Nếu lỗi, dữ liệu cũ và phiên bản được giữ nguyên.

### 7.6. Response

```http
200 OK
```

```json
{
  "id": 801,
  "residentId": 501,
  "residentCode": "CD-001",
  "residentFullName": "Nguyễn Văn An",
  "householdId": 101,
  "householdCode": "HO-001",
  "apartmentCode": "A1201",
  "recordType": "TEMPORARY_ABSENCE",
  "startDate": "2026-12-10",
  "endDate": "2026-12-14",
  "locationAddress": "Đà Nẵng",
  "reason": "Đi công tác, kết thúc sớm hơn dự kiến.",
  "version": 1
}
```

## 8. API danh sách đăng ký

### 8.1. Endpoint

```http
GET /api/temporary-residences
```

### 8.2. Tham số

| Tham số | Bắt buộc | Ý nghĩa |
|---|---|---|
| `residentId` | Không | Lọc theo cư dân |
| `householdId` | Không | Lọc theo hộ của đăng ký |
| `recordType` | Không | Tạm trú hoặc tạm vắng |
| `fromDate` | Không | Ngày đầu khoảng tra cứu |
| `toDate` | Không | Ngày cuối khoảng tra cứu |
| `page` | Không | Mặc định 0, không âm |
| `size` | Không | Mặc định 20, từ 1 đến 100 |

Các bộ lọc khác nhau kết hợp bằng AND.

Nếu có đủ hai ngày, phải thỏa mãn `fromDate <= toDate`.

### 8.3. Lọc khoảng thời gian

Khi có cả hai ngày:

```text
startDate <= toDate
AND
(endDate IS NULL OR endDate >= fromDate)
```

Nếu chỉ có `fromDate`:

```text
endDate IS NULL OR endDate >= fromDate
```

Nếu chỉ có `toDate`:

```text
startDate <= toDate
```

Không truyền ngày thì không lọc thời gian.

### 8.4. Ví dụ

```http
GET /api/temporary-residences?recordType=TEMPORARY_ABSENCE&fromDate=2026-12-01&toDate=2026-12-31&page=0&size=20
```

### 8.5. Response

```json
{
  "items": [
    {
      "id": 801,
      "residentId": 501,
      "residentCode": "CD-001",
      "residentFullName": "Nguyễn Văn An",
      "householdId": 101,
      "householdCode": "HO-001",
      "apartmentCode": "A1201",
      "recordType": "TEMPORARY_ABSENCE",
      "startDate": "2026-12-10",
      "endDate": "2026-12-15",
      "locationAddress": "Đà Nẵng",
      "reason": "Đi công tác.",
      "version": 0
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Sắp xếp theo `startDate` giảm dần, sau đó `id` giảm dần.

Không có kết quả hoặc trang vượt quá dữ liệu trả `200` và `items: []`. Các trường tổng số phản ánh đúng bộ lọc.

Định dạng bộ lọc không hợp lệ trả `400`. Bộ lọc đúng định dạng nhưng không khớp dữ liệu trả danh sách rỗng.

## 9. Mở form sửa từ lịch sử US-15

Các endpoint lịch sử đã thiết kế:

```http
GET /api/residents/{residentId}/residence-history
GET /api/households/{householdId}/residence-history
```

Khi dòng lịch sử có:

```text
eventType = TEMPORARY_RESIDENCE
hoặc
eventType = TEMPORARY_ABSENCE
```

frontend lấy `eventId` làm `registrationId`:

```http
GET /api/temporary-residences/{eventId}
```

Sau đó dùng response chi tiết để dựng form và lấy `version` mới nhất.

Không dùng quy tắc này cho `MOVE_IN` hoặc `MOVE_OUT`.

Khóa nhận diện dòng lịch sử sử dụng cặp `eventType + eventId`, vì ID giữa các nguồn dữ liệu có thể trùng nhau.

## 10. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai kiểu, ngày hoặc độ dài |
| `400` | `INVALID_RESIDENT_REFERENCE` | Cư dân không tồn tại khi tạo |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ không tồn tại khi tạo |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `FORBIDDEN` | Thiếu quyền |
| `403` | `CSRF_INVALID` | CSRF không hợp lệ |
| `404` | `TEMPORARY_REGISTRATION_NOT_FOUND` | Không tìm thấy đăng ký |
| `409` | `TEMPORARY_REGISTRATION_OVERLAP` | Đăng ký chồng lấn |
| `409` | `RESIDENCE_CONTEXT_CONFLICT` | Không phù hợp lịch sử cư trú |
| `409` | `CONCURRENT_MODIFICATION` | Phiên bản cập nhật đã cũ |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

### Ví dụ lỗi ngày

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Khoảng thời gian đăng ký chưa hợp lệ.",
  "fieldErrors": {
    "endDate": "Ngày kết thúc không được trước ngày bắt đầu."
  }
}
```

### Ví dụ sửa đè

```json
{
  "code": "CONCURRENT_MODIFICATION",
  "message": "Đăng ký đã được người khác cập nhật. Vui lòng tải lại dữ liệu trước khi tiếp tục.",
  "fieldErrors": {}
}
```

Không trả SQL, stack trace hoặc thông tin cấu hình nội bộ.

## 11. Hướng dẫn giao diện

### 11.1. Form tạo

- Chọn cư dân tồn tại.
- Bắt buộc chọn hộ liên quan.
- Chọn loại đăng ký.
- Nhập ngày bắt đầu.
- Ngày kết thúc, địa chỉ và lý do là tùy chọn.
- Lý do tối đa 255 ký tự.

Với người tạm trú chưa có hồ sơ, chuyển sang luồng tạo hồ sơ cư dân rồi quay lại chọn.

Luồng tạo hồ sơ chưa có hộ cư trú chính phải được đồng bộ trong `api-residents.md` và AC liên quan trước khi sử dụng; không tự gán hộ chính chỉ để vượt validation.

### 11.2. Form cập nhật

- Gọi GET chi tiết trước khi mở form.
- Hiển thị mã/tên cư dân, mã hộ, căn hộ, loại và ngày bắt đầu ở chế độ chỉ đọc.
- Cho sửa ngày kết thúc, địa chỉ và lý do.
- Gửi kèm `version`.
- Lỗi dữ liệu: giữ nội dung nhập để chỉnh.
- Lỗi phiên bản: báo có thay đổi mới và cho tải lại; không tự gửi lại bằng phiên bản mới để ghi đè.

### 11.3. Trạng thái xử lý

- Có loading, saving, lỗi và thử lại.
- Vô hiệu hóa nút lưu khi đang gửi.
- Chỉ báo thành công sau phản hồi backend.
- Sau lưu, cập nhật form/bảng bằng dữ liệu backend trả về hoặc tải lại.
- Tách quyền xem khỏi quyền sửa.
- Giao diện mock phải ghi rõ chưa lưu dữ liệu thật.

## 12. Yêu cầu tích hợp database

| API | Database hiện tại |
|---|---|
| `id` | `id_dang_ky` |
| `residentId` | `id_cu_dan` |
| `householdId` | `id_ho` |
| `recordType` | `loai_dang_ky` |
| `startDate` | `ngay_bat_dau` |
| `endDate` | `ngay_ket_thuc` |
| `locationAddress` | `dia_chi_lien_quan` |
| `reason` | `ly_do` |
| `version` | Cột phiên bản cần bổ sung |
| Người thao tác | Tài khoản trong session và nhật ký chung |

Cần thực hiện:

- Bảo đảm đăng ký tạo mới qua API có hộ liên quan.
- Nếu đổi `id_ho` thành NOT NULL, xử lý dữ liệu cũ đang NULL trước khi áp dụng.
- Bổ sung cột phiên bản số nguyên không âm, khởi tạo dữ liệu cũ hợp lệ.
- Cấu hình backend kiểm soát phiên bản nguyên tử.
- Có FK phù hợp và nhật ký tạo/sửa.
- Thống nhất một mô hình dữ liệu giữa Hưng và Kiệt.
- Không tạo hai bộ bảng độc lập cho cùng nghiệp vụ.

## 13. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| TEMP-01 | Tạo tạm trú hợp lệ | Trả `201`, đủ ID và nhãn hiển thị |
| TEMP-02 | Tạo tạm vắng hợp lệ | Gắn đúng hộ và giai đoạn liên quan |
| TEMP-03 | Không có ngày kết thúc | Chấp nhận nếu nghiệp vụ hợp lệ |
| TEMP-04 | Bắt đầu và kết thúc cùng ngày | Chấp nhận |
| TEMP-05 | Kết thúc trước bắt đầu | Trả `400` |
| TEMP-06 | Thiếu hộ hoặc cư dân | Trả `400` |
| TEMP-07 | Đối tượng tham chiếu không tồn tại | Từ chối, không tạo bản ghi |
| TEMP-08 | Lý do vượt 255 ký tự | Trả `400` |
| TEMP-09 | Tạm vắng không phù hợp cư trú | Trả `409` |
| TEMP-10 | Đăng ký cùng người, hộ, loại chồng lấn | Trả `409` |
| TEMP-11 | GET chi tiết | Đủ mã/tên và `version` để mở form |
| TEMP-12 | PUT đúng phiên bản | Lưu và trả phiên bản mới |
| TEMP-13 | PUT thiếu phiên bản | Trả `400` |
| TEMP-14 | Hai người sửa cùng phiên bản | Một người lưu; người còn lại nhận `409` |
| TEMP-15 | Sửa trường không được phép | Trả `400` |
| TEMP-16 | Xem/sửa ID không tồn tại | Trả `404` |
| TEMP-17 | Có quyền đọc, không có quyền sửa | Xem được, sửa bị từ chối |
| TEMP-18 | CSRF không hợp lệ | Tạo/sửa bị từ chối |
| TEMP-19 | Lỗi ghi nhật ký | Rollback cả dữ liệu và phiên bản |
| TEMP-20 | Hai request tạo chồng lấn đồng thời | Không lưu cả hai bản ghi vi phạm |
| TEMP-21 | Lọc theo khoảng ngày | Trả các khoảng giao nhau |
| TEMP-22 | Danh sách rỗng | Trả `200`, `items: []` |
| TEMP-23 | Mở sửa từ lịch sử tạm trú/vắng | `eventId` dùng đúng làm ID đăng ký |
| TEMP-24 | Cư dân đổi hộ sau đăng ký | Đăng ký cũ giữ hộ liên quan đã lưu |

## 14. Phần chưa thiết kế trong tài liệu

- Hủy đăng ký.
- Đổi cư dân, hộ, loại hoặc ngày bắt đầu của bản ghi đã lưu.
- Quy trình điều chỉnh sai sót đặc biệt.
- Quy tắc xung đột đầy đủ giữa các hộ hoặc loại đăng ký khác nhau.

Nghiệp vụ chuyển đi phải phối hợp xử lý đăng ký tạm vắng đang tồn tại. Không được làm lịch sử mâu thuẫn một cách âm thầm; nhóm cần quy định việc kết thúc, điều chỉnh hoặc từ chối thao tác trong thiết kế liên quan.

## 15. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/temporary-residences` | Tạo đăng ký |
| `GET` | `/api/temporary-residences` | Tra cứu danh sách toàn hệ thống theo quyền |
| `GET` | `/api/temporary-residences/{registrationId}` | Xem chi tiết |
| `PUT` | `/api/temporary-residences/{registrationId}` | Cập nhật thông tin được phép sửa |

Các endpoint lịch sử thuộc `api-search.md` tiếp tục được sử dụng để tra cứu theo hộ và cư dân.

Tài liệu mô tả hợp đồng API, không xác nhận endpoint hoặc thay đổi schema đã được triển khai và kiểm thử hoàn tất.
