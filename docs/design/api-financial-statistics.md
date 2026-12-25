# API thống kê tài chính — US-16

## 1. Mục đích

Tra cứu tình hình thu phí theo hộ gia đình, khoản thu hoặc kỳ thu.

Kết quả gồm:
- Phí bắt buộc: tổng phải thu, đã thu hợp lệ và còn thiếu.
- Đóng góp tự nguyện: tổng tiền hợp lệ, hiển thị riêng.

Không cộng giao dịch đã hủy vào tổng tiền đã thu.

## 2. Phương thức và quyền truy cập

GET /api/financial-statistics

Yêu cầu:
- Có phiên đăng nhập hợp lệ.
- Có quyền REPORT_VIEW.
- Gửi cookie phiên theo thiết kế xác thực chung.

Theo ma trận quyền hiện tại, ADMIN và FEE_COLLECTOR được thực hiện.

Đây là API chỉ đọc; không yêu cầu CSRF token cho phương thức GET.

## 3. Tham số đầu vào

| Tham số | Kiểu | Bắt buộc | Ý nghĩa |
| --- | --- | --- | --- |
| householdId | Số nguyên dương | Không | Lọc theo hộ gia đình |
| feeId | Số nguyên dương | Không | Lọc theo khoản thu |
| periodId | Số nguyên dương | Không | Lọc theo kỳ hoặc đợt thu |

Quy định:
- Không truyền bộ lọc thì thống kê toàn bộ dữ liệu trong phạm vi được phép.
- Truyền nhiều bộ lọc thì áp dụng đồng thời.
- Tham số sai định dạng hoặc không dương trả 400.
- Bộ lọc đúng định dạng nhưng không có dữ liệu phù hợp trả 200 với các tổng bằng 0.
- Các bộ lọc mâu thuẫn nhưng đúng định dạng cũng trả các tổng bằng 0.
- Không phân trang vì kết quả là một đối tượng tổng hợp.

Ví dụ:

GET /api/financial-statistics?householdId=1

GET /api/financial-statistics?feeId=1&periodId=2

GET /api/financial-statistics?householdId=1&feeId=1&periodId=2

## 4. Quy tắc xử lý

### 4.1. Phí bắt buộc

Chỉ tổng hợp các khoản phải thu bắt buộc phù hợp bộ lọc.

- amountDue: tổng số tiền phải thu đã lập.
- paidAmount: tổng số tiền đã thu hợp lệ của các khoản phải thu đó.
- remainingAmount: amountDue - paidAmount.

Số phải thu lấy từ snapshot đã lưu trong khoan_phai_thu; không tính lại theo diện tích hoặc đơn giá hiện tại.

Giao dịch đã hủy không được tính vào paidAmount.

Không loại bỏ khoản phải thu chỉ vì hộ hoặc khoản thu hiện không còn hoạt động, hoặc kỳ thu đã kết thúc.

### 4.2. Đóng góp tự nguyện

Chỉ tổng hợp giao dịch thuộc khoản thu tự nguyện, phù hợp bộ lọc và chưa bị hủy.

- totalAmount: tổng tiền đóng góp hợp lệ.
- Không tính số phải thu hoặc số còn thiếu cho đóng góp tự nguyện.
- Không cộng đóng góp tự nguyện vào paidAmount của phí bắt buộc.

### 4.3. Phạm vi thống kê

- Nếu lọc khoản thu bắt buộc, phần tự nguyện bằng 0.
- Nếu lọc khoản thu tự nguyện, các tổng bắt buộc bằng 0.
- Tương tự khi lọc một kỳ hoặc đợt chỉ thuộc một loại khoản thu.
- Tổng hợp toàn bộ dữ liệu phù hợp bộ lọc, không cộng từ một trang của API danh sách.
- Không lọc theo ngày thu trong phạm vi US-16 này.

### 4.4. Tính nhất quán

Các tổng phải được đọc từ cùng một snapshot dữ liệu nhất quán.

API không tạo giao dịch, không cập nhật bộ đếm và không thay đổi dữ liệu nghiệp vụ.

## 5. Kết quả thành công

Trả 200 OK.

Ví dụ:

{
  "mandatory": {
    "amountDue": 700000,
    "paidAmount": 300000,
    "remainingAmount": 400000
  },
  "voluntary": {
    "totalAmount": 100000
  },
  "currency": "VND"
}

Quy định:
- Các trường tiền trả về dưới dạng số JSON.
- Không có dữ liệu thì trả 0, không trả null.
- currency luôn là VND.
- Backend sử dụng BigDecimal để xử lý tiền.
- Không làm tròn hoặc cắt bỏ phần thập phân của dữ liệu đã lưu khi tổng hợp.

## 6. Xử lý lỗi

Sử dụng cấu trúc lỗi chung của backend.

| HTTP | Mã lỗi | Tình huống |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | Tham số không hợp lệ |
| 401 | UNAUTHENTICATED | Phiên không hợp lệ |
| 403 | FORBIDDEN | Không có quyền REPORT_VIEW |
| 500 | INTERNAL_ERROR | Lỗi ngoài dự kiến |

Ví dụ:

{
  "code": "VALIDATION_ERROR",
  "message": "Tham số thống kê chưa hợp lệ.",
  "fieldErrors": {
    "householdId": "ID hộ gia đình phải là số nguyên dương."
  }
}

Không trả SQL hoặc stack trace trong response.

## 7. Đối chiếu database

| Dữ liệu | Nguồn |
| --- | --- |
| Khoản phải thu và số tiền snapshot | khoan_phai_thu |
| Đã thu hợp lệ và còn thiếu | v_tong_hop_khoan_phai_thu hoặc truy vấn tương đương |
| Giao dịch đóng góp tự nguyện | giao_dich_thu kết hợp khoan_thu |
| Trạng thái hủy | huy_giao_dich hoặc v_giao_dich_thu |

Yêu cầu triển khai:
- Tổng hợp tại database.
- Tránh JOIN làm nhân bản khoản phải thu hoặc giao dịch.
- Tổng hợp phí bắt buộc và đóng góp tự nguyện riêng trước khi ghép response.
- Dùng COALESCE hoặc xử lý tương đương để trả 0 khi không có dữ liệu.
- Không ghi trực tiếp vào so_tien_da_thu_noi_bo.

## 8. Hướng dẫn frontend

- Cho phép lọc theo hộ, khoản thu và kỳ hoặc đợt.
- Khi chọn khoản thu, chỉ nạp kỳ hoặc đợt thuộc khoản đó.
- Khi đổi khoản thu, xóa lựa chọn kỳ cũ.
- Hiển thị phí bắt buộc và đóng góp tự nguyện ở hai phần riêng.
- Sau khi lập khoản phải thu, ghi thu hoặc hủy giao dịch thành công, tải lại thống kê khi cần.
- Không tự cộng các dòng của một trang danh sách để thay cho API thống kê.

## 9. Tiêu chí kiểm thử

- Phải thu 700.000 đồng, đã thu hợp lệ 300.000 đồng: còn thiếu 400.000 đồng.
- Có đóng góp tự nguyện hợp lệ 100.000 đồng: hiển thị riêng 100.000 đồng.
- Lọc theo hộ, khoản thu, kỳ hoặc kết hợp các bộ lọc trả đúng phạm vi.
- Giao dịch đã hủy không được cộng vào tổng thu bắt buộc hoặc tự nguyện.
- Khoản phải thu chưa có giao dịch vẫn được tính vào tổng phải thu.
- Không có dữ liệu phù hợp trả các tổng bằng 0.
- Sai tham số trả 400; chưa đăng nhập trả 401; thiếu quyền trả 403.
