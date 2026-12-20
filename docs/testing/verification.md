# Kết quả sửa và bàn giao

Đã thêm SAVEPOINT, ROLLBACK TO và RELEASE quanh ca chuyển đi tương lai.
Đã đối chiếu nội dung để xác nhận file trigger 03 và toàn bộ phần test từ SET @bluemoon_actor_id = 1 trở xuống giống bản trước.
Đã sửa chú thích FK ở cuối schema. Đã bổ sung ERD toàn bộ 16 bảng và từ điển kiểu/cột/ràng buộc từ SQL.

## Kiểm thử thực thi

Đã tải MySQL 8.4.7, bổ sung libaio và khởi tạo datadir riêng thành công.
Máy chủ dừng vì UNIX Socket: Operation not permitted. Client báo ERROR 2001 Can't create UNIX socket (1).
Chưa chạy được SQL, chưa có kết quả PASS/FAIL của bộ test.
Chưa kiểm thử thu tiền bằng hai kết nối hoặc tạo tài khoản, đăng nhập trên backend Nhật Huy.
Các dòng hướng dẫn kiểm thử đồng thời cuối bluemoon_test.sql là kịch bản cần chạy, chưa phải bằng chứng thành công.

## Chạy trên máy nhóm

Trên database kiểm thử mới, chạy auth_audit → 01 → 03 → 02 → bluemoon_test.
Nếu đã có đúng bộ cách A và seed ban đầu, có thể chạy lại riêng bluemoon_test đã sửa.
Nếu lần chạy lỗi trước để lại transaction trên connection Workbench, ROLLBACK trước khi chạy lại.
Kiểm tra mọi PASS/FAIL, đặc biệt bốn ca chuyển đi tương lai, quan hệ có actor/audit, rollback lịch sử, rollback audit.

## Bàn giao backend

- Gán @bluemoon_actor_id từ principal đã đăng nhập trên cùng connection. Xóa biến trong finally trước khi trả connection về pool. Trigger đã ghi audit thì service tránh ghi trùng.
- Cập nhật US-07 dùng WHERE id_dang_ky=? AND version=?, tăng version và kiểm tra số dòng ảnh hưởng.
- Trigger thu/hủy tự cộng/trừ so_tien_da_thu_noi_bo. Backend không cộng/trừ thêm.
- Đổi chủ hộ tiếp tục là việc còn lại, cần nhóm chốt mô hình lịch sử và ngày hiệu lực.
