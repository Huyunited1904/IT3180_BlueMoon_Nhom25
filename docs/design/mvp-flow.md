
# Luồng nghiệp vụ thu tiền trong MVP BlueMoon

## 1. Mục đích

Tài liệu mô tả luồng nghiệp vụ từ hồ sơ hộ gia đình đến lập khoản phải thu, ghi nhận đóng tiền, in biên nhận và thống kê kết quả.

Tài liệu được sử dụng để:

- Thống nhất cách các chức năng phối hợp với nhau.
- Làm căn cứ đối chiếu thiết kế cơ sở dữ liệu, API và giao diện.
- Xác định các quy tắc cần kiểm tra khi triển khai.
- Xây dựng kịch bản kiểm thử tích hợp và trình diễn MVP.

**Trạng thái:** bản thiết kế nghiệp vụ ban đầu, chưa xác nhận các chức năng đã được triển khai hoặc kiểm thử hoàn tất.

## 2. Phạm vi

### 2.1. Luồng được mô tả

Tài liệu tập trung vào một khoản thu bắt buộc tính theo diện tích căn hộ:

1. Chuẩn bị hồ sơ hộ gia đình.
2. Thiết lập khoản thu và kỳ thu.
3. Lập khoản phải thu của hộ.
4. Ghi nhận một hoặc nhiều lần đóng tiền.
5. In hoặc in lại biên nhận.
6. Tra cứu và thống kê kết quả.
7. Hủy giao dịch nếu ghi nhận sai.

### 2.2. Các nghiệp vụ được thiết kế riêng

Luồng này chưa mô tả chi tiết:

- Đóng góp tự nguyện thuộc US-11.
- In thông báo thu tiền thuộc US-12.
- Quản lý cư dân và biến động cư trú.
- Các khoản thu có cách tính khác với công thức diện tích nhân đơn giá.

Các chức năng trên vẫn thuộc phạm vi dự án theo bộ yêu cầu đã thống nhất.

## 3. Căn cứ yêu cầu

| User Story | Vai trò trong luồng |
|---|---|
| US-02 | Người dùng đăng nhập trước khi thao tác |
| US-04 | Cung cấp hồ sơ hộ và diện tích căn hộ |
| US-08 | Thiết lập khoản thu, kỳ thu, đơn giá và hạn đóng |
| US-09 | Lập khoản phải thu theo diện tích |
| US-10 | Ghi nhận đóng tiền cho khoản thu bắt buộc |
| US-13 | In và in lại biên nhận |
| US-14 | Hủy giao dịch có lý do và giữ lịch sử |
| US-16 | Thống kê số phải thu, đã thu và còn phải thu |

Các yêu cầu phi chức năng liên quan:

| Mã | Nội dung áp dụng |
|---|---|
| NFR-002 | Kiểm tra xác thực và quyền tại backend |
| NFR-005 | Ghi nhật ký các thao tác thay đổi dữ liệu |
| NFR-006 | Bảo đảm tính nguyên tử khi ghi nhận và hủy giao dịch |
| NFR-007 | Hiển thị tiếng Việt và thông báo lỗi rõ ràng |

## 4. Người thực hiện và trách nhiệm hệ thống

### 4.1. Người thực hiện

Nhân sự Ban quản trị đã được cấp tài khoản và có quyền tương ứng:

- Quản lý hồ sơ hộ gia đình.
- Thiết lập khoản thu.
- Lập khoản phải thu.
- Ghi nhận đóng tiền.
- In biên nhận.
- Hủy giao dịch.
- Xem thống kê.

Một tài khoản có thể được cấp nhiều quyền. Danh sách vai trò và cách gán quyền được xác định trong ma trận phân quyền.

### 4.2. Trách nhiệm hệ thống

- Kiểm tra dữ liệu và quyền tại backend.
- Tính toán số tiền theo quy tắc nghiệp vụ.
- Ngăn tạo khoản phải thu trùng.
- Bảo đảm giao dịch và số liệu liên quan nhất quán.
- Lưu nhật ký và lịch sử hủy.
- Cung cấp dữ liệu thống nhất cho giao diện, biên nhận và thống kê.

## 5. Khái niệm sử dụng

