-- MySQL 8. Chạy sau 01_bluemoon_schema.sql, khi ứng dụng tạm dừng ghi.
USE bluemoon;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS lich_su_doi_quan_he (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    id_lich_su BIGINT UNSIGNED NOT NULL,
    quan_he_cu VARCHAR(20) NOT NULL,
    quan_he_moi VARCHAR(20) NOT NULL,
    doi_luc DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (id_lich_su) REFERENCES lich_su_cu_tru(id_lich_su)
) ENGINE=InnoDB;

DROP TRIGGER IF EXISTS trg_cu_tru_bu;
DROP TRIGGER IF EXISTS trg_doi_quan_he_au;
DELIMITER $$
CREATE TRIGGER trg_cu_tru_bu BEFORE UPDATE ON lich_su_cu_tru
FOR EACH ROW
BEGIN
    IF NEW.id_lich_su <> OLD.id_lich_su OR NEW.id_cu_dan <> OLD.id_cu_dan
       OR NEW.id_ho <> OLD.id_ho OR NEW.ngay_chuyen_den <> OLD.ngay_chuyen_den
       OR (OLD.ngay_chuyen_di IS NOT NULL AND NOT (NEW.ngay_chuyen_di <=> OLD.ngay_chuyen_di)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Giữ lịch sử cư trú; chỉ đóng khoảng cư trú đang mở.';
    END IF;
    IF NEW.quan_he_voi_chu_ho <> OLD.quan_he_voi_chu_ho AND
       (OLD.ngay_chuyen_di IS NOT NULL OR NEW.ngay_chuyen_di IS NOT NULL
        OR OLD.quan_he_voi_chu_ho = 'CHU_HO' OR NEW.quan_he_voi_chu_ho = 'CHU_HO') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Chỉ sửa quan hệ thường trong kỳ đang mở. Đổi chủ hộ cần quy trình riêng.';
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

CREATE TRIGGER trg_doi_quan_he_au AFTER UPDATE ON lich_su_cu_tru
FOR EACH ROW
BEGIN
    IF OLD.quan_he_voi_chu_ho <> NEW.quan_he_voi_chu_ho THEN
        INSERT INTO lich_su_doi_quan_he(id_lich_su, quan_he_cu, quan_he_moi)
        VALUES (NEW.id_lich_su, OLD.quan_he_voi_chu_ho, NEW.quan_he_voi_chu_ho);
    END IF;
END$$
DELIMITER ;
