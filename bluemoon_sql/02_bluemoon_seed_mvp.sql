-- BlueMoon - sample records for MVP flow
-- Chạy sau auth → 01 → 03 trên DB mới. Tài khoản admin ID 1 phải tồn tại.
USE bluemoon;
SET NAMES utf8mb4;
START TRANSACTION;

-- H: create an apartment, household and residents
INSERT INTO can_ho
    (id_can_ho, ma_can_ho, toa_nha, tang, dien_tich, ghi_chu)
VALUES
    (1, 'A-101', 'A', 1, 70.00, 'Can ho mau cho kiem thu MVP');

INSERT INTO ho_gia_dinh
    (id_ho, ma_ho, id_can_ho, sdt_lien_he, email_lien_he)
VALUES
    (1, 'HD001', 1, '0901000001', 'hd001@example.test');

INSERT INTO cu_dan
    (id_cu_dan, ma_cu_dan, ho_ten, ngay_sinh, gioi_tinh, so_dinh_danh, so_dien_thoai)
VALUES
    (1, 'CD001', 'Nguyen Van An', '1985-04-12', 'NAM', '001085000001', '0901000002'),
    (2, 'CD002', 'Tran Thi Binh', '1987-08-20', 'NU', '001087000002', '0901000003');

INSERT INTO lich_su_cu_tru
    (id_lich_su, id_cu_dan, id_ho, quan_he_voi_chu_ho, ngay_chuyen_den, nguoi_ghi_nhan_id)
VALUES
    (1, 1, 1, 'CHU_HO', '2025-01-01', 1),
    (2, 2, 1, 'VO_CHONG', '2025-01-01', 1);

-- T: create a mandatory area-based collection item and November 2026 period.
INSERT INTO khoan_thu
    (id_khoan_thu, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, cach_tinh, mo_ta)
VALUES
    (1, 'KT-QL', 'Phi quan ly', 'BAT_BUOC', 'THEO_DIEN_TICH', 'Tinh theo dien tich can ho x don gia ky thu'),
    (2, 'KT-KH', 'Dong gop quy khuyen hoc', 'TU_NGUYEN', 'THEO_SO_TIEN_THUC_TE', 'Dong gop tuy tam theo dot');

INSERT INTO ky_thu
    (id_ky_thu, id_khoan_thu, ma_ky_thu, ten_ky_thu, ngay_bat_dau, ngay_ket_thuc, han_dong, don_gia_ap_dung, don_vi_tinh, trang_thai)
VALUES
    (1, 1, '2026-11', 'Phi quan ly thang 11/2026', '2026-11-01', '2026-11-30', '2026-11-15', 10000.00, 'VND/m2', 'DANG_THU'),
    (2, 1, '2026-12', 'Phi quan ly thang 12/2026', '2026-12-01', '2026-12-31', '2026-12-15', 10000.00, 'VND/m2', 'DANG_THU'),
    (3, 2, 'DOT-2026-KH', 'Dot dong gop quy khuyen hoc 2026', '2026-11-01', '2026-12-31', '2026-12-31', NULL, NULL, 'DANG_THU');

-- 70 m2 x 10,000 VND/m2 = 700,000 VND. Values are snapshots, not live references.
INSERT INTO khoan_phai_thu
    (id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu, dien_tich_ap_dung, don_gia_ap_dung, so_tien_phai_thu, han_dong_ap_dung, ghi_chu, nguoi_lap_id)
VALUES
    (1, 1, 1, 1, 70.00, 10000.00, 700000.00, '2026-11-15', 'Snapshot phi quan ly thang 11', 1),
    (2, 1, 1, 2, 70.00, 10000.00, 700000.00, '2026-12-15', 'Snapshot phi quan ly thang 12 - dung de thu nghiem huy', 1);

-- MVP step 1: household pays 300,000 VND (partial payment; outstanding = 400,000 VND).
INSERT INTO giao_dich_thu
    (id_giao_dich, ma_giao_dich, request_id, id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu, so_tien, ngay_thu, hinh_thuc_thu, ghi_chu, nguoi_thu_id)
VALUES
    (1, 'GD-202611-0001', 'seed-request-1', 1, 1, 1, 1, 300000.00, '2026-11-05 09:00:00', 'TIEN_MAT', 'Lan dong thu nhat - dong mot phan', 1);

SELECT 'SAU LAN DONG 300.000' AS buoc_kiem_thu, id_khoan_phai_thu, so_tien_phai_thu, so_tien_da_thu, so_tien_con_thieu, trang_thai_thanh_toan
FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu = 1;

-- MVP step 2: household pays the remaining 400,000 VND (fully paid).
INSERT INTO giao_dich_thu
    (id_giao_dich, ma_giao_dich, request_id, id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu, so_tien, ngay_thu, hinh_thuc_thu, ghi_chu, nguoi_thu_id)
VALUES
    (2, 'GD-202611-0002', 'seed-request-2', 1, 1, 1, 1, 400000.00, '2026-11-10 10:30:00', 'CHUYEN_KHOAN', 'Lan dong thu hai - dong du', 1);

SELECT 'SAU KHI DONG DU 700.000' AS buoc_kiem_thu, id_khoan_phai_thu, so_tien_phai_thu, so_tien_da_thu, so_tien_con_thieu, trang_thai_thanh_toan
FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu = 1;

