# US-11 — Triển khai backend đóng góp tự nguyện và bàn giao frontend

- Nhánh: `feature/voluntary-contributions`.
- Hợp đồng tham chiếu: `docs/design/api-voluntary-contributions.md` trên nhánh `docs/api`.
- Kiểm thử trên MySQL riêng: 20/12/2026.
- Tài liệu này mô tả code đã triển khai; không thay thế hợp đồng thiết kế.

## 1. API và phân quyền

| Method | Endpoint | Quyền |
| --- | --- | --- |
| POST | `/api/voluntary-contributions` | `PAYMENT_RECORD` |
| GET | `/api/voluntary-contributions` | `PAYMENT_RECORD` hoặc `REPORT_VIEW` |
| GET | `/api/voluntary-contributions/{contributionId}` | `PAYMENT_RECORD` hoặc `REPORT_VIEW` |

Sử dụng session đăng nhập hiện có; gửi cookie phiên. Sau đăng nhập lấy lại CSRF token qua `GET /api/auth/csrf`; với POST, gửi header có tên `headerName` và giá trị `token` từ response. Với frontend khác origin, dùng cấu hình CORS của hệ thống và gửi credentials theo quy ước auth.

## 2. Ghi nhận đóng góp

```http
POST /api/voluntary-contributions
Content-Type: application/json
Idempotency-Key: 7ea6c133-0c91-4699-95bf-e3f6c3e6bb24
X-XSRF-TOKEN: <token nếu headerName là X-XSRF-TOKEN>
```

Body:

```json
{
  "householdId": 1,
  "feeId": 2,
  "periodId": 3,
  "amount": 100000,
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng góp quỹ khuyến học"
}
```

| Trường | Quy tắc |
| --- | --- |
| householdId | ID số nguyên dương của hộ đang hoạt động. |
| feeId | ID số nguyên dương của khoản tự nguyện đang hoạt động. |
| periodId | ID số nguyên dương của đợt thuộc khoản, trạng thái OPEN. |
| amount | JSON number, nguyên đồng dương, tối đa 9999999999999. Chấp nhận 100000 và 100000.00; không làm tròn. |
| paymentMethod | CASH, BANK_TRANSFER hoặc OTHER. |
| referenceCode | Không bắt buộc; null hoặc tối đa 80 ký tự sau trim. |
| note | Không bắt buộc; null hoặc tối đa 255 ký tự sau trim. |

Không gửi requestId trong body, không tự gửi người thu, thời gian thu, status hoặc receivableId. Backend lấy người thu từ session. ID trên ví dụ dùng cho seed; trên giao diện phải chọn ID thật.

### Response tạo mới / replay / chi tiết

- 201: giao dịch mới.
- 200: replay cùng thao tác; trả lại ID cũ và trạng thái hiện tại, kể cả CANCELLED.
- GET detail: 200 nếu tìm thấy đóng góp.

Ví dụ minh họa response (nhãn và ID thực tế phụ thuộc dữ liệu):

```json
{
  "id": 5,
  "transactionCode": "GD-TN-7ea6c1330c91469995bfe3f6c3e6bb24",
  "householdId": 1,
  "householdCode": "HD0001",
  "apartmentCode": "A101",
  "feeId": 2,
  "feeName": "Quỹ khuyến học",
  "periodId": 3,
  "periodName": "Đợt tháng 12",
  "amount": 100000,
  "currency": "VND",
  "paymentMethod": "CASH",
  "referenceCode": null,
  "note": "Đóng góp quỹ khuyến học",
  "collectedAt": "2026-12-20T19:00:00+07:00",
  "collectedBy": {
    "id": 1,
    "username": "admin",
    "fullName": "Quản trị viên BlueMoon"
  },
  "status": "VALID",
  "cancellation": null
}
```

Nếu đã hủy: status = CANCELLED và cancellation có cấu trúc gồm cancelledAt, cancelledBy (id, username, fullName), reason.

### Chống ghi trùng

