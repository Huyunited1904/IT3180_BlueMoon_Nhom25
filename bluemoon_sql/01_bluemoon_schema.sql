-- BlueMoon H + T: schema v2, MySQL 8.0.16+; UTF-8
-- Target: MySQL 8.0.16+ (CHECK constraints, generated columns)
-- Chạy sau auth_audit.sql trên database mới.

CREATE DATABASE IF NOT EXISTS bluemoon
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
USE bluemoon;
SET NAMES utf8mb4;

-- ============================================================
-- H: Apartment, household, residents and residence history
-- ============================================================

CREATE TABLE can_ho (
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
) ENGINE=InnoDB;

CREATE TABLE ho_gia_dinh (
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
) ENGINE=InnoDB;

CREATE TABLE cu_dan (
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
) ENGINE=InnoDB;

-- One row = one continuous residence period in one household.
-- Move-in creates a row; move-out closes that row by setting ngay_chuyen_di.
-- Khoảng cư trú [ngay_chuyen_den, ngay_chuyen_di); NULL = chưa có ngày kết thúc.
-- UNIQUE bảo vệ các khoảng mở; view theo ngày và kiểm tra giao nhau xử lý lịch có ngày hiệu lực.
CREATE TABLE lich_su_cu_tru (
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
) ENGINE=InnoDB;

CREATE TABLE dang_ky_tam_tru_tam_vang (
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
) ENGINE=InnoDB;

-- ============================================================
-- T: Collection items, periods, receivables, payment transactions
-- ============================================================

CREATE TABLE khoan_thu (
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
) ENGINE=InnoDB;

CREATE TABLE ky_thu (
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
) ENGINE=InnoDB;

-- Only mandatory fees generate receivables. Voluntary contributions never create debt rows.
CREATE TABLE khoan_phai_thu (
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
) ENGINE=InnoDB;

-- One row per payment/deposit. For BAT_BUOC, id_khoan_phai_thu is required.
-- For TU_NGUYEN, id_khoan_phai_thu is NULL and only the actual amount is recorded.
CREATE TABLE giao_dich_thu (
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
) ENGINE=InnoDB;

-- A cancellation is an additional immutable record, not a delete/update of the original payment.
-- One payment can be cancelled at most once. Effective totals exclude rows present here.
CREATE TABLE huy_giao_dich (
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
) ENGINE=InnoDB;

-- Enforce that the presence/absence of a receivable matches the collection-item type.
-- Service kiểm tra nghiệp vụ trước; trigger bảo vệ thêm ở CSDL.
DELIMITER $$
CREATE TRIGGER trg_ky_thu_don_gia_bi
BEFORE INSERT ON ky_thu
FOR EACH ROW
BEGIN
    DECLARE v_loai_khoan_thu VARCHAR(20) DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_loai_khoan_thu = NULL;

    SELECT loai_khoan_thu
      INTO v_loai_khoan_thu
      FROM khoan_thu
     WHERE id_khoan_thu = NEW.id_khoan_thu FOR SHARE;

    IF v_loai_khoan_thu IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Khoản thu không tồn tại.';
    ELSEIF v_loai_khoan_thu = 'BAT_BUOC'
       AND (NEW.don_gia_ap_dung IS NULL OR NEW.don_gia_ap_dung <= 0) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Kỳ thu bắt buộc phải có đơn giá dương.';
    ELSEIF v_loai_khoan_thu = 'TU_NGUYEN' AND NEW.don_gia_ap_dung IS NOT NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Kỳ đóng góp tự nguyện không dùng đơn giá bắt buộc.';
    END IF;
END$$