| Khái niệm | Ý nghĩa |
|---|---|
| Khoản thu | Loại phí hoặc nghĩa vụ đóng tiền được thiết lập |
| Kỳ thu | Khoảng hoặc đợt áp dụng khoản thu |
| Khoản phải thu | Số tiền một hộ phải đóng cho một khoản thu trong một kỳ |
| Giao dịch thu tiền | Một lần ghi nhận hộ đã đóng một số tiền |
| Số đã thu | Tổng tiền của các giao dịch hợp lệ, chưa bị hủy |
| Số còn phải thu | Khoản phải thu trừ số đã thu |
| Biên nhận | Chứng từ thể hiện một giao dịch thu tiền |
| Hủy giao dịch | Vô hiệu hóa giao dịch đã ghi sai, giữ bản ghi và lý do hủy |

Một khoản phải thu có thể được thanh toán qua nhiều giao dịch.

## 6. Tình huống minh họa

Các giá trị sau chỉ phục vụ mô tả và kiểm thử nghiệp vụ:

| Thông tin | Giá trị |
|---|---|
| Mã hộ | HO-001 |
| Căn hộ | A1201 |
| Diện tích | 70 m² |
| Khoản thu | Phí quản lý |
| Kỳ thu | Tháng 11/2026 |
| Đơn giá | 7.000 đồng/m² |
| Hạn đóng minh họa | 30/11/2026 |
| Số tiền phải thu | 490.000 đồng |
| Lần đóng thứ nhất | 300.000 đồng |
| Lần đóng thứ hai | 190.000 đồng |

Công thức:

```text
Số tiền phải thu = Diện tích áp dụng × Đơn giá áp dụng

490.000 = 70 × 7.000
```

Quy tắc làm tròn khi diện tích hoặc đơn giá tạo ra kết quả có phần lẻ phải được nhóm thống nhất trước khi triển khai.

## 7. Luồng nghiệp vụ chính

### 7.1. Bước 1 — Chuẩn bị hồ sơ hộ gia đình

**Người thực hiện:** nhân sự có quyền quản lý hồ sơ hộ.

**Dữ liệu cần có:**

- Mã hộ duy nhất.
- Thông tin căn hộ.
- Thông tin chủ hộ và liên hệ.
- Diện tích hợp lệ.

**Hệ thống kiểm tra:**

- Các thông tin bắt buộc đã được nhập.
- Mã hộ không trùng.
- Diện tích lớn hơn `0`.
- Các quan hệ dữ liệu phù hợp với thiết kế đã thống nhất.

**Kết quả:**

Hộ HO-001 tồn tại trong hệ thống, có diện tích 70 m² và có thể được lựa chọn khi lập khoản phải thu.

### 7.2. Bước 2 — Thiết lập khoản thu

**Người thực hiện:** nhân sự có quyền thiết lập khoản thu.

**Thông tin cần xác định:**

| Thông tin | Giá trị minh họa |
|---|---|
| Tên khoản thu | Phí quản lý |
| Loại | Bắt buộc |
| Kỳ thu | Tháng 11/2026 |
| Cách tính | Diện tích nhân đơn giá |
| Đơn giá | 7.000 đồng/m² |
| Hạn đóng | 30/11/2026 |

**Hệ thống kiểm tra:**

- Thông tin bắt buộc và giá trị số hợp lệ.
- Khoản thu, kỳ thu và đơn giá được liên kết đúng.
- Thay đổi cấu hình mới không làm thay đổi dữ liệu đã lập của các kỳ trước.

**Kết quả:**

Có cấu hình đủ điều kiện để tính khoản phải thu cho hộ.

### 7.3. Bước 3 — Lập khoản phải thu

**Người thực hiện:** nhân sự có quyền lập khoản phải thu.

**Đầu vào:**

- Hộ gia đình.
- Khoản thu và kỳ thu.
- Diện tích, đơn giá áp dụng.
- Hạn đóng tương ứng.

**Hệ thống kiểm tra:**

1. Hộ và cấu hình khoản thu tồn tại.
2. Diện tích và đơn giá đáp ứng điều kiện tính phí.
3. Chưa có khoản phải thu cho cùng tổ hợp:

```text
Hộ gia đình + Khoản thu + Kỳ thu
```

4. Người thao tác có quyền thực hiện.

**Xử lý:**

Tính số tiền và lưu căn cứ tính phí áp dụng cho khoản phải thu.

**Kết quả minh họa:**

| Chỉ tiêu | Giá trị |
|---|---:|
| Phải thu | 490.000 đồng |
| Đã thu | 0 đồng |
| Còn phải thu | 490.000 đồng |
| Trạng thái thanh toán | Chưa đóng |

Diện tích và đơn giá dùng tính phí phải có khả năng truy vết. Không chỉ tính lại từ hồ sơ hiện tại mỗi lần xem, vì hồ sơ hoặc đơn giá có thể thay đổi về sau.

### 7.4. Bước 4 — Ghi nhận lần đóng tiền thứ nhất

**Người thực hiện:** nhân sự có quyền ghi nhận thu tiền.

**Đầu vào:**

- Khoản phải thu của hộ HO-001.
- Số tiền đóng: 300.000 đồng.
- Các thông tin giao dịch khác theo hợp đồng API đã thống nhất.

**Hệ thống kiểm tra:**

- Khoản phải thu tồn tại.
- Số tiền đóng lớn hơn `0`.
- Số tiền đóng không vượt số còn phải thu.
- Số còn phải thu được kiểm tra lại tại thời điểm lưu.
- Người thao tác có quyền thực hiện.

**Xử lý:**

1. Tạo giao dịch thu tiền.
2. Cập nhật hoặc tính lại số đã thu và số còn phải thu.
3. Ghi nhật ký.
4. Hoàn tất transaction.

**Kết quả:**

| Chỉ tiêu | Giá trị |
|---|---:|
| Phải thu | 490.000 đồng |
| Đã thu | 300.000 đồng |
| Còn phải thu | 190.000 đồng |
| Trạng thái thanh toán | Đóng một phần |

Chỉ thông báo thành công sau khi transaction đã hoàn tất.

### 7.5. Bước 5 — In biên nhận

**Người thực hiện:** nhân sự có quyền in biên nhận.

Biên nhận được tạo từ giao dịch đã lưu thành công.

Thông tin tối thiểu cần thể hiện:

- Mã hoặc thông tin nhận diện giao dịch.
- Hộ gia đình.
- Khoản thu và kỳ thu.
- Số tiền của lần đóng.
- Ngày thu và thông tin người thu theo thiết kế được duyệt.

**Quy tắc:**

- Không tạo giao dịch mới khi in.
- In lại sử dụng cùng giao dịch.
- Không hiển thị giao dịch đã hủy như một giao dịch còn hiệu lực.
- Lỗi in không được làm phát sinh lần đóng tiền thứ hai.

Nếu cần truy xuất chứng từ của giao dịch đã hủy, chứng từ phải thể hiện rõ trạng thái hủy.

### 7.6. Bước 6 — Ghi nhận lần đóng tiền còn lại

Hộ đóng tiếp 190.000 đồng.

Backend kiểm tra lại số còn phải thu và ghi nhận một giao dịch mới.

**Kết quả:**

| Chỉ tiêu | Giá trị |
|---|---:|
| Phải thu | 490.000 đồng |
| Đã thu | 490.000 đồng |
| Còn phải thu | 0 đồng |
| Trạng thái thanh toán | Đã đóng đủ |

Hai lần đóng tiền được lưu thành hai giao dịch, cùng liên kết đến một khoản phải thu.

### 7.7. Bước 7 — Tra cứu và thống kê

**Người thực hiện:** nhân sự có quyền xem thống kê.

Hệ thống hỗ trợ xem kết quả theo các bộ lọc được xác định trong US-16, chẳng hạn khoản thu và kỳ thu.

**Quy tắc:**

- Số đã thu chỉ tính giao dịch hợp lệ, chưa bị hủy.
- Số còn phải thu được xác định từ cùng nguồn dữ liệu nghiệp vụ.
- Đóng góp tự nguyện được thống kê riêng theo yêu cầu.
- Kết quả tổng hợp phải khớp dữ liệu chi tiết trong cùng phạm vi lọc.

Trong tình huống minh họa chỉ có hộ HO-001:

| Chỉ tiêu | Giá trị |
|---|---:|
| Tổng phải thu | 490.000 đồng |
| Tổng đã thu | 490.000 đồng |
| Tổng còn phải thu | 0 đồng |

## 8. Luồng thay thế — Hủy giao dịch ghi sai

### 8.1. Mục đích

Cho phép người có quyền hủy giao dịch đã ghi nhận sai, giữ lại lịch sử và điều chỉnh số liệu liên quan.

Hủy bản ghi trong hệ thống không đồng nghĩa tự động thực hiện hoàn tiền ngoài thực tế.

### 8.2. Điều kiện

- Giao dịch tồn tại.
- Giao dịch chưa bị hủy.
- Người dùng có quyền hủy.
- Có lý do hủy hợp lệ.

### 8.3. Xử lý

1. Kiểm tra trạng thái giao dịch.
2. Kiểm soát thao tác đồng thời.
3. Đánh dấu giao dịch đã hủy.
4. Lưu người hủy, thời điểm và lý do.
5. Cập nhật hoặc tính lại số đã thu, số còn phải thu và trạng thái thanh toán.
6. Ghi nhật ký.
7. Commit transaction.

Không xóa vật lý giao dịch để che mất lịch sử.

### 8.4. Kết quả minh họa

Giả sử hai giao dịch 300.000 đồng và 190.000 đồng đã được ghi nhận, sau đó hủy giao dịch 300.000 đồng:

| Chỉ tiêu | Trước hủy | Sau hủy |
|---|---:|---:|
| Phải thu | 490.000 đồng | 490.000 đồng |
| Đã thu hợp lệ | 490.000 đồng | 190.000 đồng |
| Còn phải thu | 0 đồng | 300.000 đồng |
| Trạng thái | Đã đóng đủ | Đóng một phần |

Giao dịch bị hủy vẫn xuất hiện trong lịch sử với trạng thái và lý do tương ứng.

## 9. Quy tắc tính tiền và trạng thái

### 9.1. Công thức

```text
Số phải thu = Diện tích áp dụng × Đơn giá áp dụng

Số đã thu = Tổng số tiền của các giao dịch hợp lệ chưa bị hủy

Số còn phải thu = Số phải thu − Số đã thu
```

Theo phạm vi hiện tại, không chấp nhận giao dịch vượt số còn phải thu.

### 9.2. Trạng thái thanh toán

Với khoản phải thu có số tiền lớn hơn `0`:

| Điều kiện | Trạng thái |
|---|---|
| Đã thu bằng `0` | Chưa đóng |
| Đã thu lớn hơn `0` và nhỏ hơn phải thu | Đóng một phần |
| Đã thu bằng phải thu | Đã đóng đủ |

Quá hạn là thông tin được xác định thêm từ hạn đóng và số còn phải thu. Không tự thay thế trạng thái thanh toán nếu chưa có thiết kế thống nhất.

### 9.3. Kiểu dữ liệu tiền

- Backend và cơ sở dữ liệu sử dụng kiểu số chính xác phù hợp cho tiền.
- Không dùng số thực nhị phân như `float` hoặc `double` làm cơ sở tính tiền.
- Đơn vị và quy tắc làm tròn phải thống nhất giữa backend, giao diện và chứng từ.
- Backend là nơi quyết định số tiền chính thức; kết quả tính trước trên frontend chỉ hỗ trợ hiển thị.

## 10. Tính toàn vẹn và xử lý lỗi

| Tình huống | Hành vi yêu cầu |
|---|---|
| Thiếu diện tích hợp lệ | Từ chối lập khoản phải thu, chỉ rõ hồ sơ cần bổ sung |
| Lập trùng hộ, khoản thu và kỳ | Từ chối tạo trùng |
| Số tiền đóng không hợp lệ | Không tạo giao dịch |
| Hai người thu đồng thời | Kiểm tra số còn phải thu dưới cơ chế kiểm soát đồng thời |
| Lỗi khi lưu giao dịch hoặc dữ liệu liên quan | Rollback toàn bộ |
| Lỗi in biên nhận | Giữ giao dịch đã lưu; cho phép in lại |
| Hủy giao dịch lần thứ hai | Từ chối, không điều chỉnh số tiền thêm lần nữa |
| Phiên hết hiệu lực | Yêu cầu đăng nhập lại; không tiếp tục thao tác chưa được xác thực |
| Không có quyền | Từ chối tại backend |
| Mất kết nối sau khi gửi request thu tiền | Kiểm tra lại giao dịch trước khi gửi lại |

