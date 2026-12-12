# Từ điển dữ liệu BlueMoon

Toàn bộ cột và ràng buộc dưới đây được trích nguyên từ SQL. Gồm kiểu dữ liệu, NULL, mặc định, PK, FK, UNIQUE và CHECK.

## roles

```sql
id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL
```

## permissions

```sql
id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL
```

## role_permissions

```sql
role_id BIGINT UNSIGNED NOT NULL,
    permission_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES roles(id),
    CONSTRAINT fk_rp_permission FOREIGN KEY (permission_id) REFERENCES permissions(id)
```

## users

```sql
id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NULL,
    role_id BIGINT UNSIGNED NOT NULL,
    status ENUM('ACTIVE', 'LOCKED') NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id)
```

## audit_logs

```sql
id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    actor_user_id BIGINT UNSIGNED NULL,
    actor_username VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    reason VARCHAR(500) NULL,
    details_json JSON NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_user_id) REFERENCES users(id),
    INDEX idx_audit_logs_created_at (created_at),
    INDEX idx_audit_logs_entity (entity_type, entity_id),
    INDEX idx_audit_logs_actor (actor_user_id)
```

## can_ho

```sql
id_can_ho       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ma_can_ho       VARCHAR(30) NOT NULL,
    toa_nha         VARCHAR(30) NULL,
    tang            SMALLINT NULL,
    dien_tich       DECIMAL(9,2) NOT NULL,
    ghi_chu         VARCHAR(255) NULL,
    tao_luc         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_can_ho),
    CONSTRAINT uq_can_ho_ma UNIQUE (ma_can_ho),
    CONSTRAINT chk_can_ho_dien_tich CHECK (dien_tich > 0)
```

## ho_gia_dinh

```sql
id_ho           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ma_ho           VARCHAR(30) NOT NULL,
    id_can_ho       BIGINT UNSIGNED NOT NULL,
    sdt_lien_he     VARCHAR(20) NOT NULL,
    email_lien_he   VARCHAR(120) NULL,
    trang_thai      ENUM('DANG_HOAT_DONG', 'NGUNG_HOAT_DONG') NOT NULL DEFAULT 'DANG_HOAT_DONG',
    tao_luc         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_ho),
    CONSTRAINT uq_ho_ma UNIQUE (ma_ho),
    -- Một căn hộ có nhiều hồ sơ hộ theo lịch sử, tối đa một hộ hoạt động.
    id_can_ho_dang_hoat_dong BIGINT UNSIGNED GENERATED ALWAYS AS
        (CASE WHEN trang_thai = 'DANG_HOAT_DONG' THEN id_can_ho ELSE NULL END) STORED,
    CONSTRAINT uq_ho_can_ho_hoat_dong UNIQUE (id_can_ho_dang_hoat_dong),
    KEY idx_ho_can_ho (id_can_ho),
    CONSTRAINT fk_ho_can_ho FOREIGN KEY (id_can_ho)
        REFERENCES can_ho (id_can_ho)
        ON UPDATE RESTRICT ON DELETE RESTRICT
```

## cu_dan

```sql
id_cu_dan       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ma_cu_dan       VARCHAR(30) NOT NULL,
    ho_ten          VARCHAR(120) NOT NULL,
    ngay_sinh       DATE NULL,
    gioi_tinh       ENUM('NAM', 'NU', 'KHAC') NULL,
    so_dinh_danh    VARCHAR(20) NULL,
    so_dien_thoai   VARCHAR(20) NULL,
    email           VARCHAR(120) NULL,
    ghi_chu         VARCHAR(255) NULL,
    tao_luc         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_cu_dan_ho_ten (ho_ten),
    PRIMARY KEY (id_cu_dan),
    CONSTRAINT uq_cu_dan_ma UNIQUE (ma_cu_dan),
    CONSTRAINT uq_cu_dan_dinh_danh UNIQUE (so_dinh_danh)
```

## lich_su_cu_tru

