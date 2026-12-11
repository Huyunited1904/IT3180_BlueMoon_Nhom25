# ERD BlueMoon

Sơ đồ theo module bao gồm mọi FK. Đọc kèm database-dictionary.md để xem kiểu cột và ràng buộc.

## Auth

```mermaid
erDiagram
    roles {
        bigint id
        varchar code
        varchar name
        varchar description
    }
    permissions {
        bigint id
        varchar code
        varchar description
    }
    role_permissions {
        bigint role_id
        bigint permission_id
    }
    roles ||--o{ role_permissions : "role_id"
    permissions ||--o{ role_permissions : "permission_id"
    users {
        bigint id
        varchar username
        varchar password_hash
        varchar full_name
        varchar phone
        bigint role_id
        enum status
        timestamp created_at
        timestamp updated_at
    }
    roles ||--o{ users : "role_id"
    audit_logs {
        bigint id
        bigint actor_user_id
        varchar actor_username
        varchar action
        varchar entity_type
        varchar entity_id
        varchar summary
        varchar reason
        json details_json
        timestamp created_at
    }
    users |o--o{ audit_logs : "actor_user_id"
```

## Cư trú

```mermaid
erDiagram
    can_ho {
        bigint id_can_ho
        varchar ma_can_ho
        varchar toa_nha
        smallint tang
        decimal dien_tich
        varchar ghi_chu
        datetime tao_luc
    }
    ho_gia_dinh {
        bigint id_ho
        varchar ma_ho
        bigint id_can_ho
        varchar sdt_lien_he
        varchar email_lien_he
        enum trang_thai
        datetime tao_luc
        bigint id_can_ho_dang_hoat_dong
    }
    can_ho ||--o{ ho_gia_dinh : "id_can_ho"
    cu_dan {
        bigint id_cu_dan
        varchar ma_cu_dan
        varchar ho_ten
        date ngay_sinh
        enum gioi_tinh
        varchar so_dinh_danh
        varchar so_dien_thoai
        varchar email
        varchar ghi_chu
        datetime tao_luc
    }
    lich_su_cu_tru {
        bigint id_lich_su
        bigint id_cu_dan
        bigint id_ho
        enum quan_he_voi_chu_ho
        date ngay_chuyen_den
        date ngay_chuyen_di
        varchar ly_do_chuyen_di
        bigint nguoi_ghi_nhan_id
        datetime tao_luc
        bigint id_cu_dan_dang_o
        bigint id_ho_co_chu_ho_hien_tai
    }
    cu_dan ||--o{ lich_su_cu_tru : "id_cu_dan"
    ho_gia_dinh ||--o{ lich_su_cu_tru : "id_ho"
    users ||--o{ lich_su_cu_tru : "nguoi_ghi_nhan_id"
    dang_ky_tam_tru_tam_vang {
        bigint id_dang_ky
        bigint id_cu_dan
        bigint id_ho
        enum loai_dang_ky
        date ngay_bat_dau
        date ngay_ket_thuc
        varchar dia_chi_lien_quan
        varchar ly_do
        bigint nguoi_ghi_nhan_id
        datetime tao_luc
        bigint version
    }
    ho_gia_dinh ||--o{ dang_ky_tam_tru_tam_vang : "id_ho"
    cu_dan ||--o{ dang_ky_tam_tru_tam_vang : "id_cu_dan"
    users ||--o{ dang_ky_tam_tru_tam_vang : "nguoi_ghi_nhan_id"
    lich_su_doi_quan_he {
        bigint id
        bigint id_lich_su
        bigint nguoi_thuc_hien_id
        bigint audit_log_id
        varchar quan_he_cu
        varchar quan_he_moi
        datetime doi_luc
    }
    users ||--o{ lich_su_doi_quan_he : "nguoi_thuc_hien_id"
    audit_logs ||--o{ lich_su_doi_quan_he : "audit_log_id"
    lich_su_cu_tru ||--o{ lich_su_doi_quan_he : "id_lich_su"
```

## Thu phí

```mermaid
erDiagram
    khoan_thu {
        bigint id_khoan_thu
        varchar ma_khoan_thu
        varchar ten_khoan_thu
        enum loai_khoan_thu
        enum cach_tinh
        varchar mo_ta
        tinyint dang_hoat_dong
        datetime tao_luc
    }
    ky_thu {
        bigint id_ky_thu
        bigint id_khoan_thu
        varchar ma_ky_thu
        varchar ten_ky_thu
        date ngay_bat_dau
        date ngay_ket_thuc
        date han_dong
        decimal don_gia_ap_dung
        varchar don_vi_tinh
        enum trang_thai
        datetime tao_luc
    }
    khoan_thu ||--o{ ky_thu : "id_khoan_thu"
    khoan_phai_thu {
        bigint id_khoan_phai_thu
        bigint id_ho
        bigint id_khoan_thu
        bigint id_ky_thu
        decimal dien_tich_ap_dung
        decimal don_gia_ap_dung
        decimal so_tien_phai_thu
        decimal so_tien_da_thu_noi_bo
        date han_dong_ap_dung
        varchar ghi_chu
        bigint nguoi_lap_id
        datetime tao_luc
    }
    ho_gia_dinh ||--o{ khoan_phai_thu : "id_ho"
    ky_thu ||--o{ khoan_phai_thu : "id_khoan_thu, id_ky_thu"
    users ||--o{ khoan_phai_thu : "nguoi_lap_id"
    giao_dich_thu {
        bigint id_giao_dich
        varchar ma_giao_dich
        bigint id_khoan_phai_thu
        bigint id_ho
        bigint id_khoan_thu
        bigint id_ky_thu
        decimal so_tien
        datetime ngay_thu
        enum hinh_thuc_thu
        varchar ma_tham_chieu
        varchar request_id
        varchar ghi_chu
        bigint nguoi_thu_id
        datetime tao_luc
    }
    ho_gia_dinh ||--o{ giao_dich_thu : "id_ho"
    ky_thu ||--o{ giao_dich_thu : "id_khoan_thu, id_ky_thu"
    khoan_phai_thu |o--o{ giao_dich_thu : "id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu"
    users ||--o{ giao_dich_thu : "nguoi_thu_id"
    huy_giao_dich {
        bigint id_huy_giao_dich
        bigint id_giao_dich
        bigint nguoi_huy_id
        datetime thoi_diem_huy
        varchar ly_do_huy
    }
    giao_dich_thu ||--o| huy_giao_dich : "id_giao_dich"
    users ||--o{ huy_giao_dich : "nguoi_huy_id"
```

