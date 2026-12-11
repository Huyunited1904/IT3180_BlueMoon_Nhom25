-- =====================================================================
-- BlueMoon — Ghi chú thống nhất CSDL Biến động cư trú (US-06, US-07, US-15)
-- Người cập nhật: Nguyễn Trần Tuấn Kiệt (MSSV: 202416257)
-- =====================================================================
--
-- [QUAN TRỌNG — KHÔNG CHẠY TẠO BẢNG TRÙNG]
-- Theo thống nhất chung của nhóm, toàn bộ cấu trúc bảng hộ gia đình, cư dân,
-- lịch sử chuyển đến/chuyển đi và đăng ký tạm trú/tạm vắng sử dụng script chính
-- tại nhánh `feature/database`:
--   - bluemoon_sql/01_bluemoon_schema.sql
--       + lich_su_cu_tru
--       + dang_ky_tam_tru_tam_vang
--   - bluemoon_sql/02_bluemoon_seed_mvp.sql
--   - bluemoon_sql/03_bluemoon_quan_he_cu_tru.sql
--       + lich_su_doi_quan_he
--
-- Hai bảng đề xuất tuần 1 (`residence_changes`, `temporary_residences`) và bộ ID
-- giả định cũ (101, 501, 502, 503) ĐÃ ĐƯỢC LOẠI BỎ để tránh duy trì song song hai
-- mô hình dữ liệu.
--
-- Dưới đây là câu truy vấn tham khảo chuyển đổi từ mô hình giai đoạn cư trú
-- (`lich_su_cu_tru` + `dang_ky_tam_tru_tam_vang`) sang danh sách sự kiện lịch sử
-- phục vụ API tra cứu US-15 (`docs/design/api-search.md`):
-- =====================================================================

-- View tham khảo (chỉ chạy trên database đã nạp `bluemoon_sql/01_bluemoon_schema.sql`):
CREATE OR REPLACE VIEW v_lich_su_bien_dong_cu_tru AS
SELECT
    ls.id_lich_su AS event_id,
    'MOVE_IN' AS event_type,
    ls.id_cu_dan AS resident_id,
    ls.id_ho AS household_id,
    ls.ngay_chuyen_den AS effective_date,
    CAST(NULL AS DATE) AS end_date,
    CAST(NULL AS VARCHAR(255)) AS description,
    ls.nguoi_ghi_nhan_id AS created_by,
    ls.tao_luc AS created_at
FROM lich_su_cu_tru ls
UNION ALL
SELECT
    ls.id_lich_su AS event_id,
    'MOVE_OUT' AS event_type,
    ls.id_cu_dan AS resident_id,
    ls.id_ho AS household_id,
    ls.ngay_chuyen_di AS effective_date,
    CAST(NULL AS DATE) AS end_date,
    ls.ly_do_chuyen_di AS description,
    ls.nguoi_ghi_nhan_id AS created_by,
    ls.tao_luc AS created_at
FROM lich_su_cu_tru ls
WHERE ls.ngay_chuyen_di IS NOT NULL
UNION ALL
SELECT
    dk.id_dang_ky AS event_id,
    CASE dk.loai_dang_ky
        WHEN 'TAM_TRU' THEN 'TEMPORARY_RESIDENCE'
        ELSE 'TEMPORARY_ABSENCE'
    END AS event_type,
    dk.id_cu_dan AS resident_id,
    dk.id_ho AS household_id,
    dk.ngay_bat_dau AS effective_date,
    dk.ngay_ket_thuc AS end_date,
    dk.ly_do AS description,
    dk.nguoi_ghi_nhan_id AS created_by,
    dk.tao_luc AS created_at
FROM dang_ky_tam_tru_tam_vang dk;
