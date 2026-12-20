# Hướng dẫn Sao lưu và Phục hồi Cơ sở dữ liệu BlueMoon

**Phụ trách:** Đỗ Duy Hưng  
**Môi trường chuẩn:** MySQL 8.0.16+ (`utf8mb4` / `utf8mb4_unicode_ci`, Engine `InnoDB`)  
**Phạm vi:** Toàn bộ bảng xác thực – nhật ký (`auth_audit.sql`) và bảng nghiệp vụ cư trú – thu phí (`01_bluemoon_schema.sql`, `03_bluemoon_quan_he_cu_tru.sql`), bao gồm Views, Triggers và Stored Procedures/Functions.

---

## 1. Nguyên tắc an toàn bắt buộc

1. **Sao lưu nhất quán không khóa bảng lâu:** Sử dụng cờ `--single-transaction` của `mysqldump` (dành cho InnoDB) để chụp snapshot dữ liệu nhất quán tại một thời điểm.
2. **Bảo toàn toàn bộ logic bảo vệ tại CSDL:** Hệ thống BlueMoon sử dụng **22 Trigger** và **4 View** để bảo vệ toàn vẹn lịch sử cư trú, snapshot khoản phải thu, bộ đếm giao dịch và nhật ký đổi quan hệ. Vì vậy khi `mysqldump` **bắt buộc phải có đầy đủ `--triggers --routines --events`**.
3. **Bảo toàn tiếng Việt có dấu:** Luôn chỉ định `--default-character-set=utf8mb4` cả khi xuất file sao lưu lẫn khi nạp phục hồi.
4. **Thử phục hồi trên database kiểm thử riêng:** Trước khi phục hồi lên database chính, luôn nạp bản sao lưu vào một schema kiểm thử tách biệt (ví dụ `bluemoon_restore_check`) để đối chiếu số bản ghi, danh sách trigger, view và bộ test ràng buộc.
5. **Bảo mật file sao lưu:** File `.sql` sao lưu chứa thông tin hồ sơ cư dân, giao dịch và tài khoản nội bộ; tuyệt đối **không commit file dump lên Git repository**.

---

## 2. Quy trình Sao lưu (Backup)

Đặt tên file theo quy ước: `backup_bluemoon_YYYYMMDD_HHMM.sql`.

### Cách A: Chạy trên MySQL Docker container (`bluemoon-mysql`)

```powershell
cmd /c "docker exec bluemoon-mysql mysqldump -uroot -p --single-transaction --routines --triggers --events --no-create-db --default-character-set=utf8mb4 bluemoon > backup_bluemoon_20261220.sql"
```

### Cách B: Chạy trên MySQL cài trực tiếp trên máy chủ / Windows

```powershell
cmd /c "mysqldump -u root -p --single-transaction --routines --triggers --events --no-create-db --default-character-set=utf8mb4 bluemoon > backup_bluemoon_20261220.sql"
```

*(Tham số `--no-create-db` giúp file sao lưu không gắn cứng lệnh `USE bluemoon;`, cho phép nạp thử vào một database kiểm thử có tên khác trước khi áp dụng thật).*

---

## 3. Quy trình Thử phục hồi trên Database kiểm thử riêng (Restore Verification)

### Bước 1: Tạo database kiểm thử độc lập `bluemoon_restore_check`

- **Với Docker:**
  ```powershell
  docker exec bluemoon-mysql mysql -uroot -p -e "DROP DATABASE IF EXISTS bluemoon_restore_check; CREATE DATABASE bluemoon_restore_check CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
  ```
- **Với MySQL cài trực tiếp:**
  ```powershell
  mysql -u root -p -e "DROP DATABASE IF EXISTS bluemoon_restore_check; CREATE DATABASE bluemoon_restore_check CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
  ```

### Bước 2: Nạp file sao lưu vào `bluemoon_restore_check`

- **Với Docker (dùng `docker cp` + `SOURCE` để không lỗi mã hóa UTF-8 trên Windows PowerShell):**
  ```powershell
  docker cp backup_bluemoon_20261220.sql bluemoon-mysql:/tmp/backup_bluemoon.sql
  docker exec bluemoon-mysql mysql -uroot -p --default-character-set=utf8mb4 bluemoon_restore_check -e "SOURCE /tmp/backup_bluemoon.sql"
  ```