- Tạo một khóa UUID mới cho mỗi lần đóng góp mới, dùng `crypto.randomUUID()` hoặc cơ chế sinh UUID tương đương.
- Chỉ tạo khóa khi chuẩn bị thao tác mới. Nếu mạng lỗi, timeout hoặc chưa xác định kết quả, giữ nguyên cả khóa và body để retry.
- Khóa tối đa 80 ký tự ASCII chữ, số, dấu gạch ngang hoặc gạch dưới. UUID được chuẩn hóa chữ thường để thống nhất với POST thu bắt buộc; khóa ASCII không phải UUID giữ nguyên hoa/thường.
- Cùng khóa, cùng người thu và nội dung đã chuẩn hóa: 200, không ghi thêm giao dịch hoặc audit.
- Cùng khóa nhưng khác người thu, nội dung hay loại giao dịch: 409. Không tự phát sinh khóa mới để vượt qua lỗi khi chưa kiểm tra giao dịch trước.
- Tự nguyện nhận header Idempotency-Key; thu bắt buộc vẫn nhận requestId trong body. Cả hai dùng UNIQUE request_id toàn bảng; API bắt buộc vẫn sử dụng mã lỗi IDEMPOTENCY_CONFLICT hiện có.

## 3. Danh sách và chi tiết

Ví dụ:

```http
GET /api/voluntary-contributions?householdId=1&feeId=2&periodId=3&status=VALID&page=0&size=20
GET /api/voluntary-contributions/5
```

| Tham số lọc | Quy tắc |
| --- | --- |
| householdId, feeId, periodId | Tùy chọn, ID nguyên dương. |
| status | VALID hoặc CANCELLED; bỏ trống nếu lấy tất cả. |
| fromDate, toDate | YYYY-MM-DD, bao gồm hai đầu theo ngày thu; fromDate <= toDate. |
| page | Bắt đầu từ 0, mặc định 0. |
| size | 1–100, mặc định 20. |

Dữ liệu sắp xếp theo collectedAt giảm dần, sau đó id giảm dần. Response danh sách:

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

Mỗi item có các trường như response chi tiết ngoại trừ referenceCode, note, cancellation. Dùng GET chi tiết khi cần ba trường này. Bộ lọc không có dữ liệu hoặc trang vượt giới hạn trả 200 với items rỗng. ID thuộc giao dịch bắt buộc trả 404 khi gọi GET chi tiết tự nguyện. Hộ, khoản hay đợt ngừng hoạt động không làm mất lịch sử đã thu.

## 4. Bảng mã lỗi

Response lỗi chung: `{"code":"VALIDATION_ERROR","message":"...","fieldErrors":{"amount":"..."}}`. Frontend đọc code và fieldErrors; hiển thị message phù hợp.

| HTTP | code | Ý nghĩa |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | Body, khóa hoặc bộ lọc sai; xem fieldErrors. |
| 400 | IDEMPOTENCY_KEY_REQUIRED | Thiếu khóa. |
| 400 | INVALID_HOUSEHOLD_REFERENCE | Hộ không tồn tại. |
| 400 | INVALID_FEE_REFERENCE | Khoản không tồn tại. |
| 400 | FEE_NOT_VOLUNTARY | Khoản không thuộc loại tự nguyện. |
| 400 | INVALID_PERIOD_REFERENCE | Đợt không tồn tại hoặc không thuộc khoản. |
| 401 | UNAUTHENTICATED | Chưa đăng nhập / phiên không hợp lệ. |
| 403 | FORBIDDEN | Không có quyền. |
| 403 | CSRF_INVALID | CSRF token không hợp lệ. |
| 404 | VOLUNTARY_CONTRIBUTION_NOT_FOUND | Không tìm thấy giao dịch tự nguyện. |
| 409 | HOUSEHOLD_INACTIVE | Hộ không hoạt động. |
| 409 | FEE_INACTIVE | Khoản không hoạt động. |
| 409 | CONTRIBUTION_PERIOD_NOT_OPEN | Đợt không OPEN. |
| 409 | IDEMPOTENCY_KEY_CONFLICT | Khóa đã dùng cho thao tác khác. |
| 409 | REQUEST_IN_PROGRESS | Chưa xác định kết quả, retry cùng khóa và body. |
| 500 | INTERNAL_ERROR | Lỗi nội bộ, không được coi là giao dịch thành công. |

## 5. Tích hợp API dùng chung

