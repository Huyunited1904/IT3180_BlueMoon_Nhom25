# Kịch bản kiểm thử luồng thu tiền MVP BlueMoon

## 1. Mục đích

Tài liệu xác định các ca kiểm thử cho luồng thu tiền bắt buộc trong MVP:

1. Lập khoản phải thu theo diện tích.
2. Ghi nhận đóng tiền một phần hoặc toàn bộ.
3. Xử lý yêu cầu gửi lại và thao tác đồng thời.
4. In, in lại biên nhận.
5. Hủy giao dịch ghi nhận sai.
6. Tra cứu và thống kê kết quả.
7. Kiểm tra quyền, nhật ký và tính toàn vẹn dữ liệu.

Tài liệu được dùng để kiểm thử tích hợp giữa frontend, backend và MySQL. Một số ca cần gọi API trực tiếp hoặc kiểm tra dữ liệu trong database.

**Trạng thái tài liệu:** thiết kế kiểm thử ban đầu. Chưa có kết quả thực thi.

## 2. Căn cứ và phạm vi

### 2.1. Tài liệu tham chiếu

- User Story và Acceptance Criteria của US-09, US-10, US-13, US-14, US-16.
- NFR-002: xác thực và phân quyền.
- NFR-005: nhật ký thao tác.
- NFR-006: tính nguyên tử khi ghi nhận và hủy giao dịch.
- NFR-007: thông báo tiếng Việt rõ ràng.
- `docs/design/mvp-flow.md`.
- Hợp đồng API tài chính sau khi được nhóm chốt.
- Schema, seed và script kiểm thử database đã được review.

Các ca liên quan khóa request, kiểm soát đồng thời và cách triển khai nhật ký là phần chi tiết hóa thiết kế. Nhóm cần đối chiếu với hợp đồng API chính thức trước khi chạy.

### 2.2. Ngoài phạm vi tài liệu

Tài liệu chưa kiểm thử đầy đủ:

- Cấp tài khoản, chính sách mật khẩu và thu hồi phiên.
- Quản lý hồ sơ cư dân và biến động cư trú.
- Ghi nhận đóng góp tự nguyện.
- Toàn bộ mẫu thông báo thu tiền.
- Hiệu năng, sao lưu và phục hồi.

Các nội dung trên được kiểm thử riêng.

## 3. Quy ước thực hiện

### 3.1. Trạng thái ca kiểm thử

| Trạng thái | Ý nghĩa |
|---|---|
| Chưa chạy | Chưa thực hiện kiểm thử |
| PASS | Đã thực hiện và đạt toàn bộ kết quả mong đợi |
| FAIL | Đã thực hiện nhưng có kết quả không đúng |
| Bị chặn | Chưa thể thực hiện vì thiếu chức năng, dữ liệu hoặc môi trường |

Không đánh dấu PASS chỉ vì đã viết xong ca kiểm thử hoặc đã có giao diện.

### 3.2. Cách ghi nhận kết quả

Mỗi lần chạy cần ghi:

| Thông tin | Giá trị cần điền |
|---|---|
| Ngày kiểm thử | Ngày thực hiện |
| Người kiểm thử | Họ tên |
| Phiên bản | Commit hoặc bản build được kiểm tra |
| Môi trường | Frontend, backend, phiên bản MySQL |
| Dữ liệu | Bộ dữ liệu và điều kiện trước khi chạy |
| Kết quả thực tế | Thông báo, phản hồi API và dữ liệu quan sát được |
| Bằng chứng | Ảnh, response API, kết quả truy vấn hoặc mã lỗi |
| Kết luận | PASS / FAIL / Bị chặn |

Nếu FAIL, ghi rõ bước lỗi và liên kết issue nếu có.

### 3.3. Nguyên tắc dữ liệu

- Chỉ thực hiện trên môi trường kiểm thử.
- Mỗi ca sử dụng dữ liệu được chuẩn bị riêng, trừ khi ghi rõ chạy tiếp ca trước.
- Tải lại dữ liệu từ backend sau thao tác; không chỉ nhìn thông báo trên giao diện.
- Kiểm tra số giao dịch và số tiền khi có yêu cầu bảo toàn dữ liệu.
- Các ID nội bộ được lấy từ seed thực tế, không giả định luôn là `1`, `101` hoặc `501`.
- Khôi phục dữ liệu giữa các ca bằng quy trình reset bộ dữ liệu kiểm thử đã thống nhất.

