-- Chạy sau auth_audit → 01 → 03 → 02, chỉ trên database kiểm thử.
-- Các thay đổi dữ liệu được ROLLBACK; procedure kiểm thử được xóa cuối script.
USE bluemoon;
SET NAMES utf8mb4;
DELIMITER $$
DROP PROCEDURE IF EXISTS bm_test_reject$$
CREATE PROCEDURE bm_test_reject(IN p_name VARCHAR(100), IN p_sql TEXT, IN p_errno INT)
BEGIN
    DECLARE v_errno INT DEFAULT 0;
    SAVEPOINT bm_case;
    SET @bm_sql = p_sql;
    PREPARE bm_stmt FROM @bm_sql;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION
        BEGIN
            GET DIAGNOSTICS CONDITION 1 v_errno = MYSQL_ERRNO;
        END;
        EXECUTE bm_stmt;
    END;
    DEALLOCATE PREPARE bm_stmt;
    ROLLBACK TO SAVEPOINT bm_case;
    RELEASE SAVEPOINT bm_case;
    SELECT p_name AS test_case, IF(v_errno = p_errno, 'PASS', 'FAIL') AS ket_qua,
           p_errno AS loi_mong_doi, v_errno AS loi_thuc_te;
END$$
DROP PROCEDURE IF EXISTS bm_test_assert$$
CREATE PROCEDURE bm_test_assert(IN p_name VARCHAR(100), IN p_ok BOOLEAN)
BEGIN
    SELECT p_name AS test_case, IF(p_ok = 1, 'PASS', 'FAIL') AS ket_qua;
END$$
DELIMITER ;
START TRANSACTION;

-- H: mã hồ sơ, diện tích, căn hộ, lịch sử và ngày hiệu lực.
CALL bm_test_reject('Trùng mã hộ', 'INSERT INTO ho_gia_dinh (ma_ho,id_can_ho,sdt_lien_he,trang_thai) VALUES (''HD001'',1,''0901000000'',''NGUNG_HOAT_DONG'')', 1062);
CALL bm_test_reject('Trùng mã cư dân', 'INSERT INTO cu_dan (ma_cu_dan,ho_ten) VALUES (''CD001'',''Test'')', 1062);
CALL bm_test_reject('Diện tích âm', 'UPDATE can_ho SET dien_tich=-1 WHERE id_can_ho=1',3819);
CALL bm_test_reject('Hai hộ hoạt động một căn hộ', 'INSERT INTO ho_gia_dinh (ma_ho,id_can_ho,sdt_lien_he) VALUES (''TEST-HO'',1,''0901000000'')',1062);
CALL bm_test_reject('Đổi mã hộ', 'UPDATE ho_gia_dinh SET ma_ho=''TEST'' WHERE id_ho=1',1644);
CALL bm_test_reject('Đổi mã cư dân', 'UPDATE cu_dan SET ma_cu_dan=''TEST'' WHERE id_cu_dan=1',1644);
CALL bm_test_reject('Hai chủ hộ cùng khoảng', 'INSERT INTO lich_su_cu_tru (id_cu_dan,id_ho,quan_he_voi_chu_ho,ngay_chuyen_den,nguoi_ghi_nhan_id) VALUES (3,1,''CHU_HO'',''2026-02-01'',1)',1644);
CALL bm_test_reject('Lịch sử đã đóng chồng lấn', 'INSERT INTO lich_su_cu_tru (id_cu_dan,id_ho,quan_he_voi_chu_ho,ngay_chuyen_den,ngay_chuyen_di,nguoi_ghi_nhan_id) VALUES (3,1,''KHAC'',''2025-06-01'',''2025-07-01'',1)',1644);
CALL bm_test_reject('Xóa lịch sử cư trú', 'DELETE FROM lich_su_cu_tru WHERE id_lich_su=3',1644);
CALL bm_test_reject('Tạm vắng ngày kết thúc sai', 'INSERT INTO dang_ky_tam_tru_tam_vang (id_cu_dan,loai_dang_ky,ngay_bat_dau,ngay_ket_thuc,nguoi_ghi_nhan_id,id_ho) VALUES (1,''TAM_VANG'',''2026-12-10'',''2026-12-01'',1,1)',3819);
CALL bm_test_assert('Giữ hộ cũ và hộ mới cùng căn hộ', (SELECT COUNT(*)=2 FROM ho_gia_dinh WHERE id_can_ho=2));
-- Lưu trạng thái trước khi thử chuyển đi trong tương lai.
SAVEPOINT bm_future_move_out;
UPDATE lich_su_cu_tru SET ngay_chuyen_di = CURRENT_DATE + INTERVAL 1 DAY WHERE id_lich_su=2;
CALL bm_test_assert('Chuyển đi tương lai vẫn hiện hôm nay', (SELECT COUNT(*)=1 FROM v_cu_dan_hien_tai WHERE id_cu_dan=2));
-- Khôi phục dữ liệu cho các ca kiểm thử tiếp theo.
ROLLBACK TO SAVEPOINT bm_future_move_out;
RELEASE SAVEPOINT bm_future_move_out;

