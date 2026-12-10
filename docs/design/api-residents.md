# Thiết kế API quản lý hồ sơ cư dân

## 1. Mục đích và phạm vi

Tài liệu mô tả API thuộc **US-05 — Thêm và cập nhật hồ sơ cư dân**:

- Tạo hồ sơ nhân thân.
- Tạo hồ sơ kèm liên kết hộ cư trú chính nếu có.
- Cập nhật họ tên và quan hệ với chủ hộ.
- Hỗ trợ tạo hồ sơ cho người tạm trú trước khi đăng ký US-07.

Hồ sơ nhân thân được lưu độc lập với các giai đoạn cư trú và đăng ký tạm trú/tạm vắng.

**Trạng thái:** hợp đồng thiết kế đã điều chỉnh để hỗ trợ người chưa có hộ cư trú chính. AC liên quan và thiết kế database phải được cập nhật đồng bộ trước khi tích hợp.

## 2. Căn cứ yêu cầu

| Mã | Nội dung áp dụng |
|---|---|
| US-05 | Thêm và cập nhật hồ sơ cư dân |
| US-04 | Hộ gia đình được tham chiếu phải tồn tại |
| US-06 | Ghi nhận chuyển đến/chuyển đi và giữ lịch sử |
| US-07 | Đăng ký tạm trú/tạm vắng từ hồ sơ đã có |
| US-15 | Tra cứu hồ sơ và lịch sử |
| NFR-002 | Xác thực và phân quyền tại backend |
| NFR-005 | Ghi nhật ký thao tác |
| NFR-007 | Thông báo tiếng Việt rõ ràng |

## 3. Phân biệt các loại dữ liệu

| Dữ liệu | Ý nghĩa |
|---|---|
| Hồ sơ cư dân | Thông tin định danh, họ tên của một người |
| Hộ cư trú chính | Hộ liên kết với người đó theo giai đoạn cư trú chính |
| Hộ tiếp nhận tạm trú | Hộ gắn với một đăng ký tạm trú thuộc US-07 |
| Quan hệ với chủ hộ | Quan hệ trong hộ cư trú chính đang được biểu diễn |

Các nguyên tắc:

- Một người có thể có hồ sơ nhưng chưa có hộ cư trú chính.
- Đăng ký tạm trú không tự tạo liên kết cư trú chính.
- Không tạo thêm hồ sơ chỉ vì người đó đổi hộ hoặc quay lại tạm trú.
- Hồ sơ vẫn được giữ sau khi người đó chuyển đi.
- Trường `householdId = null` không đủ để kết luận người đó đang tạm trú hoặc đã chuyển đi; cần xem dữ liệu cư trú và đăng ký liên quan.

## 4. Quy ước chung

### 4.1. Dữ liệu

- Đường dẫn bắt đầu bằng `/api`.
- Request và response sử dụng JSON.
- Tên trường sử dụng `camelCase`.
- ID là số nguyên lớn hơn `0`.
- Mã và họ tên được trim đầu/cuối.
- Chuỗi chỉ chứa khoảng trắng được coi là rỗng.
- Backend trả DTO, không trả trực tiếp toàn bộ Entity.

### 4.2. Quyền

| Thao tác | Quyền |
|---|---|
| Thêm/cập nhật hồ sơ | `HOUSEHOLD_WRITE` |
| Xem và tra cứu | `HOUSEHOLD_READ` |

Các request thay đổi dữ liệu yêu cầu phiên hợp lệ và CSRF token theo hợp đồng xác thực chung.

Người thao tác được lấy từ phiên đăng nhập.

### 4.3. Hộ và quan hệ với chủ hộ

Hai trường phải tuân theo một trong hai trường hợp:

| `householdId` | `relationshipToHead` | Kết quả |
|---|---|---|
| `null` | `null` | Hợp lệ: chưa có hộ cư trú chính |
| ID hộ hợp lệ | Quan hệ hợp lệ | Hợp lệ: có liên kết hộ |
| `null` | Có quan hệ | Không hợp lệ |
| Có ID hộ | `null` hoặc rỗng | Không hợp lệ |

