# Phần ERD tích hợp auth và nghiệp vụ

Sơ đồ bổ sung các liên kết mới cho ERD nghiệp vụ hiện có.

```mermaid
erDiagram
    users ||--o{ lich_su_cu_tru : records
    users ||--o{ dang_ky_tam_tru_tam_vang : records
    users ||--o{ khoan_phai_thu : creates
    users ||--o{ giao_dich_thu : collects
    users ||--o{ huy_giao_dich : cancels
    users ||--o{ lich_su_doi_quan_he : edits
    lich_su_cu_tru ||--o{ lich_su_doi_quan_he : changes
    audit_logs ||--o{ lich_su_doi_quan_he : traces
```

lich_su_doi_quan_he lưu id, id_lich_su, quan_he_cu, quan_he_moi, doi_luc,
nguoi_thuc_hien_id và audit_log_id. Các cột đều bắt buộc.
Ngày ghi log là thời điểm sửa dữ liệu. Bảng chưa biểu diễn khoảng hiệu lực của chủ hộ.

dang_ky_tam_tru_tam_vang bổ sung version BIGINT UNSIGNED NOT NULL DEFAULT 0.
id_ho và nguoi_ghi_nhan_id bắt buộc. Service phải thực hiện cập nhật có điều kiện version.

ERD toàn bộ nằm tại database-erd.md. Từ điển dữ liệu nằm tại database-dictionary.md.