Một số bảng có trigger cấm xóa hoặc sửa dữ liệu lịch sử, vì vậy không dùng thao tác xóa tùy tiện để chuẩn bị ca tiếp theo.

## 4. Bộ dữ liệu và trạng thái chuẩn

### 4.1. Dữ liệu minh họa

| Thông tin | Giá trị |
|---|---|
| Mã hộ | HO-001 |
| Căn hộ | A1201 |
| Trạng thái hộ | Đang hoạt động |
| Diện tích | 70 m² |
| Khoản thu | Phí quản lý bắt buộc |
| Kỳ thu | Tháng 11/2026 |
| Đơn giá | 10.000 đồng/m² |
| Hạn đóng | Theo kỳ thu đã được chuẩn bị |
| Số phải thu | 700.000 đồng |

Mã hiển thị có thể thay bằng mã trong seed chung. Các giá trị tiền phải giữ thống nhất trong từng ca.

### 4.2. Tài khoản kiểm thử

| Tài khoản theo quyền | Mục đích |
|---|---|
| Người được lập khoản phải thu | Kiểm tra tính phí và chống lập trùng |
| Người được ghi nhận thu tiền | Kiểm tra đóng tiền |
| Người được hủy giao dịch | Kiểm tra hủy |
| Người chỉ được xem | Kiểm tra từ chối thao tác vượt quyền |
| Chưa đăng nhập | Kiểm tra truy cập không hợp lệ |

Một tài khoản có thể được cấp nhiều quyền. Tên tài khoản cụ thể được điền sau khi seed tài khoản được thống nhất.

### 4.3. Các trạng thái dùng lại

| Mã trạng thái | Mô tả |
|---|---|
| S0 | Chưa có khoản phải thu cho hộ, khoản thu và kỳ đã chọn |
| S1 | Phải thu 700.000 đồng; chưa có giao dịch; đã thu 0; còn 700.000 |
| S2 | Có một giao dịch hợp lệ 300.000 đồng; còn 400.000 |
| S3 | Có hai giao dịch hợp lệ 300.000 và 400.000 đồng; còn 0 |

Các trạng thái này là bộ dữ liệu trước khi chạy, không phải kết quả đã được xác nhận.

## 5. Lập khoản phải thu

### MVP-TC-01 — Tính khoản phải thu theo diện tích

**Yêu cầu liên quan:** US-09.

**Cách thực hiện:** giao diện hoặc API; đối chiếu database.

**Điều kiện trước:**

- Dữ liệu ở trạng thái S0.
- Người dùng có quyền lập khoản phải thu.
- Khoản thu và kỳ thu đủ điều kiện lập phí.

**Các bước:**

1. Chọn hộ HO-001.
2. Chọn khoản thu và kỳ thu.
3. Thực hiện lập khoản phải thu.
4. Tải lại danh sách và xem chi tiết.

**Kết quả mong đợi:**

- Tạo đúng một khoản phải thu.
- Số phải thu bằng `70 × 10.000 = 700.000 đồng`.
- Số đã thu bằng 0, còn phải thu 700.000 đồng.
- Lưu đúng diện tích, đơn giá và hạn đóng áp dụng.
- Dữ liệu vẫn đúng sau khi tải lại.
- Có nhật ký thao tác theo thiết kế.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-02 — Không lập trùng khoản phải thu

**Yêu cầu liên quan:** US-09.

**Điều kiện trước:** dữ liệu ở trạng thái S1.

**Các bước:**

1. Gửi yêu cầu lập lại cho cùng hộ, khoản thu và kỳ thu.
2. Tải lại danh sách.
3. Kiểm tra số bản ghi và tổng phải thu.

**Kết quả mong đợi:**

- Không tạo khoản phải thu thứ hai.
- Tổng phải thu vẫn là 700.000 đồng.
- Hệ thống xử lý theo hợp đồng API đã chốt: thông báo đã tồn tại hoặc trả lại bản ghi có sẵn.
- Không trả lỗi nội bộ hoặc thông báo SQL cho người dùng.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-03 — Sửa diện tích không làm đổi khoản đã lập

**Yêu cầu liên quan:** US-04, US-09.

**Điều kiện trước:** dữ liệu ở trạng thái S1; người dùng có quyền cập nhật diện tích theo thiết kế.