CREATE TRIGGER trg_kpt_chi_ap_dung_bat_buoc_bi
BEFORE INSERT ON khoan_phai_thu
FOR EACH ROW
BEGIN
    DECLARE v_loai_khoan_thu VARCHAR(20) DEFAULT NULL;
    DECLARE v_cach_tinh VARCHAR(30) DEFAULT NULL;
    DECLARE v_don_gia DECIMAL(15,2) DEFAULT NULL;
    DECLARE v_han_dong DATE DEFAULT NULL;
    DECLARE v_dien_tich DECIMAL(9,2) DEFAULT NULL;
    DECLARE v_trang_thai VARCHAR(30) DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_loai_khoan_thu = NULL;

    SELECT kt.loai_khoan_thu, kt.cach_tinh, ky.don_gia_ap_dung, ky.han_dong
      INTO v_loai_khoan_thu, v_cach_tinh, v_don_gia, v_han_dong
      FROM khoan_thu kt
      JOIN ky_thu ky ON ky.id_khoan_thu = kt.id_khoan_thu
     WHERE kt.id_khoan_thu = NEW.id_khoan_thu
       AND ky.id_ky_thu = NEW.id_ky_thu FOR SHARE;

    SELECT ca.dien_tich, h.trang_thai INTO v_dien_tich, v_trang_thai
      FROM ho_gia_dinh h JOIN can_ho ca ON ca.id_can_ho = h.id_can_ho
     WHERE h.id_ho = NEW.id_ho FOR SHARE;

    IF NEW.so_tien_da_thu_noi_bo <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khoản phải thu mới phải có số đã thu bằng 0.';
    ELSEIF v_trang_thai IS NULL OR v_trang_thai <> 'DANG_HOAT_DONG' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Chỉ lập khoản phải thu cho hộ đang hoạt động.';
    ELSEIF v_loai_khoan_thu IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Không tìm thấy khoản thu/kỳ thu tương ứng.';
    ELSEIF v_loai_khoan_thu <> 'BAT_BUOC' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Chỉ khoản thu bắt buộc mới tạo khoản phải thu.';
    ELSEIF NEW.don_gia_ap_dung IS NULL OR NOT (NEW.don_gia_ap_dung <=> v_don_gia) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Đơn giá snapshot phải khớp đơn giá kỳ thu.';
    ELSEIF NEW.han_dong_ap_dung <> v_han_dong THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Hạn đóng snapshot phải khớp hạn đóng kỳ thu.';
    ELSEIF v_cach_tinh = 'THEO_DIEN_TICH'
       AND (NEW.dien_tich_ap_dung IS NULL OR NOT (NEW.dien_tich_ap_dung <=> v_dien_tich) OR NEW.dien_tich_ap_dung <= 0
            OR NEW.so_tien_phai_thu <> ROUND(NEW.dien_tich_ap_dung * NEW.don_gia_ap_dung, 2)) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Diện tích snapshot phải đúng; tiền phải bằng diện tích nhân đơn giá.';
    ELSEIF v_cach_tinh = 'CO_DINH_MOI_HO'
       AND (NEW.dien_tich_ap_dung IS NOT NULL OR NEW.so_tien_phai_thu <> NEW.don_gia_ap_dung) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Phí cố định phải bằng đơn giá, không cần snapshot diện tích.';
    END IF;
END$$

CREATE TRIGGER trg_giao_dich_thu_phan_loai_bi
BEFORE INSERT ON giao_dich_thu
FOR EACH ROW
BEGIN
    DECLARE v_loai_khoan_thu VARCHAR(20) DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_loai_khoan_thu = NULL;

    SELECT loai_khoan_thu
      INTO v_loai_khoan_thu
      FROM khoan_thu
     WHERE id_khoan_thu = NEW.id_khoan_thu FOR SHARE;

    IF v_loai_khoan_thu IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Khoản thu không tồn tại.';
    ELSEIF v_loai_khoan_thu = 'BAT_BUOC' AND NEW.id_khoan_phai_thu IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Giao dịch bắt buộc phải gắn khoản phải thu.';
    ELSEIF v_loai_khoan_thu = 'TU_NGUYEN' AND NEW.id_khoan_phai_thu IS NOT NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Đóng góp tự nguyện không tạo khoản phải thu.';
    END IF;
END$$

