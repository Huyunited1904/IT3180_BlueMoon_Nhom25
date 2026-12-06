# BlueMoon – Database H + T (v2)

## 1. Đã có gì?

MySQL 8.0.16+ (InnoDB, utf8mb4). Giữ 10 bảng nghiệp vụ:

- H: `can_ho`, `ho_gia_dinh`, `cu_dan`, `lich_su_cu_tru`, `dang_ky_tam_tru_tam_vang`.
- T: `khoan_thu`, `ky_thu`, `khoan_phai_thu`, `giao_dich_thu`, `huy_giao_dich`.

Đã bổ sung: giữ hộ cũ/cư dân cũ, tối đa một hộ hoạt động/căn hộ, kiểm tra khoảng cư trú chồng lấn, bảo vệ snapshot và kỳ đã sử dụng, chống thu vượt và yêu cầu thu trùng, giữ thông tin hủy. Phí bắt buộc và đóng góp tự nguyện được thống kê riêng.

## 2. Cách chạy

| File | Nội dung |
|---|---|
| `database/01_bluemoon_schema.sql` | Tạo DB, bảng, khóa, CHECK, trigger, view. |
| `database/02_bluemoon_seed_mvp.sql` | Dữ liệu mẫu và luồng đóng một phần, đóng đủ, hủy, đóng góp. |
| `database/03_bluemoon_test.sql` | Test PASS/FAIL, rollback dữ liệu test; cuối file có kịch bản hai session. |

Mở và chạy lần lượt trong MySQL Workbench (Execute All), hoặc CMD tại thư mục gốc:

```bash
mysql -u root -p --default-character-set=utf8mb4 < database/01_bluemoon_schema.sql
mysql -u root -p --default-character-set=utf8mb4 < database/02_bluemoon_seed_mvp.sql
mysql -u root -p --default-character-set=utf8mb4 < database/03_bluemoon_test.sql
```

Dùng DB test **trống**, bật strict SQL mode; script không tự DROP dữ liệu cũ, không phải migration từ v1. Seed chỉ chạy một lần. Nếu có lỗi, dừng lại, rollback/reset DB test trước khi chạy lại. Kịch bản đồng thời có COMMIT nên chạy trên DB riêng rồi reset. ID tài khoản mẫu `1` chưa phải tài khoản thật.

Kết quả seed mong đợi: khoản #1 đã thu 700.000, còn 0; khoản #2 sau hủy đã thu 0, còn 700.000; khoản #3 còn 650.000; đóng góp tự nguyện 100.000 đồng.

## 3. Cần tích hợp với các phần khác

| Phần | Việc cần làm |
|---|---|
| Tài khoản (Nhật Huy) | Thống nhất tên bảng/PK `BIGINT UNSIGNED`, thêm FK cho `nguoi_ghi_nhan_id`, `nguoi_lap_id`, `nguoi_thu_id`, `nguoi_huy_id`. Người hủy bắt buộc ngay từ v2; các actor khác cần chốt NOT NULL và điền dữ liệu thật trước khi thêm FK. |
| Nhật ký/phân quyền | Backend lấy actor từ tài khoản đăng nhập, kiểm tra quyền, ghi audit cùng transaction. Không nhận actor tùy ý từ frontend. |
| Spring Boot/JPA | Map Entity theo schema; tiền dùng `BigDecimal`, ngày `LocalDate`, thời điểm `LocalDateTime`; trường generated và `so_tien_da_thu_noi_bo` chỉ đọc (`insertable=false, updatable=false`). Dùng `ddl-auto=validate` thay vì tự sửa schema. |
| API/Frontend | Đối chiếu DTO, enum, ID, mã lỗi; gửi `request_id` ổn định khi retry ghi thu. Cùng ID + cùng payload trả giao dịch cũ; cùng ID + payload khác báo xung đột. |
| Chứng từ/thống kê | Đọc `v_tong_hop_khoan_phai_thu`, `v_tong_hop_dong_gop_tu_nguyen`, `v_giao_dich_thu`, `v_cu_dan_hien_tai`; in lại không thêm giao dịch. |

### Quy tắc Service cần tuân thủ

- Tạo hộ và chủ hộ cùng transaction; khi chuyển đi/đổi chủ hộ, đóng khoảng cũ rồi thêm khoảng mới; kiểm tra đúng một chủ hộ cho hộ hoạt động vào các ngày hiệu lực liên quan. Khóa cư dân và hộ liên quan theo thứ tự ID cố định, đọc lịch sử mới nhất (locking read) trước khi ghi; không chỉ dựa vào trigger kiểm tra chồng lấn.
- Thu/hủy bắt buộc: `@Transactional`, khóa khoản phải thu (`SELECT ... FOR UPDATE`) trước khi đọc/ghi; hủy bằng INSERT `huy_giao_dich`. Trigger cập nhật bộ đếm nội bộ cùng transaction; view đối chiếu tổng giao dịch hiệu lực. Không tự cập nhật bộ đếm từ Java. Dùng tài khoản DB ứng dụng có quyền tối thiểu (chỉ SELECT bộ đếm, UPDATE cột `ghi_chu` trên khoản phải thu nếu cần; không cấp UPDATE toàn bảng hoặc quyền DDL). Trigger chạy với quyền definer được quản trị cấp phù hợp. Không dùng INSERT IGNORE/REPLACE; retry transaction khi deadlock theo chính sách nhóm.
- Lập phí: đọc dữ liệu hiện hành của căn hộ/hộ/kỳ, tính `ROUND(dien_tich * don_gia, 2)`, lưu snapshot; khóa/đọc cấu hình mới nhất trong transaction. Kiểm tra kỳ đang được phép thu, đối tượng được lập phí theo nghiệp vụ nhóm. Backend ánh xạ lỗi constraint/trigger thành thông báo tiếng Việt.

## 4. Điểm nhóm cần chốt / kiểm thử

- Giả định MVP: một hộ gắn cố định một căn hộ; nếu cả hộ chuyển căn hộ, đóng hồ sơ cũ và tạo hồ sơ mới. Khoảng cư trú `[ngày đến, ngày đi)`; đổi chủ hộ bằng đóng/mở khoảng, mỗi cư dân tối đa một mốc bắt đầu/ngày. Trạng thái hộ do Service cập nhật theo hiệu lực; đăng ký tạm trú/vắng có thể lưu hộ liên quan nếu có. Hộ đang hoạt động mới được lập phí. Hỗ trợ thêm phí cố định/hộ như v1.
- Thay đổi schema v2 cần cập nhật ERD/data dictionary cũ: unique căn hộ hoạt động, `dang_ky_tam_tru_tam_vang.id_ho`, `giao_dich_thu.request_id`, `khoan_phai_thu.so_tien_da_thu_noi_bo`, đơn giá snapshot NOT NULL và người hủy NOT NULL. Nếu DB v1 có dữ liệu cần migration riêng.
- Chưa có API docs và `mvp-flow.md` từ các branch nhóm để khớp DTO chính xác. Chưa chạy trên MySQL Server; test là kịch bản để chạy xác nhận, chưa có kết quả PASS thực tế. Cần chạy test, kiểm tra backup/restore và đo NFR-004 (500 hộ, 2.000 cư dân, 20.000 giao dịch, 5 người dùng) trước khi merge.