**Các bước:**

1. Đổi diện tích hiện tại của căn hộ từ 70 m² thành 75 m².
2. Mở lại khoản phải thu đã lập.
3. Kiểm tra căn cứ tính phí và số tiền.

**Kết quả mong đợi:**

- Diện tích hiện tại được cập nhật thành 75 m².
- Khoản phải thu cũ vẫn lưu diện tích áp dụng 70 m².
- Đơn giá áp dụng vẫn là 10.000 đồng/m².
- Số phải thu cũ vẫn là 700.000 đồng.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 6. Ghi nhận đóng tiền

### MVP-TC-04 — Đóng một phần

**Yêu cầu liên quan:** US-10.

**Điều kiện trước:** trạng thái S1; tài khoản có quyền thu tiền.

**Các bước:**

1. Chọn khoản phải thu.
2. Nhập số tiền 300.000 đồng.
3. Xác nhận ghi nhận.
4. Tải lại chi tiết và lịch sử giao dịch.

**Kết quả mong đợi:**

- Tạo đúng một giao dịch 300.000 đồng.
- Giao dịch liên kết đúng hộ, khoản thu và kỳ.
- Đã thu 300.000 đồng; còn 400.000 đồng.
- Trạng thái thanh toán là đóng một phần.
- Có người thu và nhật ký phù hợp.
- Nếu DB có bộ đếm nội bộ, bộ đếm khớp tổng giao dịch hợp lệ.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-05 — Đóng đủ phần còn lại

**Yêu cầu liên quan:** US-10.

**Điều kiện trước:** trạng thái S2.

**Các bước:**

1. Ghi nhận thêm 400.000 đồng.
2. Tải lại khoản phải thu và lịch sử.

**Kết quả mong đợi:**

- Tạo thêm một giao dịch 400.000 đồng.
- Có hai giao dịch hợp lệ, tổng 700.000 đồng.
- Còn phải thu bằng 0.
- Trạng thái là đã đóng đủ.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-06 — Từ chối số tiền không hợp lệ

**Yêu cầu liên quan:** US-10, NFR-007.

**Điều kiện trước:** trạng thái S1.

**Các bước:**

Thực hiện riêng từng trường hợp:

1. Bỏ trống số tiền.
2. Nhập 0.
3. Nhập số âm.
4. Gửi giá trị không phải số qua API.

**Kết quả mong đợi:**

- Từng trường hợp đều bị từ chối.
- Thông báo rõ số tiền chưa hợp lệ.
- Không tạo giao dịch.
- Đã thu vẫn bằng 0; còn phải thu 700.000 đồng.
- Backend vẫn từ chối khi bỏ qua kiểm tra của frontend.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-07 — Từ chối đóng vượt số còn thiếu

**Yêu cầu liên quan:** US-10.

**Điều kiện trước:** trạng thái S2, còn 400.000 đồng.

**Các bước:**

1. Thử đóng 400.001 đồng.
2. Kiểm tra phản hồi và dữ liệu.
3. Trong một bộ dữ liệu độc lập cùng trạng thái S2, thử đóng đúng 400.000 đồng.

**Kết quả mong đợi:**

- 400.001 đồng bị từ chối, dữ liệu giữ nguyên.
- 400.000 đồng được chấp nhận và khoản phải thu được đóng đủ.
- Hệ thống kiểm tra số còn thiếu tại backend, không chỉ dựa vào số hiển thị cũ.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-08 — Không ghi nhận thêm khi đã đóng đủ

**Yêu cầu liên quan:** US-10.

**Điều kiện trước:** trạng thái S3.

**Các bước:**

1. Gửi một yêu cầu thu mới với số tiền 1.000 đồng.
2. Kiểm tra lịch sử và số tiền.

**Kết quả mong đợi:**

- Yêu cầu bị từ chối.
- Không tạo thêm giao dịch.
- Đã thu vẫn là 700.000 đồng, còn phải thu bằng 0.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 7. Chống ghi nhận trùng

Các ca sau dùng tên “khóa request” để chỉ khóa nhận diện một thao tác thu tiền. Tên header hoặc trường cụ thể thực hiện theo hợp đồng API được nhóm chốt.

### MVP-TC-09 — Gửi lại cùng khóa và cùng nội dung

**Yêu cầu liên quan:** hỗ trợ tính đúng đắn của US-10.

