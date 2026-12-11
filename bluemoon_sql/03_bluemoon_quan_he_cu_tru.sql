-- MySQL 8. Chạy sau 01_bluemoon_schema.sql, khi ứng dụng tạm dừng ghi.
USE bluemoon;
SET NAMES utf8mb4;

CREATE TABLE lich_su_doi_quan_he (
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
    DECLARE v_username VARCHAR(50);
    DECLARE v_audit_id BIGINT UNSIGNED;
    IF OLD.quan_he_voi_chu_ho <> NEW.quan_he_voi_chu_ho THEN
        SELECT username INTO v_username FROM users
        WHERE id = @bluemoon_actor_id AND status = 'ACTIVE' FOR SHARE;
        IF v_username IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cần actor đang hoạt động từ phiên đăng nhập.';
        END IF;
        INSERT INTO audit_logs(actor_user_id, actor_username, action, entity_type,
                               entity_id, summary, details_json)
        VALUES (@bluemoon_actor_id, v_username, 'UPDATE_RELATIONSHIP', 'RESIDENCE',
                CAST(NEW.id_lich_su AS CHAR), 'Cập nhật quan hệ trong cùng hộ',
                JSON_OBJECT('before', OLD.quan_he_voi_chu_ho, 'after', NEW.quan_he_voi_chu_ho));
        SET v_audit_id = LAST_INSERT_ID();
        INSERT INTO lich_su_doi_quan_he(id_lich_su, quan_he_cu, quan_he_moi, nguoi_thuc_hien_id, audit_log_id)
        VALUES (NEW.id_lich_su, OLD.quan_he_voi_chu_ho, NEW.quan_he_voi_chu_ho, @bluemoon_actor_id, v_audit_id);
    END IF;
END$$
CREATE TRIGGER trg_quan_he_bu BEFORE UPDATE ON lich_su_doi_quan_he
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Lịch sử quan hệ chỉ được thêm';
$$
CREATE TRIGGER trg_quan_he_bd BEFORE DELETE ON lich_su_doi_quan_he
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Lịch sử quan hệ chỉ được thêm';
$$
DELIMITER ;
