# BlueMoon · Tra cứu tài chính và in chứng từ

Đăng nhập trước khi gọi API. Nếu frontend khác origin, dùng `credentials: 'include'` khi gọi `fetch`. Xem [JSON mẫu](./examples.json) theo từng đường dẫn, bỏ tiền tố `/api/` khi tra trong file.

## Danh sách

Cả hai GET hỗ trợ `householdId`, `feeId`, `periodId`, `page` (mặc định 0) và `size` (mặc định 20, tối đa 100). Đọc dữ liệu từ `items` và phân trang bằng `totalPages`.

| GET | Bộ lọc bổ sung |
| --- | --- |
| `/api/receivables` | `paymentStatus` (UNPAID, PARTIALLY_PAID, PAID, OVERPAID), `outstandingOnly`, `overdueOnly` |
| `/api/transactions` | `keyword` tìm mã giao dịch, `receivableId`, `feeType` (MANDATORY, VOLUNTARY), `status` (VALID, CANCELLED), `fromDate`, `toDate` theo ngày thu tại Việt Nam (YYYY-MM-DD) |

## Mở và in chứng từ

Lấy `items[].id` từ danh sách tương ứng. Mỗi lần in, gọi lại GET rồi dùng chức năng in của trình duyệt.

- **Thông báo** — `GET /api/receivables/{receivableId}/notice`. Dùng `calculation`, `amountDue` và `dueDate` đã chốt khi lập khoản phải thu.
- **Biên nhận** — `GET /api/transactions/{transactionId}/receipt`. Hiển thị `amount` và `amountInWords`. Nếu `transactionStatus = CANCELLED`, ghi rõ **ĐÃ HỦY**. Số dư trong `receivableSummary` tính tại `balanceAsOf`. Ẩn phần công nợ khi giá trị này là `null`.

## Kiểm thử

Đã thử trên MySQL 8.4.9 riêng với schema nhóm và phiên đăng nhập thật. Với khoản phải thu số 2, số còn thiếu từ 700.000 đồng giảm còn 574.985 đồng sau khi thu 125.015 đồng, rồi trở về 700.000 đồng sau khi hủy. Lần thử này ghi và hủy bằng SQL. Cần đối chiếu lại với API POST trên môi trường chung.