**Điều kiện trước:** trạng thái S1; đã chuẩn bị khóa request K1.

**Các bước:**

1. Gửi yêu cầu đóng 300.000 đồng với K1.
2. Sau khi yêu cầu thành công, gửi lại đúng nội dung và K1.
3. Kiểm tra mã giao dịch và dữ liệu.

**Kết quả mong đợi:**

- Chỉ có một giao dịch 300.000 đồng.
- Lần gửi lại trả kết quả của giao dịch trước theo hợp đồng API.
- Đã thu là 300.000 đồng, không phải 600.000 đồng.
- Không phát sinh nhật ký thu tiền thành công thứ hai cho một giao dịch mới không tồn tại.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-10 — Cùng khóa nhưng khác nội dung

**Điều kiện trước:**

- Trạng thái S2.
- Giao dịch 300.000 đồng đã được tạo bằng K1.

**Các bước:**

1. Gửi yêu cầu đóng 100.000 đồng nhưng vẫn dùng K1.
2. Kiểm tra phản hồi và dữ liệu.

**Kết quả mong đợi:**

- Trả lỗi xung đột theo hợp đồng API.
- Không sửa giao dịch cũ.
- Không tạo giao dịch mới.
- Đã thu vẫn là 300.000 đồng.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 8. Hủy giao dịch

### MVP-TC-11 — Hủy một giao dịch hợp lệ

**Yêu cầu liên quan:** US-14, NFR-005, NFR-006.

**Điều kiện trước:** trạng thái S3; có quyền hủy.

**Các bước:**

1. Chọn giao dịch 300.000 đồng.
2. Nhập lý do “Ghi nhận nhầm giao dịch”.
3. Xác nhận hủy.
4. Tải lại lịch sử, khoản phải thu và thống kê.

**Kết quả mong đợi:**

- Giao dịch 300.000 đồng được xác định là đã hủy.
- Bản ghi gốc vẫn tồn tại.
- Lưu người hủy, thời điểm và lý do.
- Giao dịch 400.000 đồng còn hiệu lực.
- Đã thu hợp lệ còn 400.000 đồng.
- Còn phải thu tăng thành 300.000 đồng.
- Trạng thái chuyển thành đóng một phần.
- Bộ đếm nội bộ, nếu có, khớp giao dịch hiệu lực.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-12 — Từ chối hủy khi thiếu lý do

**Yêu cầu liên quan:** US-14, NFR-007.

**Điều kiện trước:** có một giao dịch hợp lệ, chưa hủy.

**Các bước:**

1. Gửi yêu cầu hủy với lý do rỗng.
2. Thử lại với lý do chỉ chứa khoảng trắng.

**Kết quả mong đợi:**

- Cả hai yêu cầu đều bị từ chối.
- Thông báo yêu cầu nhập lý do.
- Giao dịch vẫn có hiệu lực.
- Không thay đổi số đã thu và số còn phải thu.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-13 — Không hủy cùng giao dịch hai lần

**Yêu cầu liên quan:** US-14.

**Điều kiện trước:** đã hủy thành công một giao dịch.

**Các bước:**

1. Gửi yêu cầu hủy lại giao dịch đó.
2. Kiểm tra bản ghi hủy và số tiền.

**Kết quả mong đợi:**

- Không tạo bản ghi hủy thứ hai.
- Không trừ số đã thu thêm lần nữa.
- Phản hồi theo hợp đồng API đã chốt cho giao dịch đã hủy.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 9. Biên nhận

### MVP-TC-14 — Biên nhận khớp giao dịch

**Yêu cầu liên quan:** US-13.

**Điều kiện trước:** trạng thái S2.

**Các bước:**

1. Mở biên nhận của giao dịch 300.000 đồng.
2. Đối chiếu với dữ liệu giao dịch.

**Kết quả mong đợi:**

- Đúng mã giao dịch, hộ, khoản thu và kỳ thu.
- Số tiền của lần đóng là 300.000 đồng.
- Đúng ngày thu và người thu theo mẫu đã duyệt.
- Tiếng Việt và định dạng tiền hiển thị chính xác.
- Nếu có số còn thiếu, ý nghĩa của số này phải rõ theo thiết kế chứng từ: tại thời điểm đóng hay hiện tại.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-15 — In lại không tạo thêm giao dịch

**Yêu cầu liên quan:** US-13.