```sql
id_lich_su          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_cu_dan           BIGINT UNSIGNED NOT NULL,
    id_ho               BIGINT UNSIGNED NOT NULL,
    quan_he_voi_chu_ho  ENUM('CHU_HO', 'VO_CHONG', 'CON', 'CHA_ME', 'ANH_CHI_EM', 'KHAC') NOT NULL,
    ngay_chuyen_den     DATE NOT NULL,
    ngay_chuyen_di      DATE NULL,
    ly_do_chuyen_di     VARCHAR(255) NULL,
    nguoi_ghi_nhan_id   BIGINT UNSIGNED NOT NULL,
    tao_luc             DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    id_cu_dan_dang_o BIGINT UNSIGNED
        GENERATED ALWAYS AS (CASE WHEN ngay_chuyen_di IS NULL THEN id_cu_dan ELSE NULL END) STORED,
    id_ho_co_chu_ho_hien_tai BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN ngay_chuyen_di IS NULL AND quan_he_voi_chu_ho = 'CHU_HO' THEN id_ho ELSE NULL END
        ) STORED,
    PRIMARY KEY (id_lich_su),
    CONSTRAINT uq_cu_tru_mot_ho_hien_tai UNIQUE (id_cu_dan_dang_o),
    CONSTRAINT uq_ho_mot_chu_ho_hien_tai UNIQUE (id_ho_co_chu_ho_hien_tai),
    CONSTRAINT uq_cu_tru_ngay_den UNIQUE (id_cu_dan, ngay_chuyen_den),
    KEY idx_cu_tru_ho_thoi_gian (id_ho, ngay_chuyen_den, ngay_chuyen_di),
    CONSTRAINT fk_cu_tru_cu_dan FOREIGN KEY (id_cu_dan)
        REFERENCES cu_dan (id_cu_dan)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_cu_tru_ho FOREIGN KEY (id_ho)
        REFERENCES ho_gia_dinh (id_ho)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_cu_tru_khoang_ngay
        CHECK (ngay_chuyen_di IS NULL OR ngay_chuyen_di > ngay_chuyen_den)
,
    CONSTRAINT fk_lich_su_cu_tru_actor FOREIGN KEY (nguoi_ghi_nhan_id)
        REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT
```

## dang_ky_tam_tru_tam_vang

```sql
id_dang_ky          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_cu_dan           BIGINT UNSIGNED NOT NULL,
    id_ho               BIGINT UNSIGNED NOT NULL COMMENT 'Ho tiep nhan tam tru hoac ho cu tru khi tam vang',
    loai_dang_ky        ENUM('TAM_TRU', 'TAM_VANG') NOT NULL,
    ngay_bat_dau        DATE NOT NULL,
    ngay_ket_thuc       DATE NULL,
    dia_chi_lien_quan   VARCHAR(255) NULL,
    ly_do               VARCHAR(255) NULL,
    nguoi_ghi_nhan_id   BIGINT UNSIGNED NOT NULL,
    tao_luc             DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id_dang_ky),
    KEY idx_tam_tru_vang_cu_dan_ngay (id_cu_dan, ngay_bat_dau, ngay_ket_thuc),
    CONSTRAINT fk_tam_tru_vang_ho FOREIGN KEY (id_ho) REFERENCES ho_gia_dinh (id_ho)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_tam_tru_vang_cu_dan FOREIGN KEY (id_cu_dan)
        REFERENCES cu_dan (id_cu_dan)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_tam_tru_vang_khoang_ngay
        CHECK (ngay_ket_thuc IS NULL OR ngay_ket_thuc >= ngay_bat_dau)
,
    CONSTRAINT fk_dang_ky_tam_tru_tam_vang_actor FOREIGN KEY (nguoi_ghi_nhan_id)
        REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT
```

## khoan_thu

```sql
id_khoan_thu       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ma_khoan_thu       VARCHAR(30) NOT NULL,
    ten_khoan_thu      VARCHAR(120) NOT NULL,
    loai_khoan_thu     ENUM('BAT_BUOC', 'TU_NGUYEN') NOT NULL,
    cach_tinh          ENUM('THEO_DIEN_TICH', 'CO_DINH_MOI_HO', 'THEO_SO_TIEN_THUC_TE') NOT NULL,
    mo_ta              VARCHAR(255) NULL,
    dang_hoat_dong     TINYINT(1) NOT NULL DEFAULT 1,
    tao_luc            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_khoan_thu),
    CONSTRAINT uq_khoan_thu_ma UNIQUE (ma_khoan_thu),
    CONSTRAINT chk_khoan_thu_cach_tinh CHECK (
        (loai_khoan_thu = 'BAT_BUOC' AND cach_tinh IN ('THEO_DIEN_TICH', 'CO_DINH_MOI_HO'))
        OR
        (loai_khoan_thu = 'TU_NGUYEN' AND cach_tinh = 'THEO_SO_TIEN_THUC_TE')
    ),
    CONSTRAINT chk_khoan_thu_dang_hoat_dong CHECK (dang_hoat_dong IN (0, 1))
```

