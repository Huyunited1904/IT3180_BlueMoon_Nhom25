# Hướng dẫn cập nhật file

Chép đè database/auth_audit.sql và bốn file SQL trong bluemoon_sql.
Chép đè bluemoon_sql/README.md.
Thêm docs/design/database-integration.md.
Giữ README gốc của dự án và thay đoạn hướng dẫn database bằng liên kết tới bluemoon_sql/README.md.
Nếu còn 03_bluemoon_test.sql cũ thì bỏ file đó sau khi nhận bluemoon_test.sql mới.
Không cần 04_add_user_fks.sql cho cách A.

Đây là bộ ghép auth/FK, actor, version và lịch sử quan hệ thông thường.
Quy trình đổi chủ hộ và migration dữ liệu cũ còn chưa triển khai.
Không xóa database đang sử dụng để áp dụng gói này.