**Điều kiện trước:** có giao dịch hợp lệ và biên nhận tương ứng.

**Các bước:**

1. Ghi nhận số giao dịch và tổng đã thu trước khi in.
2. Mở, in hoặc lưu PDF biên nhận.
3. Lặp lại thao tác.
4. Kiểm tra dữ liệu sau khi in.

**Kết quả mong đợi:**

- Mã giao dịch không đổi.
- Không tạo giao dịch thu tiền mới.
- Tổng đã thu không thay đổi.
- Bản in không mất nội dung quan trọng hoặc bị cắt chữ.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-16 — Chứng từ của giao dịch đã hủy

**Yêu cầu liên quan:** US-13, US-14.

**Điều kiện trước:** giao dịch đã hủy.

**Các bước:**

1. Truy cập lại biên nhận của giao dịch.
2. Kiểm tra hành vi hiển thị và in.

**Kết quả mong đợi:**

- Không thể hiện giao dịch như vẫn có hiệu lực.
- Nếu được xem hoặc in lại, chứng từ thể hiện rõ trạng thái đã hủy.
- Nếu hệ thống chặn in, thông báo phải rõ ràng.
- Không tạo giao dịch mới hoặc khôi phục giao dịch đã hủy.

Hành vi xem/in sau hủy phải được nhóm chốt trước khi chạy ca.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 10. Thống kê

### MVP-TC-17 — Thống kê khớp dữ liệu chi tiết

**Yêu cầu liên quan:** US-16.

**Điều kiện trước:** trạng thái S2; bộ lọc chỉ bao gồm khoản phải thu đang kiểm tra.

**Các bước:**

1. Mở thống kê theo khoản thu và kỳ.
2. Đối chiếu với chi tiết khoản phải thu và giao dịch.

**Kết quả mong đợi:**

- Phải thu 700.000 đồng.
- Đã thu 300.000 đồng.
- Còn phải thu 400.000 đồng.
- Tổng hợp và chi tiết dùng cùng phạm vi bộ lọc.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-18 — Thống kê loại giao dịch đã hủy

**Yêu cầu liên quan:** US-14, US-16.

**Điều kiện trước:** từ trạng thái S3, giao dịch 300.000 đồng đã bị hủy.

**Các bước:**

1. Tải lại thống kê.
2. Xem danh sách giao dịch và chi tiết khoản phải thu.

**Kết quả mong đợi:**

- Phải thu vẫn là 700.000 đồng.
- Đã thu hợp lệ là 400.000 đồng.
- Còn phải thu là 300.000 đồng.
- Giao dịch đã hủy vẫn có trong lịch sử nhưng không được cộng vào tổng thu hợp lệ.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 11. Xác thực và phân quyền

### MVP-TC-19 — Chưa đăng nhập

**Yêu cầu liên quan:** NFR-002.

**Điều kiện trước:** không có phiên hợp lệ; có dữ liệu để kiểm tra.

**Các bước:**

Gọi trực tiếp các API được bảo vệ:

1. Lập khoản phải thu.
2. Ghi nhận đóng tiền.
3. Hủy giao dịch.
4. Xem thống kê.

Với request thay đổi dữ liệu, chuẩn bị điều kiện CSRF phù hợp nếu cần để kiểm tra riêng lỗi xác thực.

**Kết quả mong đợi:**

- Không truy cập hoặc thay đổi được dữ liệu.
- Trả lỗi xác thực theo hợp đồng API; khi không có lỗi bảo mật ưu tiên trước đó, phản hồi là `401` JSON.
- Không trả trang đăng nhập HTML thay cho phản hồi API.
- Không có giao dịch hoặc bản ghi hủy mới.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-20 — Đăng nhập nhưng thiếu quyền

**Yêu cầu liên quan:** NFR-002.

**Điều kiện trước:**

- Có phiên hợp lệ của tài khoản chỉ được xem.
- Có CSRF token hợp lệ cho request thay đổi dữ liệu.

**Các bước:**

1. Gọi trực tiếp API thu tiền.
2. Gọi trực tiếp API hủy giao dịch.
3. Kiểm tra dữ liệu.

**Kết quả mong đợi:**

- Trả `403` JSON theo hợp đồng API.
- Không thay đổi dữ liệu.
- Kết quả vẫn bị từ chối dù gọi API trực tiếp, không thông qua nút trên giao diện.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 12. Rollback và thao tác đồng thời