-- T: kiểm tra snapshot, phân loại, trùng khoản và bảo vệ dữ liệu.
CALL bm_test_reject('Trùng khoản phải thu', 'INSERT INTO khoan_phai_thu (id_ho,id_khoan_thu,id_ky_thu,dien_tich_ap_dung,don_gia_ap_dung,so_tien_phai_thu,han_dong_ap_dung,nguoi_lap_id) VALUES (1,1,1,70,10000,700000,''2026-11-15'',1)',1062);
CALL bm_test_reject('Snapshot diện tích sai', 'INSERT INTO khoan_phai_thu (id_ho,id_khoan_thu,id_ky_thu,dien_tich_ap_dung,don_gia_ap_dung,so_tien_phai_thu,han_dong_ap_dung,nguoi_lap_id) VALUES (4,1,1,60,10000,600000,''2026-11-15'',1)',1644);
CALL bm_test_reject('Tự nguyện không tạo nợ', 'INSERT INTO khoan_phai_thu (id_ho,id_khoan_thu,id_ky_thu,don_gia_ap_dung,so_tien_phai_thu,han_dong_ap_dung,nguoi_lap_id) VALUES (4,2,3,10000,10000,''2026-12-31'',1)',1644);
CALL bm_test_reject('Sửa đơn giá kỳ cũ', 'UPDATE ky_thu SET don_gia_ap_dung=20000 WHERE id_ky_thu=1',1644);
CALL bm_test_reject('Đơn giá bắt buộc NULL', 'UPDATE ky_thu SET don_gia_ap_dung=NULL WHERE id_ky_thu=1',1644);
CALL bm_test_reject('Sửa số tiền snapshot', 'UPDATE khoan_phai_thu SET so_tien_phai_thu=800000 WHERE id_khoan_phai_thu=1',1644);
CALL bm_test_reject('Đổi loại khoản thu đã có kỳ', 'UPDATE khoan_thu SET loai_khoan_thu=''TU_NGUYEN'',cach_tinh=''THEO_SO_TIEN_THUC_TE'' WHERE id_khoan_thu=1',1644);
UPDATE can_ho SET dien_tich=75 WHERE id_can_ho=1;
CALL bm_test_assert('Sửa diện tích không đổi khoản cũ', (SELECT dien_tich_ap_dung=70 AND so_tien_phai_thu=700000 FROM khoan_phai_thu WHERE id_khoan_phai_thu=1));