Request tạo phải có cả hai trường; dùng `null` để biểu diễn chưa có liên kết, không dùng số 0 hoặc chuỗi rỗng.

### 4.4. Danh mục quan hệ

| Giá trị API | Ý nghĩa |
|---|---|
| `CHU_HO` | Chủ hộ |
| `VO_CHONG` | Vợ/chồng |
| `CON` | Con |
| `CHA_ME` | Cha/mẹ |
| `ANH_CHI_EM` | Anh/chị/em |
| `KHAC` | Quan hệ khác |

Frontend hiển thị nhãn tiếng Việt, gửi mã quan hệ theo bảng trên.

## 5. API tạo hồ sơ cư dân

### 5.1. Endpoint

```http
POST /api/residents
Content-Type: application/json
```

### 5.2. Trường hợp có hộ cư trú chính

```json
{
  "residentCode": "CD-001",
  "fullName": "Nguyễn Văn An",
  "householdId": 101,
  "relationshipToHead": "CON"
}
```

### 5.3. Trường hợp chưa có hộ cư trú chính

```json
{
  "residentCode": "CD-002",
  "fullName": "Trần Thị Bình",
  "householdId": null,
  "relationshipToHead": null
}
```

Trường hợp này sử dụng được khi tạo hồ sơ cho người sẽ đăng ký tạm trú. Nó cũng có thể phục vụ hồ sơ nhân thân chưa được liên kết hộ.

### 5.4. Kiểm tra đầu vào

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `residentCode` | Có | Không rỗng, tối đa 30 ký tự, duy nhất |
| `fullName` | Có | Không rỗng, tối đa 120 ký tự, hỗ trợ tiếng Việt |
| `householdId` | Phải có trường | `null` hoặc ID hộ tồn tại |
| `relationshipToHead` | Phải có trường | `null` hoặc mã quan hệ hợp lệ; nhất quán với hộ |

Các trường hồ sơ mở rộng như ngày sinh, số định danh và điện thoại chưa nằm trong request tối thiểu này. Nếu bổ sung, cần cập nhật hợp đồng trước khi frontend sử dụng.

### 5.5. Luồng xử lý

1. Kiểm tra phiên, quyền và CSRF.
2. Kiểm tra dữ liệu và mã cư dân duy nhất.
3. Kiểm tra cặp hộ–quan hệ.
4. Tạo hồ sơ nhân thân.
5. Nếu có hộ, tạo liên kết cư trú ban đầu theo quy tắc chung.
6. Ghi nhật ký.
7. Commit và trả hồ sơ.

Các bước lưu hồ sơ, liên kết và nhật ký phải nằm trong cùng transaction.

Nếu không có hộ:

- Chỉ tạo hồ sơ nhân thân.
- Không tạo dòng cư trú chính.
- Không tạo đăng ký tạm trú/tạm vắng.
- Không tạo tài khoản đăng nhập.

Nếu có hộ, ngày bắt đầu liên kết ban đầu phải tuân theo quy tắc dữ liệu khởi tạo đã được nhóm chốt. Không tự lấy ngày tạo hồ sơ làm ngày chuyển đến thực tế khi chưa có quyết định nghiệp vụ.

### 5.6. Không tạo trùng người

Mã cư dân có UNIQUE tại database.

Trước khi tạo hồ sơ, frontend hỗ trợ tra cứu hồ sơ đã có. Không dùng họ tên làm khóa duy nhất vì nhiều người có thể trùng tên.

Nếu người đó đã có hồ sơ, sử dụng hồ sơ cũ cho các nghiệp vụ cư trú tiếp theo.

### 5.7. Response có hộ

```http
201 Created
```

```json
{
  "id": 501,
  "residentCode": "CD-001",
  "fullName": "Nguyễn Văn An",
  "householdId": 101,
  "householdCode": "HO-001",
  "relationshipToHead": "CON"
}
```