Frontend nên ngăn bấm nút gửi lặp khi đang xử lý. Biện pháp này không thay thế cơ chế bảo vệ tại backend.

Thiết kế API thu tiền cần xác định cách nhận diện request gửi lại để tránh ghi nhận hai lần cho cùng một thao tác.

## 11. Kịch bản kiểm thử tích hợp

| Mã | Kịch bản | Kết quả mong đợi |
|---|---|---|
| MVP-01 | Lập khoản phải thu cho hộ 70 m² với đơn giá 7.000 đồng/m² | Phải thu 490.000 đồng |
| MVP-02 | Lập lại cùng hộ, khoản thu và kỳ | Không tạo trùng |
| MVP-03 | Đóng lần đầu 300.000 đồng | Đã thu 300.000 đồng, còn 190.000 đồng |
| MVP-04 | Đóng tiếp 190.000 đồng | Đã đóng đủ, còn 0 đồng |
| MVP-05 | Đóng 200.000 đồng khi chỉ còn 190.000 đồng | Bị từ chối |
| MVP-06 | Nhập số tiền bằng 0 hoặc âm | Bị từ chối |
| MVP-07 | In lại biên nhận | Không phát sinh giao dịch mới |
| MVP-08 | Hủy giao dịch 300.000 đồng sau khi đã đóng đủ | Còn phải thu 300.000 đồng |
| MVP-09 | Hủy lại giao dịch đã hủy | Không điều chỉnh số liệu lần nữa |
| MVP-10 | Đổi diện tích hồ sơ sau khi đã lập khoản phải thu | Khoản phải thu đã lập giữ nguyên |
| MVP-11 | Hai request thu tiền đồng thời | Tổng thu hợp lệ không vượt khoản phải thu |
| MVP-12 | Có lỗi giữa quá trình ghi nhận hoặc hủy | Không lưu dữ liệu dở dang |
| MVP-13 | Xem thống kê sau khi hủy | Không cộng giao dịch đã hủy vào tổng đã thu |
| MVP-14 | Người dùng thiếu quyền thao tác | Backend từ chối |

## 12. Phối hợp triển khai

| Phần việc | Trách nhiệm phối hợp |
|---|---|
| Luồng nghiệp vụ và hợp đồng API | Nguyễn Quang Huy tổng hợp, cùng các thành viên review |
| Dữ liệu khoản thu, khoản phải thu và giao dịch | Bùi Văn Thăng đối chiếu thiết kế tài chính |
| Hồ sơ hộ và quan hệ dữ liệu | Đỗ Duy Hưng đối chiếu ERD |
| Xác thực, phân quyền và nhật ký | Nguyễn Hoàng Nhật Huy đối chiếu thiết kế tài khoản |
| Giao diện và luồng thao tác | Nguyễn Trần Tuấn Kiệt đối chiếu thiết kế frontend |
| Kiểm thử tích hợp và trình diễn | Cả nhóm |

Bảng này mô tả trách nhiệm phối hợp, không thay thế bảng phân công chi tiết đã thống nhất.

## 13. Các nội dung cần chốt

1. Quy tắc làm tròn và độ chính xác của tiền, diện tích, đơn giá.
2. Cách lưu căn cứ tính phí tại thời điểm lập khoản phải thu.
3. Quy tắc chỉnh sửa khoản phải thu đã lập, đặc biệt khi đã có giao dịch.
4. Thông tin bắt buộc và cách đánh số biên nhận.
5. Cơ chế chống ghi nhận lặp khi gửi lại request.
6. Cơ chế kiểm soát đồng thời khi thu tiền hoặc hủy giao dịch.
7. Vai trò được phép lập khoản phải thu, thu tiền và hủy giao dịch.

Các quyết định sau khi thống nhất phải được cập nhật đồng bộ trong thiết kế CSDL, API và kịch bản kiểm thử.