-- Giao dịch: khoản 2 đang còn thiếu 700.000 sau khi hủy giao dịch mẫu.
CALL bm_test_reject('Thu âm', 'INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES (''TEST-AM'',''test-am'',2,1,1,2,-1,1)',3819);
CALL bm_test_reject('Thu bằng 0', 'INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES (''TEST-0'',''test-0'',2,1,1,2,0,1)',3819);
CALL bm_test_reject('Thu vượt số còn thiếu', 'INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES (''TEST-VUOT'',''test-vuot'',2,1,1,2,700001,1)',1644);
CALL bm_test_reject('Gửi lại cùng request ID', 'INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES (''TEST-RETRY'',''seed-request-3'',2,1,1,2,1,1)',1062);
CALL bm_test_reject('Sai hộ của khoản phải thu', 'INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES (''TEST-SAIHO'',''test-saiho'',2,3,1,2,1,1)',1452);
CALL bm_test_reject('Sửa giao dịch', 'UPDATE giao_dich_thu SET so_tien=1 WHERE id_giao_dich=1',1644);
CALL bm_test_reject('Xóa giao dịch', 'DELETE FROM giao_dich_thu WHERE id_giao_dich=1',1644);
CALL bm_test_reject('Hủy lần hai', 'INSERT INTO huy_giao_dich (id_giao_dich,nguoi_huy_id,thoi_diem_huy,ly_do_huy) VALUES (3,1,''2026-12-04 09:00:00'',''Test'')',1062);
CALL bm_test_reject('Hủy thiếu lý do', 'INSERT INTO huy_giao_dich (id_giao_dich,nguoi_huy_id,thoi_diem_huy,ly_do_huy) VALUES (1,1,''2026-12-04 09:00:00'','''')',3819);
CALL bm_test_reject('Hủy thiếu người hủy', 'INSERT INTO huy_giao_dich (id_giao_dich,nguoi_huy_id,thoi_diem_huy,ly_do_huy) VALUES (1,NULL,''2026-12-04 09:00:00'',''Test'')',1048);
CALL bm_test_reject('Xóa bản ghi hủy', 'DELETE FROM huy_giao_dich WHERE id_giao_dich=3',1644);
CALL bm_test_reject('Sửa bản ghi hủy', 'UPDATE huy_giao_dich SET ly_do_huy=''Test'' WHERE id_giao_dich=3',1644);
CALL bm_test_assert('Giao dịch mẫu đã hủy không tính thu', (SELECT so_tien_da_thu=0 AND so_tien_con_thieu=700000 FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu=2));
CALL bm_test_assert('Đóng góp riêng, không có công nợ', (SELECT COUNT(*)=0 FROM khoan_phai_thu WHERE id_khoan_thu=2));
CALL bm_test_assert('Đóng góp mẫu 100.000', (SELECT SUM(tong_tien_dong_gop)=100000 FROM v_tong_hop_dong_gop_tu_nguyen));

SAVEPOINT bm_payment;
INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,ngay_thu,nguoi_thu_id)
VALUES ('TEST-THU-1','test-thu-1',2,1,1,2,300000,'2026-12-05 09:00:00',1);
SET @bm_gd1=LAST_INSERT_ID();
CALL bm_test_assert('Đóng một phần', (SELECT so_tien_da_thu=300000 AND so_tien_con_thieu=400000 FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu=2));
CALL bm_test_reject('Thu vượt sau đóng một phần', 'INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES (''TEST-VUOT-2'',''test-vuot-2'',2,1,1,2,400001,1)',1644);
INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,ngay_thu,nguoi_thu_id)
VALUES ('TEST-THU-2','test-thu-2',2,1,1,2,400000,'2026-12-05 10:00:00',1);
CALL bm_test_assert('Đóng đủ', (SELECT so_tien_da_thu=700000 AND so_tien_con_thieu=0 FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu=2));
INSERT INTO huy_giao_dich (id_giao_dich,nguoi_huy_id,thoi_diem_huy,ly_do_huy)
VALUES (@bm_gd1,1,'2026-12-05 11:00:00','Kiểm thử hủy');
CALL bm_test_assert('Hủy làm tăng lại số còn thiếu', (SELECT so_tien_da_thu=400000 AND so_tien_con_thieu=300000 FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu=2));
CALL bm_test_assert('Bộ đếm khớp giao dịch hiệu lực', (SELECT COUNT(*)=0 FROM khoan_phai_thu k JOIN v_tong_hop_khoan_phai_thu v USING(id_khoan_phai_thu) WHERE k.so_tien_da_thu_noi_bo<>v.so_tien_da_thu));
ROLLBACK TO SAVEPOINT bm_payment;
CALL bm_test_assert('Rollback cả giao dịch và bộ đếm', (SELECT so_tien_da_thu_noi_bo=0 FROM khoan_phai_thu WHERE id_khoan_phai_thu=2));
SET @bluemoon_actor_id = 1;
SAVEPOINT relation_case;
UPDATE lich_su_cu_tru SET quan_he_voi_chu_ho='KHAC' WHERE id_lich_su=2;
CALL bm_test_assert('Quan hệ có actor và audit',
 (SELECT COUNT(*)=1 FROM lich_su_doi_quan_he h JOIN audit_logs a ON a.id=h.audit_log_id
 WHERE h.id_lich_su=2 AND h.quan_he_cu='VO_CHONG' AND h.quan_he_moi='KHAC' AND a.actor_user_id=1));
CALL bm_test_reject('Chặn sửa lịch sử', 'UPDATE lich_su_doi_quan_he SET quan_he_moi=''CON''',1644);
CALL bm_test_reject('Chặn xóa lịch sử', 'DELETE FROM lich_su_doi_quan_he',1644);
ROLLBACK TO SAVEPOINT relation_case;
CALL bm_test_assert('Rollback lịch sử', (SELECT COUNT(*)=0 FROM lich_su_doi_quan_he WHERE id_lich_su=2));
CALL bm_test_assert('Rollback audit', (SELECT COUNT(*)=0 FROM audit_logs WHERE action='UPDATE_RELATIONSHIP' AND entity_id='2'));
CALL bm_test_reject('Chặn sửa kỳ đóng', 'UPDATE lich_su_cu_tru SET quan_he_voi_chu_ho=''CON'' WHERE id_lich_su=3',1644);
CALL bm_test_reject('Chặn đổi chủ hộ trực tiếp', 'UPDATE lich_su_cu_tru SET quan_he_voi_chu_ho=''CHU_HO'' WHERE id_lich_su=2',1644);
CALL bm_test_reject('Hộ US07 bắt buộc','UPDATE dang_ky_tam_tru_tam_vang SET id_ho=NULL WHERE id_dang_ky=1',1048);
UPDATE dang_ky_tam_tru_tam_vang SET ly_do='Test',version=version+1 WHERE id_dang_ky=1 AND version=0;
SET @first_update=ROW_COUNT();
UPDATE dang_ky_tam_tru_tam_vang SET ly_do='Stale',version=version+1 WHERE id_dang_ky=1 AND version=0;
SET @second_update=ROW_COUNT();
CALL bm_test_assert('Version cũ bị từ chối', @first_update=1 AND @second_update=0);
SET @bluemoon_actor_id=NULL;

ROLLBACK;
DROP PROCEDURE bm_test_assert;
DROP PROCEDURE bm_test_reject;

-- Kiểm thử đồng thời (2 session, DB test, sau seed):
-- A: START TRANSACTION; SELECT id_khoan_phai_thu FROM khoan_phai_thu WHERE id_khoan_phai_thu=2 FOR UPDATE;
-- A: INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES ('TEST-A','test-a',2,1,1,2,500000,1);
-- B: START TRANSACTION; SELECT id_khoan_phai_thu FROM khoan_phai_thu WHERE id_khoan_phai_thu=2 FOR UPDATE; -- chờ A
-- A: COMMIT;
-- B: INSERT INTO giao_dich_thu (ma_giao_dich,request_id,id_khoan_phai_thu,id_ho,id_khoan_thu,id_ky_thu,so_tien,nguoi_thu_id) VALUES ('TEST-B','test-b',2,1,1,2,300000,1); -- SQLSTATE 45000 (errno 1644)
-- B: ROLLBACK;
-- Kiểm tra đã thu 500000, còn 200000; reset DB test sau khi chạy thử đồng thời.