### 5.8. Response chưa có hộ

```http
201 Created
```

```json
{
  "id": 502,
  "residentCode": "CD-002",
  "fullName": "Trần Thị Bình",
  "householdId": null,
  "householdCode": null,
  "relationshipToHead": null
}
```

## 6. API cập nhật hồ sơ cư dân

### 6.1. Endpoint

```http
PUT /api/residents/{residentId}
Content-Type: application/json
```

### 6.2. Phạm vi

Cho phép cập nhật:

- Họ tên.
- Quan hệ với chủ hộ trong hộ cư trú chính hiện tại, nếu có.

Không cho cập nhật qua endpoint này:

- ID hoặc mã cư dân.
- Hộ cư trú chính.
- Ngày chuyển đến/chuyển đi.
- Dữ liệu đăng ký tạm trú/tạm vắng.

Việc chuyển hộ hoặc thiết lập cư trú chính sau khi tạo hồ sơ không có hộ được thực hiện qua nghiệp vụ US-06.

### 6.3. Request có hộ hiện tại

```json
{
  "fullName": "Nguyễn Văn An",
  "relationshipToHead": "CON"
}
```

### 6.4. Request chưa có hộ hiện tại

```json
{
  "fullName": "Trần Thị Bình",
  "relationshipToHead": null
}
```

Hai trường đều phải xuất hiện. Backend kiểm tra quan hệ theo dữ liệu cư trú mới nhất:

- Có hộ hiện tại: quan hệ phải hợp lệ và không rỗng.
- Không có hộ hiện tại: quan hệ phải là `null`.

Không nhận `householdId` trong request cập nhật.

### 6.5. Thay đổi quan hệ và chủ hộ

- Sửa quan hệ trong cùng hộ không được tạo giả sự kiện chuyển đi/chuyển đến.
- Nếu tác động đến người giữ vai trò chủ hộ, phải kiểm tra tính nhất quán toàn hộ.
- Không cho tạo hai chủ hộ hiện tại.
- Không âm thầm bỏ chủ hộ hiện tại khi chưa có quy trình thay thế phù hợp.
- Thay đổi phải có nhật ký giá trị trước và sau.

Nếu yêu cầu cập nhật cần đổi chủ hộ nhưng chưa đáp ứng quy trình đã chốt, trả lỗi xung đột và hướng dẫn người dùng thực hiện đúng quy trình.

Thiết kế lưu lịch sử quan hệ/chủ hộ phải được Hưng đối chiếu trước khi triển khai phần cập nhật này.

### 6.6. Luồng xử lý

1. Kiểm tra xác thực, quyền và CSRF.
2. Tìm hồ sơ.
3. Đọc liên kết hộ hiện tại.
4. Kiểm tra dữ liệu và quy tắc quan hệ/chủ hộ.
5. Cập nhật hồ sơ và dữ liệu liên quan.
6. Ghi nhật ký.
7. Commit và trả kết quả.

Backend cần kiểm soát trường hợp hộ hoặc chủ hộ thay đổi đồng thời, tránh kiểm tra trên dữ liệu cũ rồi ghi sai quan hệ.

### 6.7. Response

Trả `200 OK` với cấu trúc hồ sơ như response tạo.

Hộ hiện tại và mã cư dân được giữ nguyên bởi thao tác này.

## 7. Luồng người tạm trú chưa có hồ sơ

1. Nhân sự tra cứu xem người đó đã có hồ sơ chưa.
2. Nếu đã có, chọn hồ sơ hiện có.
3. Nếu chưa có, tạo qua `POST /api/residents` với:
   - `householdId = null`.
   - `relationshipToHead = null`.
4. Backend trả `residentId`.
5. Frontend quay lại form US-07, chọn hồ sơ vừa tạo.
6. Chọn hộ tiếp nhận và lưu đăng ký tạm trú.