- Dropdown hộ: dùng API danh sách hộ theo hợp đồng api-search.md; chỉ cho chọn hộ đang hoạt động.
- Dropdown khoản tự nguyện: `GET /api/fees?type=VOLUNTARY&active=true&page=0&size=20`.
- Dropdown đợt: `GET /api/fees/{feeId}/periods?status=OPEN&page=0&size=20`.
- Khi đổi khoản thu, xóa đợt đang chọn và tải lại danh sách đợt. Hỗ trợ phân trang dropdown.
- Hủy: `POST /api/transactions/{transactionId}/cancellations`, body `{"reason":"Lý do hủy"}`, quyền PAYMENT_CANCEL.
- Biên nhận: `GET /api/transactions/{transactionId}/receipt`, dùng ID giao dịch trả về từ POST hoặc GET. Tự nguyện không có receivableSummary.

Các API dropdown và biên nhận được triển khai ở các nhánh chung trước đó, cần ghép phiên bản tương ứng vào nhánh tích hợp. Không tạo endpoint hủy/biên nhận riêng cho tự nguyện.

## 6. Thiết kế backend đã triển khai

- Thêm VoluntaryContributionController, CreateVoluntaryContributionRequest, VoluntaryContributionService, VoluntaryContributionQueries.
- Tái sử dụng PaymentTransaction và PaymentTransactionRepository, AuditLogService và module hủy hiện có.
- Lưu giao dịch vào giao_dich_thu với id_khoan_phai_thu NULL; không tạo công nợ và không làm thay đổi số tiền đã thu bắt buộc.
- Kiểm tra trạng thái trong transaction với khóa chia sẻ theo thứ tự khoản → đợt → hộ; xử lý duplicate request_id bằng đọc lại giao dịch trong transaction mới sau rollback.
- Giao dịch và audit thực hiện nguyên tử; replay không ghi lại audit. Tiền dùng BigDecimal từ JSON.
- Đọc lịch sử bằng JOIN và phân trang; đọc trạng thái hủy từ huy_giao_dich.
- PaymentService thêm điều kiện nhận diện giao dịch bắt buộc trong replay; giữ API requestId body và mã lỗi cũ.

Không sửa schema, không thêm bảng, không thay đổi chức năng hủy, không đổi hợp đồng API bắt buộc.

## 7. Kết quả kiểm thử ngày 20/12/2026

Kiểm thử do Thăng thực hiện trên máy cá nhân, database thử nghiệm riêng. Log Maven báo Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 (một phương thức JUnit chứa 34 kiểm tra logic).

| Nhóm ca kiểm thử | Kết quả |
| --- | --- |
| Maven — 34 kiểm tra logic | PASS |
| Session / quyền / CSRF | PASS |
| Tạo đóng góp, nhiều lần đóng, tiền lẻ/âm/0/quá giới hạn | PASS |
| Tham chiếu sai, hộ/khoản ngừng, đợt không OPEN | PASS |
| Replay, nội dung/người thu khác, khóa dùng chéo | PASS |
| Hai request đồng thời cùng khóa; tổng tiền và bộ đếm bắt buộc | PASS |
| Audit lỗi chủ động (500) và rollback thực tế | PASS |
| GET danh sách/chi tiết, bộ lọc, phân trang | PASS |
| Hủy giao dịch, replay đã hủy, không cho hủy lần hai | PASS |
| Biên nhận dùng chung | Chưa chạy; cần ghép nhánh financial-documents và các GET liên quan. |

Lệnh tại thư mục backend:

```powershell
.\mvnw.cmd -Dtest=VoluntaryContributionValidationTest test
python scripts/test_us11.py --db bluemoon_test --confirm-disposable-db
```

Script yêu cầu backend đang chạy trên cùng database kiểm thử và mysql CLI đã cấu hình. Nhập mật khẩu seed khi được hỏi; không commit mật khẩu. Test tích hợp tạo giao dịch thật trong database thử nghiệm, không xóa các giao dịch đó. Tuyệt đối không chạy trên DB chung/production.

Sau khi ghép các API chứng từ, dùng database test mới và chạy thêm:

```powershell
python scripts/test_us11.py --db bluemoon_test --confirm-disposable-db --with-documents
```

Lần chạy đã có log PASS tất cả các assertion tích hợp không kèm --with-documents. Chưa xác nhận kết quả receipt trên bản chạy thực tế.

## 8. Bàn giao

Kiệt có thể nối ba API ở mục 1, tuân thủ quy tắc khóa và quyền ở mục 2–4. Các API chung cần có ở nhánh tích hợp theo mục 5. Khi hoàn tất tích hợp cần chạy kiểm thử biên nhận và các luồng UI để xác nhận đồng bộ hợp đồng.