### MVP-TC-21 — Rollback khi ghi nhận thu tiền thất bại giữa chừng

**Yêu cầu liên quan:** NFR-005, NFR-006.

**Điều kiện trước:**

- Trạng thái S1.
- Môi trường kiểm thử có cách chủ động gây lỗi sau bước lưu giao dịch nhưng trước khi transaction hoàn tất, chẳng hạn giả lập lỗi ghi nhật ký.

**Các bước:**

1. Bật điểm gây lỗi được chuẩn bị cho kiểm thử.
2. Gửi yêu cầu đóng 300.000 đồng.
3. Kiểm tra phản hồi.
4. Kiểm tra bằng request hoặc kết nối mới sau khi transaction kết thúc.
5. Tắt điểm gây lỗi.

**Kết quả mong đợi:**

- Request không được thông báo thành công.
- Không tồn tại giao dịch thu tiền của thao tác thất bại.
- Đã thu vẫn bằng 0; còn phải thu 700.000 đồng.
- Bộ đếm nội bộ không bị tăng.
- Không có nhật ký ghi sai rằng nghiệp vụ đã thành công.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-22 — Rollback khi hủy giao dịch thất bại giữa chừng

**Yêu cầu liên quan:** NFR-005, NFR-006.

**Điều kiện trước:**

- Trạng thái S2.
- Có cách gây lỗi sau bước ghi nhận hủy nhưng trước khi commit.

**Các bước:**

1. Bật điểm gây lỗi kiểm thử.
2. Hủy giao dịch 300.000 đồng.
3. Kiểm tra kết quả bằng kết nối mới.
4. Tắt điểm gây lỗi.

**Kết quả mong đợi:**

- Không thông báo hủy thành công.
- Giao dịch vẫn có hiệu lực.
- Không có bản ghi hủy của thao tác thất bại.
- Đã thu vẫn là 300.000 đồng; còn 400.000 đồng.
- Bộ đếm và lịch sử nhất quán.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-23 — Hai người cùng thu, tổng yêu cầu vượt số còn thiếu

**Yêu cầu liên quan:** US-10, NFR-006.

**Điều kiện trước:**

- Trạng thái S1.
- Hai phiên đăng nhập có quyền thu tiền.
- Hai khóa request khác nhau.

**Các bước:**

1. Phiên A gửi yêu cầu thu 500.000 đồng.
2. Gần đồng thời, phiên B gửi yêu cầu thu 300.000 đồng.
3. Chờ cả hai request kết thúc.
4. Kiểm tra giao dịch và số dư.

**Kết quả mong đợi:**

- Không thể có cả hai giao dịch cùng được ghi nhận thành công.
- Nếu A thành công trước: đã thu 500.000 đồng, còn 200.000 đồng; B bị từ chối.
- Nếu B thành công trước: đã thu 300.000 đồng, còn 400.000 đồng; A bị từ chối.
- Không thu vượt 700.000 đồng.
- Nếu có lỗi khóa/deadlock, hệ thống xử lý theo chính sách retry đã thống nhất, không để dữ liệu dở dang.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-24 — Hai người cùng hủy một giao dịch

**Yêu cầu liên quan:** US-14, NFR-006.

**Điều kiện trước:** trạng thái S2; hai phiên có quyền hủy.

**Các bước:**

1. Hai phiên gần đồng thời yêu cầu hủy giao dịch 300.000 đồng.
2. Chờ kết quả.
3. Kiểm tra bản ghi hủy và số dư.

**Kết quả mong đợi:**

- Chỉ có một bản ghi hủy.
- Giao dịch bị loại khỏi tổng thu đúng một lần.
- Đã thu bằng 0; còn phải thu 700.000 đồng.
- Request còn lại được xử lý rõ là giao dịch đã hủy/xung đột theo hợp đồng API.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-25 — Thu tiền và hủy đồng thời trên cùng khoản phải thu

**Yêu cầu liên quan:** US-10, US-14, NFR-006.

**Điều kiện trước:**

- Trạng thái S2.
- Phiên A có quyền hủy, phiên B có quyền thu.

**Các bước:**

1. Phiên A hủy giao dịch 300.000 đồng.
2. Gần đồng thời, phiên B ghi nhận thêm 400.000 đồng bằng khóa request mới.
3. Chờ cả hai request hoàn tất.
4. Tải lại dữ liệu.