Hộ tiếp nhận chỉ được lưu trong đăng ký tạm trú, không tự trở thành hộ cư trú chính.

Tạo hồ sơ và tạo đăng ký là hai request độc lập:

- Nếu bước đăng ký thất bại, hồ sơ đã tạo vẫn tồn tại.
- Frontend giữ ID để thử lại, không tạo thêm người mới.
- Không hiển thị đã đăng ký tạm trú thành công chỉ vì tạo hồ sơ thành công.

## 8. Tra cứu và hiển thị

Các API đọc được mô tả trong `api-search.md`:

```http
GET /api/residents
GET /api/residents/{residentId}
```

Cần đồng bộ các quy tắc:

- Hồ sơ chưa có hộ chính vẫn tra cứu được khi không lọc theo hộ.
- Khi lọc theo hộ cư trú chính, không tự đưa người chỉ tạm trú tại hộ vào danh sách thành viên chính.
- Các trường hộ và quan hệ có thể là `null`.
- Frontend hiển thị “Chưa có hộ cư trú chính” thay vì coi `null` là lỗi.
- Tình trạng tạm trú/tạm vắng được xác định từ đăng ký liên quan.

## 9. Mã lỗi

| HTTP | Mã lỗi | Tình huống |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu trường, sai kiểu, độ dài hoặc enum |
| `400` | `INVALID_HOUSEHOLD_REFERENCE` | Hộ được chọn không tồn tại |
| `401` | `UNAUTHENTICATED` | Phiên không hợp lệ |
| `403` | `FORBIDDEN` | Thiếu quyền |
| `403` | `CSRF_INVALID` | CSRF không hợp lệ |
| `404` | `RESIDENT_NOT_FOUND` | Không tìm thấy hồ sơ để cập nhật |
| `409` | `RESIDENT_CODE_ALREADY_EXISTS` | Trùng mã cư dân |
| `409` | `HOUSEHOLD_HEAD_CONFLICT` | Thay đổi gây xung đột chủ hộ |
| `409` | `RESIDENCE_CONTEXT_CONFLICT` | Dữ liệu không phù hợp liên kết cư trú hiện tại |
| `500` | `INTERNAL_ERROR` | Lỗi ngoài dự kiến |