## ky_thu

```sql
id_ky_thu          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_khoan_thu       BIGINT UNSIGNED NOT NULL,
    ma_ky_thu          VARCHAR(30) NOT NULL,
    ten_ky_thu         VARCHAR(120) NOT NULL,
    ngay_bat_dau       DATE NOT NULL,
    ngay_ket_thuc      DATE NOT NULL,
    han_dong            DATE NOT NULL,
    don_gia_ap_dung    DECIMAL(15,2) NULL COMMENT 'BAT_BUOC: don gia/so tien ap dung; TU_NGUYEN: NULL',
    don_vi_tinh        VARCHAR(30) NULL COMMENT 'Vi du: VND/m2, VND/ho',
    trang_thai         ENUM('CHUAN_BI', 'DANG_THU', 'DA_KET_THUC') NOT NULL DEFAULT 'CHUAN_BI',
    tao_luc            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_ky_thu),
    CONSTRAINT uq_ky_thu_ma UNIQUE (id_khoan_thu, ma_ky_thu),
    CONSTRAINT uq_ky_thu_khoan_thu_id UNIQUE (id_khoan_thu, id_ky_thu),
    KEY idx_ky_thu_han_dong (han_dong),
    CONSTRAINT fk_ky_thu_khoan_thu FOREIGN KEY (id_khoan_thu)
        REFERENCES khoan_thu (id_khoan_thu)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_ky_thu_ngay CHECK (ngay_ket_thuc >= ngay_bat_dau),
    CONSTRAINT chk_ky_thu_han_dong CHECK (han_dong >= ngay_bat_dau),
    CONSTRAINT chk_ky_thu_don_gia CHECK (don_gia_ap_dung IS NULL OR don_gia_ap_dung > 0)
```

## khoan_phai_thu

```sql
id_khoan_phai_thu  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_ho               BIGINT UNSIGNED NOT NULL,
    id_khoan_thu        BIGINT UNSIGNED NOT NULL,
    id_ky_thu           BIGINT UNSIGNED NOT NULL,
    dien_tich_ap_dung   DECIMAL(9,2) NULL COMMENT 'Snapshot of apartment area at receivable creation',
    don_gia_ap_dung     DECIMAL(15,2) NOT NULL COMMENT 'Snapshot of unit price at receivable creation',
    so_tien_phai_thu    DECIMAL(15,2) NOT NULL,
    so_tien_da_thu_noi_bo DECIMAL(15,2) NOT NULL DEFAULT 0.00
        COMMENT 'Bo dem noi bo do trigger cap nhat; cam ghi truc tiep tu ung dung',
    han_dong_ap_dung    DATE NOT NULL COMMENT 'Snapshot of due date at receivable creation',
    ghi_chu             VARCHAR(255) NULL,
    nguoi_lap_id        BIGINT UNSIGNED NOT NULL,
    tao_luc             DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_khoan_phai_thu),
    CONSTRAINT uq_khoan_phai_thu_theo_ho_khoan_ky UNIQUE (id_ho, id_khoan_thu, id_ky_thu),
    CONSTRAINT uq_kpt_context UNIQUE (id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu),
    KEY idx_kpt_khoan_ky (id_khoan_thu, id_ky_thu),
    KEY idx_kpt_ky (id_ky_thu),
    CONSTRAINT fk_kpt_ho FOREIGN KEY (id_ho)
        REFERENCES ho_gia_dinh (id_ho)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_kpt_ky_thu FOREIGN KEY (id_khoan_thu, id_ky_thu)
        REFERENCES ky_thu (id_khoan_thu, id_ky_thu)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_kpt_so_tien CHECK (so_tien_phai_thu > 0),
    CONSTRAINT chk_kpt_da_thu CHECK (so_tien_da_thu_noi_bo BETWEEN 0 AND so_tien_phai_thu),
    CONSTRAINT chk_kpt_dien_tich CHECK (dien_tich_ap_dung IS NULL OR dien_tich_ap_dung > 0),
    CONSTRAINT chk_kpt_don_gia CHECK (don_gia_ap_dung IS NULL OR don_gia_ap_dung > 0)
,
    CONSTRAINT fk_khoan_phai_thu_actor FOREIGN KEY (nguoi_lap_id)
        REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT
```

