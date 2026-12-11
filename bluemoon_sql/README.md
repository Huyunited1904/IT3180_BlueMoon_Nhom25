# Database BlueMoon theo cách A

Bộ tích hợp dành cho database mới, MySQL 8.0.16 trở lên. Dừng khi một script báo lỗi.
Bộ này chưa bao gồm quy trình đổi chủ hộ có ngày hiệu lực hoặc migration cho DB cũ.
Các script chưa được chạy trên MySQL trong môi trường soạn thảo.

Thứ tự chạy từ thư mục gốc repo

1. database/auth_audit.sql
2. bluemoon_sql/01_bluemoon_schema.sql
3. bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql
4. bluemoon_sql/02_bluemoon_seed_mvp.sql
5. bluemoon_sql/bluemoon_test.sql trên DB kiểm thử

Auth giữ bốn tài khoản của bản Nhật Huy, gồm tài khoản bị khóa để kiểm thử.
Admin được chèn ID 1 tường minh trên DB mới. Tránh chạy lại script auth trên DB đã có tài khoản vì seed cập nhật mật khẩu mẫu.

Bốn cột actor nghiệp vụ trước đây cho NULL nay bắt buộc NOT NULL, cộng với actor hủy giao dịch đã bắt buộc.
Các actor tham chiếu users(id), ON DELETE RESTRICT và ON UPDATE RESTRICT.
US-07 bắt buộc hộ. Với TAM_TRU, id_ho là hộ tiếp nhận. Backend kiểm tra hộ cư trú của TAM_VANG.
Cư dân chưa có hộ chính chỉ cần dòng cu_dan.

Khi sửa quan hệ thông thường, backend mở transaction và khóa hộ, cư dân, kỳ cư trú theo thứ tự thống nhất.
Trên cùng connection, gán @bluemoon_actor_id từ principal đã xác thực trước UPDATE.
Trong finally, luôn SET @bluemoon_actor_id=NULL trước khi trả connection về pool.
Biến session chỉ truyền ngữ cảnh, quyền truy cập phải được backend kiểm tra.
Trigger ghi audit_logs và lich_su_doi_quan_he trong cùng transaction.
Không ghi trùng audit tại service cho thao tác này.
Tài khoản DB ứng dụng không được quyền DDL, DROP, TRUNCATE hoặc ghi trực tiếp vào bảng lịch sử.
Trigger chặn UPDATE/DELETE lịch sử, quyền DB phải giới hạn cả INSERT trực tiếp.

US-07 cập nhật theo mẫu

UPDATE dang_ky_tam_tru_tam_vang
SET ly_do = ?, version = version + 1
WHERE id_dang_ky = ? AND version = ?;

Backend kiểm tra số dòng ảnh hưởng. Không có dòng thì tra cứu để phân biệt hồ sơ không tồn tại và xung đột version.
Cột version tự nó không ngăn cập nhật đồng thời nếu service bỏ điều kiện version.
Ngày cư trú giữ DATE, ngày đi phải lớn hơn ngày đến.

Đổi chủ hộ vẫn bị chặn trong bản này. Cần thống nhất và triển khai mô hình kỳ chủ hộ có ngày hiệu lực,
quy tắc chuyển quan hệ của các thành viên, khóa giao dịch và test trước khi mở chức năng này.
Lịch sử đổi quan hệ hiện là lịch sử sửa dữ liệu, không phải bảng kỳ chủ hộ.

Với DB đang có dữ liệu, giữ bản sao và dùng môi trường DB mới để thử bộ cài này.
Không chạy 01 hoặc 03 mới trực tiếp lên DB cũ. Migration phải kiểm tra actor/hộ NULL,
FK mồ côi, bảng lịch sử cũ và dữ liệu audit trước khi ALTER. Chưa kèm migration tự động.

Test kế thừa các ca cũ và bổ sung quan hệ, audit, bảo vệ lịch sử, rollback, hộ bắt buộc và version.
Xem mọi dòng PASS/FAIL trong kết quả, không kết luận thành công chỉ vì script chạy đến cuối.

Bản sửa test dùng savepoint cho ca chuyển đi tương lai. Xem ../docs/testing/verification.md để biết kiểm tra đã thực hiện và phần còn chờ chạy MySQL.