**Kết quả mong đợi khi cả hai thao tác hoàn tất thành công:**

- Giao dịch cũ 300.000 đồng đã hủy.
- Giao dịch mới 400.000 đồng còn hiệu lực.
- Đã thu hợp lệ là 400.000 đồng.
- Còn phải thu là 300.000 đồng.
- Bộ đếm nội bộ khớp tổng giao dịch hợp lệ.

Nếu một thao tác thất bại, dữ liệu phải tương ứng đúng với thao tác đã commit; không được báo thành công cho thao tác chưa lưu.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 13. Kiểm tra nhật ký và thông báo

### MVP-TC-26 — Nhật ký phản ánh đúng người và thao tác

**Yêu cầu liên quan:** NFR-005.

**Điều kiện trước:** có tài khoản kiểm thử riêng và quyền thực hiện.

**Các bước:**

1. Lập khoản phải thu.
2. Ghi nhận một giao dịch.
3. Hủy giao dịch với lý do cụ thể.
4. Kiểm tra nhật ký bằng quyền hoặc công cụ được phép.
5. Thử gửi thêm ID người thao tác khác trong request nếu API nhận hoặc bỏ qua trường này.

**Kết quả mong đợi:**

- Có nhật ký cho các thao tác thành công theo thiết kế.
- Đúng đối tượng, hành động và thời điểm.
- Người thực hiện lấy từ phiên đăng nhập, không bị thay thế bởi ID tùy ý trong request.
- Lý do hủy được lưu chính xác.
- Không có mật khẩu, password hash hoặc mã phiên trong nội dung nhật ký.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

### MVP-TC-27 — Thông báo lỗi rõ ràng và dữ liệu được giữ nguyên

**Yêu cầu liên quan:** NFR-007.

**Điều kiện trước:** có các trường hợp lỗi đã chuẩn bị.

**Các bước:**

1. Nhập số tiền vượt số còn thiếu.
2. Gửi lý do hủy rỗng.
3. Thực hiện thao tác thiếu quyền.
4. Quan sát thông báo và phản hồi API.

**Kết quả mong đợi:**

- Thông báo tiếng Việt có dấu chính xác.
- Chỉ rõ nguyên nhân và hướng xử lý khi phù hợp.
- Lỗi trường dữ liệu được gắn với trường tương ứng.
- Không lộ SQL, stack trace hoặc thông tin cấu hình.
- Các thao tác bị từ chối không thay đổi dữ liệu.

**Kết quả thực tế:** Chưa thực hiện.  
**Trạng thái:** Chưa chạy.

## 14. Điều kiện trước khi thực thi

Nhóm cần thống nhất:

1. Endpoint, mã lỗi và cấu trúc phản hồi chính thức.
2. Vị trí truyền khóa request và phạm vi áp dụng.
3. Ma trận quyền lập phí, thu tiền, hủy và xem thống kê.
4. Bộ dữ liệu kiểm thử chung và cách reset.
5. Hành vi xem/in biên nhận sau khi giao dịch bị hủy.
6. Ý nghĩa số dư trên biên nhận khi in lại.
7. Cách chủ động gây lỗi để kiểm tra rollback.
8. Chính sách xử lý deadlock và retry transaction.
9. Quy tắc làm tròn tiền nếu áp dụng dữ liệu có phần lẻ.

Ca nào phụ thuộc quyết định chưa chốt được ghi **Bị chặn** khi đến thời điểm chạy, kèm lý do.

## 15. Tổng hợp kết quả thực thi

Điền sau mỗi đợt kiểm thử:

| Chỉ tiêu | Kết quả |
|---|---|
| Commit/bản build | Chưa xác định |
| Tổng số ca | 27 |
| PASS | Chưa tổng hợp |
| FAIL | Chưa tổng hợp |
| Bị chặn | Chưa tổng hợp |
| Chưa chạy | 27 |
| Người thực hiện | Chưa xác định |
| Ngày thực hiện | Chưa xác định |

Các ca chưa chạy hoặc bị chặn không được tính là đã đạt.

Việc hoàn thành các ca trong tài liệu này chỉ xác nhận phạm vi luồng thu tiền MVP đã kiểm tra, không thay thế kiểm thử toàn bộ hệ thống và các NFR còn lại.