## giao_dich_thu

```sql
id_giao_dich       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ma_giao_dich       VARCHAR(40) NOT NULL,
    id_khoan_phai_thu  BIGINT UNSIGNED NULL,
    id_ho              BIGINT UNSIGNED NOT NULL,
    id_khoan_thu       BIGINT UNSIGNED NOT NULL,
    id_ky_thu          BIGINT UNSIGNED NOT NULL,
    so_tien            DECIMAL(15,2) NOT NULL,
    ngay_thu           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    hinh_thuc_thu      ENUM('TIEN_MAT', 'CHUYEN_KHOAN', 'KHAC') NOT NULL DEFAULT 'TIEN_MAT',
    ma_tham_chieu      VARCHAR(80) NULL,
    request_id         VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Khoa idempotency on dinh cho moi yeu cau ghi thu',
    ghi_chu            VARCHAR(255) NULL,
    nguoi_thu_id       BIGINT UNSIGNED NOT NULL,
    tao_luc            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_giao_dich),
    CONSTRAINT uq_giao_dich_ma UNIQUE (ma_giao_dich),
    CONSTRAINT uq_giao_dich_request UNIQUE (request_id),
    CONSTRAINT chk_gd_request CHECK (CHAR_LENGTH(TRIM(request_id)) > 0),
    KEY idx_gd_ho_ky (id_ho, id_ky_thu),
    KEY idx_gd_khoan_ky (id_khoan_thu, id_ky_thu),
    KEY idx_gd_ky (id_ky_thu),
    KEY idx_gd_kpt (id_khoan_phai_thu),
    KEY idx_gd_ngay_thu (ngay_thu),
    CONSTRAINT fk_gd_ho FOREIGN KEY (id_ho)
        REFERENCES ho_gia_dinh (id_ho)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_gd_ky_thu FOREIGN KEY (id_khoan_thu, id_ky_thu)
        REFERENCES ky_thu (id_khoan_thu, id_ky_thu)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    -- Composite FK prevents a payment from pointing to a receivable of another household/fee/period.
    -- For voluntary transactions id_khoan_phai_thu is NULL, so this FK is intentionally not applied.
    CONSTRAINT fk_gd_kpt_context FOREIGN KEY (id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu)
        REFERENCES khoan_phai_thu (id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_gd_so_tien CHECK (so_tien > 0)
,
    CONSTRAINT fk_giao_dich_thu_actor FOREIGN KEY (nguoi_thu_id)
        REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT
```

## huy_giao_dich

```sql
id_huy_giao_dich   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_giao_dich       BIGINT UNSIGNED NOT NULL,
    nguoi_huy_id       BIGINT UNSIGNED NOT NULL,
    thoi_diem_huy      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ly_do_huy          VARCHAR(500) NOT NULL,
    PRIMARY KEY (id_huy_giao_dich),
    CONSTRAINT uq_huy_moi_giao_dich_mot_lan UNIQUE (id_giao_dich),
    CONSTRAINT fk_huy_giao_dich FOREIGN KEY (id_giao_dich)
        REFERENCES giao_dich_thu (id_giao_dich)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_huy_nguoi CHECK (nguoi_huy_id > 0),
    CONSTRAINT chk_huy_ly_do CHECK (CHAR_LENGTH(TRIM(ly_do_huy)) > 0)
,
    CONSTRAINT fk_huy_giao_dich_actor FOREIGN KEY (nguoi_huy_id)
        REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT
```

## lich_su_doi_quan_he

```sql
id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    id_lich_su BIGINT UNSIGNED NOT NULL,
    nguoi_thuc_hien_id BIGINT UNSIGNED NOT NULL,
    audit_log_id BIGINT UNSIGNED NOT NULL,
    FOREIGN KEY (nguoi_thuc_hien_id) REFERENCES users(id),
    FOREIGN KEY (audit_log_id) REFERENCES audit_logs(id),
    quan_he_cu VARCHAR(20) NOT NULL,
    quan_he_moi VARCHAR(20) NOT NULL,
    doi_luc DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (id_lich_su) REFERENCES lich_su_cu_tru(id_lich_su)
```