-- MVP step 3: another 300,000 VND payment is mistakenly recorded for December, then cancelled.
INSERT INTO giao_dich_thu
    (id_giao_dich, ma_giao_dich, request_id, id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu, so_tien, ngay_thu, hinh_thuc_thu, ghi_chu, nguoi_thu_id)
VALUES
    (3, 'GD-202612-0001', 'seed-request-3', 2, 1, 1, 2, 300000.00, '2026-12-03 08:45:00', 'TIEN_MAT', 'Giao dich ghi nham can huy', 1);

INSERT INTO huy_giao_dich
    (id_huy_giao_dich, id_giao_dich, nguoi_huy_id, thoi_diem_huy, ly_do_huy)
VALUES
    (1, 3, 1, '2026-12-03 09:15:00', 'Ghi nham giao dich; huy de ghi nhan lai dung thong tin.');

SELECT 'SAU KHI HUY GIAO DICH 300.000' AS buoc_kiem_thu, id_khoan_phai_thu, so_tien_phai_thu, so_tien_da_thu, so_tien_con_thieu, trang_thai_thanh_toan
FROM v_tong_hop_khoan_phai_thu WHERE id_khoan_phai_thu = 2;

-- Voluntary contribution: record only the actual amount; no receivable/debt row is created.
INSERT INTO giao_dich_thu
    (id_giao_dich, ma_giao_dich, request_id, id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu, so_tien, ngay_thu, hinh_thuc_thu, ghi_chu, nguoi_thu_id)
VALUES
    (4, 'GD-2026-KH-0001', 'seed-request-4', NULL, 1, 2, 3, 100000.00, '2026-11-12 14:00:00', 'TIEN_MAT', 'Dong gop tu nguyen 100.000 VND', 1);

SELECT 'TONG DONG GOP TU NGUYEN' AS buoc_kiem_thu, id_ho, id_khoan_thu, id_ky_thu, tong_tien_dong_gop
FROM v_tong_hop_dong_gop_tu_nguyen;

-- Hộ cũ và hộ mới ở cùng căn hộ; cư dân chuyển đi vẫn còn hồ sơ.
INSERT INTO can_ho (id_can_ho, ma_can_ho, toa_nha, tang, dien_tich)
VALUES (2, 'A-102', 'A', 1, 65.00), (3, 'B-201', 'B', 2, 80.00);
INSERT INTO ho_gia_dinh (id_ho, ma_ho, id_can_ho, sdt_lien_he, trang_thai)
VALUES (2, 'HD002', 2, '0901000004', 'NGUNG_HOAT_DONG'),
       (3, 'HD003', 2, '0901000005', 'DANG_HOAT_DONG'),
       (4, 'HD004', 3, '0901000006', 'DANG_HOAT_DONG');
INSERT INTO cu_dan (id_cu_dan, ma_cu_dan, ho_ten, gioi_tinh)
VALUES (3, 'CD003', 'Phạm Văn Cường', 'NAM'), (4, 'CD004', 'Lê Thị Dung', 'NU'),
       (5, 'CD005', 'Vũ Văn Minh', 'NAM'), (6, 'CD006', 'Nguyễn Thu Hà', 'NU');
INSERT INTO lich_su_cu_tru (id_lich_su, id_cu_dan, id_ho, quan_he_voi_chu_ho, ngay_chuyen_den, ngay_chuyen_di, ly_do_chuyen_di, nguoi_ghi_nhan_id)
VALUES (3, 3, 2, 'CHU_HO', '2025-01-01', '2026-01-01', 'Chuyển đi', 1),
       (4, 4, 3, 'CHU_HO', '2026-01-01', NULL, NULL, 1),
       (5, 5, 4, 'CHU_HO', '2026-01-01', NULL, NULL, 1),
       (6, 6, 4, 'CON', '2026-01-01', NULL, NULL, 1);
INSERT INTO dang_ky_tam_tru_tam_vang (id_cu_dan, id_ho, loai_dang_ky, ngay_bat_dau, ngay_ket_thuc, ly_do, nguoi_ghi_nhan_id)
VALUES (6, 4, 'TAM_VANG', '2026-11-01', '2026-11-10', 'Đi học', 1),
       (4, 3, 'TAM_TRU', '2026-01-01', NULL, 'Đăng ký cư trú', 1);
-- Hộ 3 không đóng góp tự nguyện; tạo khoản bắt buộc để kiểm tra thống kê riêng.
INSERT INTO khoan_phai_thu (id_khoan_phai_thu, id_ho, id_khoan_thu, id_ky_thu, dien_tich_ap_dung, don_gia_ap_dung, so_tien_phai_thu, han_dong_ap_dung, nguoi_lap_id)
VALUES (3, 3, 1, 1, 65.00, 10000.00, 650000.00, '2026-11-15', 1);
COMMIT;

SELECT * FROM v_cu_dan_hien_tai ORDER BY id_ho, id_cu_dan;
SELECT * FROM v_tong_hop_khoan_phai_thu ORDER BY id_khoan_phai_thu;
SELECT * FROM v_giao_dich_thu ORDER BY id_giao_dich;

-- Expected key results:
-- Receivable #1: 700,000 must collect; 300,000 after first payment; 700,000 after second; balance 0.
-- Receivable #2: its 300,000 transaction is cancelled; effective paid = 0, balance = 700,000.
-- Voluntary donation: actual contribution = 100,000; no receivable is created for a non-participating household.