Ví dụ cặp hộ–quan hệ không hợp lệ:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Thông tin hộ cư trú chính và quan hệ chưa nhất quán.",
  "fieldErrors": {
    "relationshipToHead": "Không chọn quan hệ với chủ hộ khi chưa có hộ cư trú chính."
  }
}
```

Không trả SQL, stack trace hoặc thông tin cấu hình nội bộ.

## 10. Hướng dẫn frontend

### Form tạo

- Cho chọn có hoặc chưa có hộ cư trú chính.
- Nếu có hộ: bắt buộc chọn hộ và quan hệ.
- Nếu chưa có hộ: gửi cả hai trường là `null`.
- Tra cứu hồ sơ cũ trước khi tạo người mới.
- Không dùng hộ tiếp nhận tạm trú để tự điền hộ cư trú chính.

### Form sửa

- Mã cư dân chỉ đọc.
- Hiển thị hộ hiện tại nhưng không cho chuyển hộ qua form sửa hồ sơ.
- Nếu chưa có hộ, trường quan hệ không được chọn.
- Lỗi từ backend phải được hiển thị rõ, giữ dữ liệu nhập để sửa.

### Quay lại đăng ký US-07

Sau khi tạo hồ sơ thành công, giữ `residentId` để chọn người vừa tạo. Nếu đăng ký thất bại, không tạo lại hồ sơ.

## 11. Yêu cầu đồng bộ database

Mô hình của Hưng lưu:

- Hồ sơ trong `cu_dan`.
- Liên kết hộ theo giai đoạn trong `lich_su_cu_tru`.
- Đăng ký tạm trú/tạm vắng trong bảng riêng.

Với hồ sơ chưa có hộ chính:

- Có dòng `cu_dan`.
- Chưa có dòng cư trú chính.
- Chỉ thêm đăng ký tạm trú khi US-07 được lưu thành công.

Không cần thêm cột `id_ho` trực tiếp vào `cu_dan` chỉ để khớp JSON.

Cần kiểm tra trigger hiện tại có cho cập nhật quan hệ đúng quy trình hay không; không giữ trigger cấm sửa quan hệ trong khi API lại cho phép mà thiếu cơ chế thay thế.

## 12. Điều chỉnh Acceptance Criteria liên quan

Điều chỉnh điều kiện tạo hồ sơ:

- Cho phép tạo với mã duy nhất và họ tên hợp lệ khi chưa có hộ chính; hộ và quan hệ cùng để trống.
- Nếu có hộ chính, hộ phải tồn tại và quan hệ phải hợp lệ.
- Từ chối dữ liệu chỉ có một trong hai trường hộ hoặc quan hệ.
- Không tự tạo liên kết cư trú chính từ đăng ký tạm trú.

Giữ các yêu cầu:

- Không trùng mã cư dân.
- Không sửa mã khi cập nhật.
- Kiểm tra quyền và ghi nhật ký.
- Giữ hồ sơ và lịch sử khi chuyển đi.

Cập nhật AC và bảng truy vết liên quan trong bộ tài liệu yêu cầu. Không tạo thêm User Story hoặc RAW chỉ vì điều chỉnh hợp đồng này.

## 13. Tình huống kiểm thử

| Mã | Tình huống | Kết quả mong đợi |
|---|---|---|
| RES-01 | Tạo hồ sơ có hộ và quan hệ hợp lệ | Tạo hồ sơ và liên kết ban đầu |
| RES-02 | Tạo hồ sơ với hộ và quan hệ cùng null | Tạo hồ sơ nhân thân, chưa có liên kết hộ |
| RES-03 | Có hộ nhưng thiếu quan hệ | Trả `400` |
| RES-04 | Không có hộ nhưng gửi quan hệ | Trả `400` |
| RES-05 | Hộ không tồn tại | Trả `400`, không tạo hồ sơ |
| RES-06 | Trùng mã cư dân | Trả `409` |
| RES-07 | Họ tên rỗng hoặc quá dài | Trả `400` |
| RES-08 | Tạo hồ sơ rồi đăng ký tạm trú | Dùng đúng hồ sơ đã tạo |
| RES-09 | Đăng ký tạm trú thất bại sau tạo hồ sơ | Hồ sơ vẫn có; không tạo bản sao khi thử lại |
| RES-10 | Người chỉ tạm trú tại hộ | Không tự thành thành viên cư trú chính |
| RES-11 | Sửa họ tên hợp lệ | Giữ mã và hộ hiện tại |
| RES-12 | Gửi đổi hộ qua PUT hồ sơ | Trả `400` |
| RES-13 | Sửa quan hệ trong cùng hộ | Không tạo giả chuyển đi/chuyển đến |
| RES-14 | Thay đổi gây xung đột chủ hộ | Trả `409`, không lưu dở |
| RES-15 | Hồ sơ chưa có hộ | Tra cứu được, hiển thị trạng thái phù hợp |
| RES-16 | Thiếu quyền hoặc CSRF không hợp lệ | Bị từ chối |
| RES-17 | Lỗi ghi liên kết hoặc nhật ký | Rollback transaction tạo/cập nhật |
| RES-18 | Hai request tạo cùng mã | Chỉ tạo một hồ sơ |

## 14. Tổng hợp endpoint

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/residents` | Tạo hồ sơ, có hoặc chưa có hộ chính |
| `PUT` | `/api/residents/{residentId}` | Cập nhật thông tin được phép sửa |

Các API đọc và tìm kiếm được mô tả trong `api-search.md`.

Tài liệu ghi nhận hợp đồng API, chưa xác nhận endpoint, thay đổi AC hoặc phần tích hợp database đã hoàn tất.