- **Với MySQL cài trực tiếp:**
  ```powershell
  cmd /c "mysql -u root -p --default-character-set=utf8mb4 bluemoon_restore_check < backup_bluemoon_20261220.sql"
  ```

### Bước 3: Kiểm chứng tính toàn vẹn sau phục hồi

Chạy câu lệnh đối chiếu số lượng bản ghi, danh sách View và danh sách Trigger giữa DB gốc và DB phục hồi:

```sql
-- 1. Kiểm tra số lượng bản ghi các bảng cốt lõi
SELECT 'users' AS bang, COUNT(*) AS so_dong FROM bluemoon_restore_check.users
UNION ALL SELECT 'audit_logs', COUNT(*) FROM bluemoon_restore_check.audit_logs
UNION ALL SELECT 'can_ho', COUNT(*) FROM bluemoon_restore_check.can_ho
UNION ALL SELECT 'ho_gia_dinh', COUNT(*) FROM bluemoon_restore_check.ho_gia_dinh
UNION ALL SELECT 'cu_dan', COUNT(*) FROM bluemoon_restore_check.cu_dan
UNION ALL SELECT 'lich_su_cu_tru', COUNT(*) FROM bluemoon_restore_check.lich_su_cu_tru
UNION ALL SELECT 'lich_su_doi_quan_he', COUNT(*) FROM bluemoon_restore_check.lich_su_doi_quan_he
UNION ALL SELECT 'khoan_phai_thu', COUNT(*) FROM bluemoon_restore_check.khoan_phai_thu
UNION ALL SELECT 'giao_dich_thu', COUNT(*) FROM bluemoon_restore_check.giao_dich_thu;

-- 2. Kiểm tra đủ 4 View nghiệp vụ
SHOW FULL TABLES IN bluemoon_restore_check WHERE TABLE_TYPE LIKE 'VIEW';

-- 3. Kiểm tra đủ 22 Trigger bảo vệ toàn vẹn dữ liệu
SHOW TRIGGERS FROM bluemoon_restore_check;
```

Sau khi kiểm chứng xong, xóa database tạm và file tạm bên trong container:

```powershell
docker exec bluemoon-mysql mysql -uroot -p -e "DROP DATABASE IF EXISTS bluemoon_restore_check;"
docker exec bluemoon-mysql rm -f /tmp/backup_bluemoon.sql
```

---

## 4. Biên bản kết quả kiểm thử thực tế (20/12/2026)

- **Môi trường chạy thử:** MySQL Community Server `8.0.46` (Docker container `bluemoon-mysql`), kết nối với `bluemoon-backend` (Spring Boot `4.1.2`, Java).
- **Kiểm thử ràng buộc & trigger (`bluemoon_sql/bluemoon_test.sql`):** **50/50 ca kiểm thử đạt `PASS`** (gồm kiểm tra khóa duy nhất, diện tích dương, một hộ hoạt động/căn hộ, một chủ hộ/hộ, chống chồng lấn lịch sử cư trú, snapshot khoản phải thu không đổi khi sửa diện tích, thu/hủy giao dịch, rollback audit & lịch sử đổi quan hệ qua `@bluemoon_actor_id`, optimistic locking `version` cho US-07).
- **Kiểm thử Sao lưu & Phục hồi sang `bluemoon_restore_check`:**
  - Khôi phục thành công toàn bộ dữ liệu sau khi chạy Integration Test (`ho_gia_dinh`: 6 dòng, `cu_dan`: 12 dòng, `lich_su_cu_tru`: 10 dòng, giữ nguyên tiếng Việt có dấu `utf8mb4`).
  - Khôi phục đầy đủ **22/22 Trigger** (`trg_cu_dan_bu`, `trg_ho_bu`, `trg_cu_tru_bi`, `trg_cu_tru_bu`, `trg_cu_tru_bd`, `trg_doi_quan_he_au`, `trg_quan_he_bu`, `trg_quan_he_bd`, `trg_ky_thu_don_gia_bi`, `trg_ky_thu_don_gia_bu`, `trg_khoan_thu_bu`, `trg_kpt_chi_ap_dung_bat_buoc_bi`, `trg_kpt_bu`, `trg_kpt_bd`, `trg_giao_dich_thu_phan_loai_bi`, `trg_gd_ai`, `trg_gd_bu`, `trg_gd_bd`, `trg_huy_bi`, `trg_huy_ai`, `trg_huy_bu`, `trg_huy_bd`) và **4/4 View**.