-- Không đổi mã hồ sơ; không chuyển căn hộ của hồ sơ hộ đã lập.
-- Khi hộ chuyển căn hộ: chốt hồ sơ cũ và tạo hồ sơ hộ mới (giả định MVP).
CREATE TRIGGER trg_ho_bu BEFORE UPDATE ON ho_gia_dinh
FOR EACH ROW
BEGIN
    IF NOT (BINARY NEW.ma_ho <=> BINARY OLD.ma_ho) OR NEW.id_can_ho <> OLD.id_can_ho THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không đổi mã hộ hoặc căn hộ của hồ sơ đã lập.';
    END IF;
END$$

CREATE TRIGGER trg_cu_dan_bu BEFORE UPDATE ON cu_dan
FOR EACH ROW
BEGIN
    IF NOT (BINARY NEW.ma_cu_dan <=> BINARY OLD.ma_cu_dan) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không được đổi mã cư dân.';
    END IF;
END$$

-- Kiểm tra khoảng lịch sử, kể cả các khoảng đã đóng hoặc có hiệu lực tương lai.
-- Service phải khóa cư dân và hộ liên quan theo thứ tự cố định và đọc dữ liệu mới nhất
-- trước khi ghi; trigger kiểm tra thêm, không thay thế quy trình khóa ở Service.
CREATE TRIGGER trg_cu_tru_bi BEFORE INSERT ON lich_su_cu_tru
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lich_su_cu_tru ls
        WHERE ls.id_cu_dan = NEW.id_cu_dan
          AND (ls.ngay_chuyen_di IS NULL OR NEW.ngay_chuyen_den < ls.ngay_chuyen_di)
          AND (NEW.ngay_chuyen_di IS NULL OR ls.ngay_chuyen_den < NEW.ngay_chuyen_di)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Thời gian cư trú của cư dân bị chồng lấn.';
    END IF;
    IF NEW.quan_he_voi_chu_ho = 'CHU_HO' AND EXISTS (SELECT 1 FROM lich_su_cu_tru ls
        WHERE ls.id_ho = NEW.id_ho AND ls.quan_he_voi_chu_ho = 'CHU_HO'
          AND (ls.ngay_chuyen_di IS NULL OR NEW.ngay_chuyen_den < ls.ngay_chuyen_di)
          AND (NEW.ngay_chuyen_di IS NULL OR ls.ngay_chuyen_den < NEW.ngay_chuyen_di)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Hộ đã có chủ hộ trong khoảng thời gian này.';
    END IF;
END$$

CREATE TRIGGER trg_cu_tru_bu BEFORE UPDATE ON lich_su_cu_tru
FOR EACH ROW
BEGIN
    IF NEW.id_lich_su <> OLD.id_lich_su OR NEW.id_cu_dan <> OLD.id_cu_dan
       OR NEW.id_ho <> OLD.id_ho OR NEW.ngay_chuyen_den <> OLD.ngay_chuyen_den
       OR NEW.quan_he_voi_chu_ho <> OLD.quan_he_voi_chu_ho
       OR (OLD.ngay_chuyen_di IS NOT NULL AND NOT (NEW.ngay_chuyen_di <=> OLD.ngay_chuyen_di)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Giữ lịch sử cư trú; chỉ đóng khoảng cư trú đang mở.';
    END IF;
    IF EXISTS (SELECT 1 FROM lich_su_cu_tru ls
        WHERE ls.id_lich_su <> OLD.id_lich_su AND ls.id_cu_dan = NEW.id_cu_dan
          AND (ls.ngay_chuyen_di IS NULL OR NEW.ngay_chuyen_den < ls.ngay_chuyen_di)
          AND (NEW.ngay_chuyen_di IS NULL OR ls.ngay_chuyen_den < NEW.ngay_chuyen_di)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Thời gian cư trú của cư dân bị chồng lấn.';
    END IF;
    IF NEW.quan_he_voi_chu_ho = 'CHU_HO' AND EXISTS (SELECT 1 FROM lich_su_cu_tru ls
        WHERE ls.id_lich_su <> OLD.id_lich_su AND ls.id_ho = NEW.id_ho AND ls.quan_he_voi_chu_ho = 'CHU_HO'
          AND (ls.ngay_chuyen_di IS NULL OR NEW.ngay_chuyen_den < ls.ngay_chuyen_di)
          AND (NEW.ngay_chuyen_di IS NULL OR ls.ngay_chuyen_den < NEW.ngay_chuyen_di)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Hộ đã có chủ hộ trong khoảng thời gian này.';
    END IF;
END$$

CREATE TRIGGER trg_cu_tru_bd BEFORE DELETE ON lich_su_cu_tru
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không được xóa lịch sử cư trú.';
END$$

-- Khóa loại và phương pháp tính sau khi có kỳ; cấu hình kỳ đã phát sinh dữ liệu được giữ nguyên.
CREATE TRIGGER trg_khoan_thu_bu BEFORE UPDATE ON khoan_thu
FOR EACH ROW
BEGIN
    IF (NEW.loai_khoan_thu <> OLD.loai_khoan_thu OR NEW.cach_tinh <> OLD.cach_tinh)
       AND EXISTS (SELECT 1 FROM ky_thu WHERE id_khoan_thu = OLD.id_khoan_thu FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khoản thu đã có kỳ, không đổi loại hoặc cách tính.';
    END IF;
END$$

CREATE TRIGGER trg_ky_thu_don_gia_bu BEFORE UPDATE ON ky_thu
FOR EACH ROW
BEGIN
    DECLARE v_loai VARCHAR(20) DEFAULT NULL;
    SELECT loai_khoan_thu INTO v_loai FROM khoan_thu WHERE id_khoan_thu = NEW.id_khoan_thu FOR SHARE;
    IF v_loai IS NULL OR (v_loai = 'BAT_BUOC' AND (NEW.don_gia_ap_dung IS NULL OR NEW.don_gia_ap_dung <= 0))
       OR (v_loai = 'TU_NGUYEN' AND NEW.don_gia_ap_dung IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Đơn giá không phù hợp với loại khoản thu.';
    END IF;
    IF (EXISTS (SELECT 1 FROM khoan_phai_thu WHERE id_ky_thu = OLD.id_ky_thu FOR SHARE)
        OR EXISTS (SELECT 1 FROM giao_dich_thu WHERE id_ky_thu = OLD.id_ky_thu FOR SHARE))
       AND (NEW.id_khoan_thu <> OLD.id_khoan_thu OR NEW.ma_ky_thu <> OLD.ma_ky_thu
        OR NOT (NEW.don_gia_ap_dung <=> OLD.don_gia_ap_dung)
        OR NOT (NEW.don_vi_tinh <=> OLD.don_vi_tinh)
        OR NEW.ngay_bat_dau <> OLD.ngay_bat_dau OR NEW.ngay_ket_thuc <> OLD.ngay_ket_thuc
        OR NEW.han_dong <> OLD.han_dong) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Kỳ đã có dữ liệu thu, không đổi cấu hình đã áp dụng.';
    END IF;
END$$

-- Khoản phải thu đã lập: snapshot bất biến, chỉ ghi chú và bộ đếm nội bộ được cập nhật.
CREATE TRIGGER trg_kpt_bu BEFORE UPDATE ON khoan_phai_thu
FOR EACH ROW
BEGIN
    IF NEW.id_khoan_phai_thu <> OLD.id_khoan_phai_thu OR NEW.id_ho <> OLD.id_ho
       OR NEW.id_khoan_thu <> OLD.id_khoan_thu OR NEW.id_ky_thu <> OLD.id_ky_thu
       OR NOT (NEW.dien_tich_ap_dung <=> OLD.dien_tich_ap_dung)
       OR NOT (NEW.don_gia_ap_dung <=> OLD.don_gia_ap_dung)
       OR NEW.so_tien_phai_thu <> OLD.so_tien_phai_thu OR NEW.han_dong_ap_dung <> OLD.han_dong_ap_dung
       OR NOT (NEW.nguoi_lap_id <=> OLD.nguoi_lap_id) OR NEW.tao_luc <> OLD.tao_luc THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không được sửa dữ liệu gốc của khoản phải thu đã lập.';
    END IF;
END$$

CREATE TRIGGER trg_kpt_bd BEFORE DELETE ON khoan_phai_thu
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không được xóa khoản phải thu đã lập.';
END$$

-- Atomic UPDATE khóa dòng khoản phải thu. Nếu hai giao dịch đến cùng lúc,
-- giao dịch thứ hai kiểm tra số dư sau khi giao dịch thứ nhất commit.
-- AFTER INSERT bảo đảm không tăng bộ đếm khi INSERT bị bỏ qua do khóa duy nhất.
CREATE TRIGGER trg_gd_ai AFTER INSERT ON giao_dich_thu
FOR EACH ROW
BEGIN
    IF NEW.id_khoan_phai_thu IS NOT NULL THEN
        UPDATE khoan_phai_thu SET so_tien_da_thu_noi_bo = so_tien_da_thu_noi_bo + NEW.so_tien
         WHERE id_khoan_phai_thu = NEW.id_khoan_phai_thu
           AND NEW.so_tien <= so_tien_phai_thu - so_tien_da_thu_noi_bo;
        IF ROW_COUNT() <> 1 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Số tiền đóng vượt số tiền còn thiếu.';
        END IF;
    END IF;
END$$

CREATE TRIGGER trg_gd_bu BEFORE UPDATE ON giao_dich_thu
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không sửa giao dịch đã ghi nhận; hãy hủy và ghi lại.';
END$$
CREATE TRIGGER trg_gd_bd BEFORE DELETE ON giao_dich_thu
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không xóa giao dịch thu tiền.';
END$$

CREATE TRIGGER trg_huy_bi BEFORE INSERT ON huy_giao_dich
FOR EACH ROW
BEGIN
    DECLARE v_ngay_thu DATETIME DEFAULT NULL;
    SELECT ngay_thu INTO v_ngay_thu FROM giao_dich_thu WHERE id_giao_dich = NEW.id_giao_dich;
    IF v_ngay_thu IS NULL OR NEW.thoi_diem_huy < v_ngay_thu THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Giao dịch không tồn tại hoặc thời điểm hủy không hợp lệ.';
    END IF;
END$$
CREATE TRIGGER trg_huy_ai AFTER INSERT ON huy_giao_dich
FOR EACH ROW
BEGIN
    DECLARE v_kpt BIGINT UNSIGNED DEFAULT NULL;
    DECLARE v_tien DECIMAL(15,2);
    SELECT id_khoan_phai_thu, so_tien INTO v_kpt, v_tien
      FROM giao_dich_thu WHERE id_giao_dich = NEW.id_giao_dich;
    IF v_kpt IS NOT NULL THEN
        UPDATE khoan_phai_thu SET so_tien_da_thu_noi_bo = so_tien_da_thu_noi_bo - v_tien
         WHERE id_khoan_phai_thu = v_kpt AND so_tien_da_thu_noi_bo >= v_tien;
        IF ROW_COUNT() <> 1 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Số dư nội bộ không nhất quán; không thể hủy.';
        END IF;
    END IF;
END$$
CREATE TRIGGER trg_huy_bu BEFORE UPDATE ON huy_giao_dich
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không sửa thông tin hủy giao dịch.';
END$$
CREATE TRIGGER trg_huy_bd BEFORE DELETE ON huy_giao_dich
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không xóa thông tin hủy giao dịch.';
END$$
DELIMITER ;

-- ============================================================
-- Read models for fee statistics. Cancelled transactions are excluded.
-- ============================================================

CREATE OR REPLACE VIEW v_tong_hop_khoan_phai_thu AS
SELECT
    kpt.id_khoan_phai_thu,
    kpt.id_ho,
    kpt.id_khoan_thu,
    kpt.id_ky_thu,
    kpt.dien_tich_ap_dung,
    kpt.don_gia_ap_dung,
    kpt.so_tien_phai_thu,
    kpt.han_dong_ap_dung,
    COALESCE(tt.so_tien_da_thu, 0.00) AS so_tien_da_thu,
    (kpt.so_tien_phai_thu - COALESCE(tt.so_tien_da_thu, 0.00)) AS so_tien_con_thieu,
    CASE
        WHEN COALESCE(tt.so_tien_da_thu, 0.00) = 0 THEN 'CHUA_DONG'
        WHEN COALESCE(tt.so_tien_da_thu, 0.00) < kpt.so_tien_phai_thu THEN 'DONG_MOT_PHAN'
        WHEN COALESCE(tt.so_tien_da_thu, 0.00) = kpt.so_tien_phai_thu THEN 'DA_DONG_DU'
        ELSE 'THU_VUOT'
    END AS trang_thai_thanh_toan
FROM khoan_phai_thu kpt
LEFT JOIN (
    SELECT gd.id_khoan_phai_thu, SUM(gd.so_tien) AS so_tien_da_thu
      FROM giao_dich_thu gd
     WHERE gd.id_khoan_phai_thu IS NOT NULL
       AND NOT EXISTS (
           SELECT 1 FROM huy_giao_dich hgd
            WHERE hgd.id_giao_dich = gd.id_giao_dich
       )
     GROUP BY gd.id_khoan_phai_thu
) tt ON tt.id_khoan_phai_thu = kpt.id_khoan_phai_thu;

CREATE OR REPLACE VIEW v_tong_hop_dong_gop_tu_nguyen AS
SELECT
    gd.id_ho,
    gd.id_khoan_thu,
    gd.id_ky_thu,
    SUM(gd.so_tien) AS tong_tien_dong_gop
FROM giao_dich_thu gd
JOIN khoan_thu kt ON kt.id_khoan_thu = gd.id_khoan_thu
WHERE kt.loai_khoan_thu = 'TU_NGUYEN'
  AND NOT EXISTS (
      SELECT 1 FROM huy_giao_dich hgd
       WHERE hgd.id_giao_dich = gd.id_giao_dich
  )
GROUP BY gd.id_ho, gd.id_khoan_thu, gd.id_ky_thu;

-- Thành viên hiện tại theo ngày hiệu lực; không dựa vào ngày kết thúc NULL.
CREATE OR REPLACE VIEW v_cu_dan_hien_tai AS
SELECT ls.id_lich_su, ls.id_cu_dan, ls.id_ho, ls.quan_he_voi_chu_ho,
       ls.ngay_chuyen_den, ls.ngay_chuyen_di
FROM lich_su_cu_tru ls
WHERE ls.ngay_chuyen_den <= CURRENT_DATE
  AND (ls.ngay_chuyen_di IS NULL OR CURRENT_DATE < ls.ngay_chuyen_di);

-- Giao dịch và biên nhận: có trạng thái hủy suy ra từ bảng hủy.
CREATE OR REPLACE VIEW v_giao_dich_thu AS
SELECT gd.*, CASE WHEN hg.id_huy_giao_dich IS NULL THEN 'CO_HIEU_LUC' ELSE 'DA_HUY' END AS trang_thai,
       hg.nguoi_huy_id, hg.thoi_diem_huy, hg.ly_do_huy
FROM giao_dich_thu gd LEFT JOIN huy_giao_dich hg ON hg.id_giao_dich = gd.id_giao_dich;

-- Integration note:
-- nguoi_ghi_nhan_id / nguoi_lap_id / nguoi_thu_id / nguoi_huy_id are logical references only.
-- After Nhat Huy confirms the account table name and PK, add FKs to that table and make
-- actor columns NOT NULL where the agreed workflow requires an authenticated actor.
