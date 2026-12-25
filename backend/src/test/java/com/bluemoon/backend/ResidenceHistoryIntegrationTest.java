package com.bluemoon.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ResidenceHistoryIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String BCRYPT_BLUEMOON_123 =
        "$2a$10$40Oo0YcnlbAhXsVpZaQzc.uK92XBODW0C0hlT8XWUyzVhBkgF29ji";

    private static final Set<String> EXPECTED_EVENT_FIELDS = Set.of(
        "eventId",
        "eventType",
        "residentId",
        "residentCode",
        "fullName",
        "householdId",
        "householdCode",
        "effectiveDate",
        "endDate"
    );

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String aptA;
    private String aptB;
    private String aptEmpty;
    private String hhA;
    private String hhB;
    private String hhEmpty;
    private String res1;
    private String res2;
    private String resEmpty;
    private String noReadRoleCode;
    private String noReadUsername;

    private Long householdAId;
    private Long householdBId;
    private Long householdEmptyId;
    private Long resident1Id;
    private Long resident2Id;
    private Long residentEmptyId;
    private Long noReadRoleId;
    private Long noReadUserId;

    @BeforeEach
    void setupFixtures() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        aptA = "RH-A-" + tag;
        aptB = "RH-B-" + tag;
        aptEmpty = "RH-E-" + tag;
        hhA = "HD-RH-A-" + tag;
        hhB = "HD-RH-B-" + tag;
        hhEmpty = "HD-RH-E-" + tag;
        res1 = "CD-RH-1-" + tag;
        res2 = "CD-RH-2-" + tag;
        resEmpty = "CD-RH-E-" + tag;
        noReadRoleCode = "NO_READ_" + tag.toUpperCase();
        noReadUsername = "noread_" + tag;

        jdbcTemplate.update("INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'H', 3, 70.00)", aptA);
        jdbcTemplate.update("INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'H', 3, 85.00)", aptB);
        jdbcTemplate.update("INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'H', 3, 55.00)", aptEmpty);

        Long aptAId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptA);
        Long aptBId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptB);
        Long aptEmptyId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptEmpty);

        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0977000001', 'DANG_HOAT_DONG')",
            hhA, aptAId
        );
        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0977000002', 'DANG_HOAT_DONG')",
            hhB, aptBId
        );
        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0977000003', 'DANG_HOAT_DONG')",
            hhEmpty, aptEmptyId
        );

        householdAId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhA);
        householdBId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhB);
        householdEmptyId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhEmpty);

        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Nguyễn Minh Quân', 'NAM')", res1);
        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Trần Thị Bích Ngọc', 'NU')", res2);
        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Phạm Văn Trống', 'NAM')", resEmpty);

        resident1Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res1);
        resident2Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res2);
        residentEmptyId = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, resEmpty);

        jdbcTemplate.update(
            "INSERT INTO roles (code, name, description) VALUES (?, 'Vai trò không quyền đọc', 'Dùng cho test SEARCH-20')",
            noReadRoleCode
        );
        noReadRoleId = jdbcTemplate.queryForObject("SELECT id FROM roles WHERE code = ?", Long.class, noReadRoleCode);
        jdbcTemplate.update(
            "INSERT INTO users (username, password_hash, full_name, role_id, status) VALUES (?, ?, 'Tài khoản Không Quyền', ?, 'ACTIVE')",
            noReadUsername, BCRYPT_BLUEMOON_123, noReadRoleId
        );
        noReadUserId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, noReadUsername);
    }

    @AfterEach
    void tearDown() {
        if (noReadUserId != null) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_user_id = ?", noReadUserId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", noReadUserId);
        }
        if (noReadRoleId != null) {
            jdbcTemplate.update("DELETE FROM roles WHERE id = ?", noReadRoleId);
        }

        if (resident1Id == null) {
            return;
        }
        Object[] resArgs = new Object[] { resident1Id, resident2Id, residentEmptyId };

        List<Long> tempIds = jdbcTemplate.queryForList(
            "SELECT id_dang_ky FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan IN (?,?,?)",
            Long.class, resArgs
        );
        if (!tempIds.isEmpty()) {
            String ph = String.join(",", tempIds.stream().map(id -> "?").toList());
            jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE entity_type = 'TEMPORARY_RESIDENCE' AND entity_id IN (" + ph + ")",
                tempIds.stream().map(String::valueOf).toArray()
            );
            jdbcTemplate.update("DELETE FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan IN (?,?,?)", resArgs);
        }

        List<Long> historyIds = jdbcTemplate.queryForList(
            "SELECT id_lich_su FROM lich_su_cu_tru WHERE id_cu_dan IN (?,?,?)",
            Long.class, resArgs
        );
        if (!historyIds.isEmpty()) {
            String ph = String.join(",", historyIds.stream().map(id -> "?").toList());
            jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE entity_type = 'RESIDENCE' AND entity_id IN (" + ph + ")",
                historyIds.stream().map(String::valueOf).toArray()
            );
            // Xóa các fixture rỗng không bị ràng buộc bởi lich_su_cu_tru (trg_cu_tru_bd chặn DELETE lich_su_cu_tru)
            jdbcTemplate.update("DELETE FROM cu_dan WHERE id_cu_dan = ?", residentEmptyId);
            jdbcTemplate.update("DELETE FROM ho_gia_dinh WHERE id_ho = ?", householdEmptyId);
            jdbcTemplate.update("DELETE FROM can_ho WHERE ma_can_ho = ?", aptEmpty);
        } else {
            jdbcTemplate.update("DELETE FROM cu_dan WHERE id_cu_dan IN (?,?,?)", resArgs);
            jdbcTemplate.update("DELETE FROM ho_gia_dinh WHERE id_ho IN (?,?,?)", householdAId, householdBId, householdEmptyId);
            jdbcTemplate.update("DELETE FROM can_ho WHERE ma_can_ho IN (?,?,?)", aptA, aptB, aptEmpty);
        }
    }

    @Test
    void authValidationEmptyAndNotFound() throws Exception {
        // SEARCH-19: Chưa đăng nhập -> 401 UNAUTHENTICATED
        HttpClient anon = newClient();
        HttpResponse<String> unauthRes = get(anon, "/api/residents/" + residentEmptyId + "/residence-history");
        assertEquals(401, unauthRes.statusCode());
        assertEquals("UNAUTHENTICATED", json(unauthRes).get("code").asText());

        HttpResponse<String> unauthHh = get(anon, "/api/households/" + householdEmptyId + "/residence-history");
        assertEquals(401, unauthHh.statusCode());

        // SEARCH-20: Đăng nhập nhưng thiếu quyền HOUSEHOLD_READ -> 403 FORBIDDEN
        HttpClient noRead = newClient();
        loginAndRefreshCsrf(noRead, noReadUsername, "BlueMoon@123");
        HttpResponse<String> forbiddenRes = get(noRead, "/api/residents/" + residentEmptyId + "/residence-history");
        assertEquals(403, forbiddenRes.statusCode());
        assertEquals("FORBIDDEN", json(forbiddenRes).get("code").asText());

        HttpResponse<String> forbiddenHh = get(noRead, "/api/households/" + householdEmptyId + "/residence-history");
        assertEquals(403, forbiddenHh.statusCode());
        assertEquals("FORBIDDEN", json(forbiddenHh).get("code").asText());

        // Cả 3 vai trò mẫu (admin, qlcudan01, thuphi01) đều có HOUSEHOLD_READ -> 200
        HttpClient collector = newClient();
        loginAndRefreshCsrf(collector, "thuphi01", "BlueMoon@123");

        // SEARCH-18: Đối tượng tồn tại nhưng không có lịch sử -> 200, items: []
        HttpResponse<String> emptyRes = get(collector, "/api/residents/" + residentEmptyId + "/residence-history");
        assertEquals(200, emptyRes.statusCode());
        JsonNode emptyResBody = json(emptyRes);
        assertEquals(0, emptyResBody.get("items").size());
        assertEquals(0, emptyResBody.get("page").asInt());
        assertEquals(20, emptyResBody.get("size").asInt());
        assertEquals(0L, emptyResBody.get("totalElements").asLong());
        assertEquals(0, emptyResBody.get("totalPages").asInt());

        HttpResponse<String> emptyHh = get(collector, "/api/households/" + householdEmptyId + "/residence-history");
        assertEquals(200, emptyHh.statusCode());
        assertEquals(0, json(emptyHh).get("items").size());

        // SEARCH-08 & SEARCH-09: Không tồn tại -> 404
        HttpResponse<String> missingRes = get(collector, "/api/residents/999999999/residence-history");
        assertEquals(404, missingRes.statusCode());
        assertEquals("RESIDENT_NOT_FOUND", json(missingRes).get("code").asText());

        HttpResponse<String> missingHh = get(collector, "/api/households/999999999/residence-history");
        assertEquals(404, missingHh.statusCode());
        assertEquals("HOUSEHOLD_NOT_FOUND", json(missingHh).get("code").asText());

        // ID <= 0 hoặc sai định dạng -> 400 VALIDATION_ERROR
        HttpResponse<String> zeroRes = get(collector, "/api/residents/0/residence-history");
        assertEquals(400, zeroRes.statusCode());
        assertTrue(json(zeroRes).get("fieldErrors").has("residentId"));

        HttpResponse<String> negHh = get(collector, "/api/households/-5/residence-history");
        assertEquals(400, negHh.statusCode());
        assertTrue(json(negHh).get("fieldErrors").has("householdId"));

        HttpResponse<String> badTypeRes = get(collector, "/api/residents/abc/residence-history");
        assertEquals(400, badTypeRes.statusCode());
        assertTrue(json(badTypeRes).get("fieldErrors").has("residentId"));

        // SEARCH-11: page âm, size = 0 hoặc 101 -> 400
        HttpResponse<String> badPaging = get(
            collector,
            "/api/residents/" + residentEmptyId + "/residence-history?page=-1&size=101"
        );
        assertEquals(400, badPaging.statusCode());
        assertEquals("VALIDATION_ERROR", json(badPaging).get("code").asText());
        assertTrue(json(badPaging).get("fieldErrors").has("page"));
        assertTrue(json(badPaging).get("fieldErrors").has("size"));

        HttpResponse<String> zeroSize = get(
            collector,
            "/api/households/" + householdEmptyId + "/residence-history?size=0"
        );
        assertEquals(400, zeroSize.statusCode());
        assertTrue(json(zeroSize).get("fieldErrors").has("size"));

        // SEARCH-13: Ngày sai định dạng, eventType sai -> 400
        HttpResponse<String> badDateAndType = get(
            collector,
            "/api/residents/" + residentEmptyId + "/residence-history?eventType=move_in&fromDate=2026-02-30&toDate=10/11/2026"
        );
        assertEquals(400, badDateAndType.statusCode());
        JsonNode fieldErrors = json(badDateAndType).get("fieldErrors");
        assertTrue(fieldErrors.has("eventType"));
        assertTrue(fieldErrors.has("fromDate"));
        assertTrue(fieldErrors.has("toDate"));

        // SEARCH-14: fromDate > toDate -> 400
        HttpResponse<String> reversedDate = get(
            collector,
            "/api/residents/" + residentEmptyId + "/residence-history?fromDate=2026-12-20&toDate=2026-12-10"
        );
        assertEquals(400, reversedDate.statusCode());
        assertTrue(json(reversedDate).get("fieldErrors").has("toDate"));
    }

    @Test
    void historyAggregationFilteringSortingPaginationAndReadOnly() throws Exception {
        LocalDate today = LocalDate.now(VN_ZONE);
        String d30 = today.minusDays(30).toString();
        String d20 = today.minusDays(20).toString();
        String d18 = today.minusDays(18).toString();
        String d15 = today.minusDays(15).toString();
        String d10 = today.minusDays(10).toString();
        String d05 = today.minusDays(5).toString();
        String d02 = today.minusDays(2).toString();

        HttpClient manager = newClient();
        String managerCsrf = loginAndRefreshCsrf(manager, "qlcudan01", "BlueMoon@123");

        // 1. res1 chuyển đến hộ A ngày d30
        HttpResponse<String> moveInA = postJson(
            manager,
            "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d30 + "\",\"relationshipToHead\":\"CON\",\"note\":\"Chuyển đến hộ A\"}",
            managerCsrf
        );
        assertEquals(201, moveInA.statusCode());
        Long historyAId = json(moveInA).get("eventId").asLong();

        // 2. res1 tạm vắng tại hộ A từ d20 đến d15 (đã kết thúc)
        HttpResponse<String> absenceA = postJson(
            manager,
            "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"" + d20 + "\",\"endDate\":\"" + d15 + "\",\"locationAddress\":\"Đà Nẵng\",\"reason\":\"Công tác\"}",
            managerCsrf
        );
        assertEquals(201, absenceA.statusCode());
        Long absenceAId = json(absenceA).get("id").asLong();

        // 3. res1 chuyển đi hộ A ngày d10
        HttpResponse<String> moveOutA = postJson(
            manager,
            "/api/residents/" + resident1Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d10 + "\",\"note\":\"Chuyển sang hộ B\"}",
            managerCsrf
        );
        assertEquals(201, moveOutA.statusCode());
        assertEquals(historyAId, json(moveOutA).get("eventId").asLong());

        // 4. res1 chuyển đến hộ B CÙNG NGÀY d10
        HttpResponse<String> moveInB = postJson(
            manager,
            "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + d10 + "\",\"relationshipToHead\":\"VO_CHONG\"}",
            managerCsrf
        );
        assertEquals(201, moveInB.statusCode());
        Long historyBId = json(moveInB).get("eventId").asLong();

        // 5. res1 tạm vắng mở (endDate = null) tại hộ B từ d05
        HttpResponse<String> openAbsenceB = postJson(
            manager,
            "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdBId + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"" + d05 + "\",\"locationAddress\":\"Huế\"}",
            managerCsrf
        );
        assertEquals(201, openAbsenceB.statusCode());
        Long openAbsenceBId = json(openAbsenceB).get("id").asLong();

        // 6. res2 tạm trú tại hộ A từ d18 đến d02
        HttpResponse<String> tempRes2A = postJson(
            manager,
            "/api/temporary-residences",
            "{\"residentId\":" + resident2Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"" + d18 + "\",\"endDate\":\"" + d02 + "\",\"reason\":\"Ở nhờ\"}",
            managerCsrf
        );
        assertEquals(201, tempRes2A.statusCode());
        Long tempRes2AId = json(tempRes2A).get("id").asLong();

        // Ghi nhận số lượng bản ghi trước khi tra cứu (SEARCH-22)
        long historyCountBefore = countTable("lich_su_cu_tru");
        long tempCountBefore = countTable("dang_ky_tam_tru_tam_vang");
        long auditCountBefore = countTable("audit_logs");

        // Toàn bộ lịch sử của res1 (5 sự kiện): sắp xếp effectiveDate DESC, cùng ngày MOVE_IN (B) trước MOVE_OUT (A)
        HttpResponse<String> res1AllResp = get(manager, "/api/residents/" + resident1Id + "/residence-history");
        assertEquals(200, res1AllResp.statusCode());
        JsonNode res1All = json(res1AllResp);
        assertEquals(5L, res1All.get("totalElements").asLong());
        assertEquals(1, res1All.get("totalPages").asInt());
        JsonNode items = res1All.get("items");
        assertEquals(5, items.size());

        // Kiểm tra đúng 9 trường DTO mục 7.7 và tiếng Việt có dấu (SEARCH-21)
        for (JsonNode item : items) {
            Set<String> actualFields = new TreeSet<>(item.propertyNames());
            assertEquals(new TreeSet<>(EXPECTED_EVENT_FIELDS), actualFields);
            assertEquals(res1, item.get("residentCode").asText());
            assertEquals("Nguyễn Minh Quân", item.get("fullName").asText());
        }

        // Thứ tự mong đợi:
        // 0: TEMPORARY_ABSENCE (openAbsenceBId, B, d05, null)
        // 1: MOVE_IN (historyBId, B, d10, null)
        // 2: MOVE_OUT (historyAId, A, d10, null)
        // 3: TEMPORARY_ABSENCE (absenceAId, A, d20, d15)
        // 4: MOVE_IN (historyAId, A, d30, null)
        assertEvent(items.get(0), openAbsenceBId, "TEMPORARY_ABSENCE", householdBId, hhB, d05, null);
        assertEvent(items.get(1), historyBId, "MOVE_IN", householdBId, hhB, d10, null);
        assertEvent(items.get(2), historyAId, "MOVE_OUT", householdAId, hhA, d10, null);
        assertEvent(items.get(3), absenceAId, "TEMPORARY_ABSENCE", householdAId, hhA, d20, d15);
        assertEvent(items.get(4), historyAId, "MOVE_IN", householdAId, hhA, d30, null);

        // SEARCH-17: Lịch sử hộ A vẫn giữ toàn bộ sự kiện của res1 (đã chuyển đi) và res2 (4 sự kiện)
        HttpResponse<String> hhAAllResp = get(manager, "/api/households/" + householdAId + "/residence-history");
        assertEquals(200, hhAAllResp.statusCode());
        JsonNode hhAItems = json(hhAAllResp).get("items");
        assertEquals(4, hhAItems.size());
        assertEquals("MOVE_OUT", hhAItems.get(0).get("eventType").asText());
        assertEquals(resident1Id.longValue(), hhAItems.get(0).get("residentId").asLong());
        assertEquals("TEMPORARY_RESIDENCE", hhAItems.get(1).get("eventType").asText());
        assertEquals("Trần Thị Bích Ngọc", hhAItems.get(1).get("fullName").asText());
        assertEquals("TEMPORARY_ABSENCE", hhAItems.get(2).get("eventType").asText());
        assertEquals("MOVE_IN", hhAItems.get(3).get("eventType").asText());

        // TEMP-23: Dùng eventId của TEMPORARY_RESIDENCE mở chi tiết đăng ký tạm trú
        long eventIdFromHistory = hhAItems.get(1).get("eventId").asLong();
        assertEquals(tempRes2AId.longValue(), eventIdFromHistory);
        HttpResponse<String> detailResp = get(manager, "/api/temporary-residences/" + eventIdFromHistory);
        assertEquals(200, detailResp.statusCode());
        assertEquals(0L, json(detailResp).get("version").asLong());
        assertEquals(res2, json(detailResp).get("residentCode").asText());

        // Lọc theo eventType
        HttpResponse<String> onlyMoveOut = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?eventType=MOVE_OUT"
        );
        assertEquals(200, onlyMoveOut.statusCode());
        assertEquals(1, json(onlyMoveOut).get("items").size());
        assertEquals("MOVE_OUT", json(onlyMoveOut).get("items").get(0).get("eventType").asText());

        // SEARCH-15: Khoảng tạm vắng (d20..d15) giao với khoảng tra cứu nằm lọt bên trong (d18..d18)
        HttpResponse<String> overlapResp = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?fromDate=" + d18 + "&toDate=" + d18
        );
        assertEquals(200, overlapResp.statusCode());
        JsonNode overlapItems = json(overlapResp).get("items");
        assertEquals(1, overlapItems.size());
        assertEquals(absenceAId.longValue(), overlapItems.get(0).get("eventId").asLong());

        // SEARCH-15 (khoảng mở endDate = null): tra cứu từ today trở đi vẫn thấy openAbsenceB (d05..null)
        HttpResponse<String> openRangeResp = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?fromDate=" + today
        );
        assertEquals(200, openRangeResp.statusCode());
        JsonNode openRangeItems = json(openRangeResp).get("items");
        assertEquals(1, openRangeItems.size());
        assertEquals(openAbsenceBId.longValue(), openRangeItems.get(0).get("eventId").asLong());

        // SEARCH-16: Lọc đúng đầu mút d15 (ngày kết thúc absenceA) và chỉ truyền toDate = d30 (ngày moveInA)
        HttpResponse<String> endBoundary = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?fromDate=" + d15 + "&toDate=" + d15
        );
        assertEquals(200, endBoundary.statusCode());
        assertEquals(1, json(endBoundary).get("items").size());

        HttpResponse<String> toDateOnly = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?toDate=" + d30
        );
        assertEquals(200, toDateOnly.statusCode());
        assertEquals(1, json(toDateOnly).get("items").size());
        assertEquals("MOVE_IN", json(toDateOnly).get("items").get(0).get("eventType").asText());

        // Phân trang (size = 2 -> 3 trang cho 5 sự kiện) & SEARCH-12 (vượt trang)
        HttpResponse<String> page0 = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?page=0&size=2"
        );
        assertEquals(200, page0.statusCode());
        assertEquals(2, json(page0).get("items").size());
        assertEquals(5L, json(page0).get("totalElements").asLong());
        assertEquals(3, json(page0).get("totalPages").asInt());

        HttpResponse<String> page2 = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?page=2&size=2"
        );
        assertEquals(200, page2.statusCode());
        assertEquals(1, json(page2).get("items").size());
        assertEquals("MOVE_IN", json(page2).get("items").get(0).get("eventType").asText());
        assertEquals(householdAId.longValue(), json(page2).get("items").get(0).get("householdId").asLong());

        HttpResponse<String> pageOverflow = get(
            manager,
            "/api/residents/" + resident1Id + "/residence-history?page=5&size=2"
        );
        assertEquals(200, pageOverflow.statusCode());
        assertEquals(0, json(pageOverflow).get("items").size());
        assertEquals(5L, json(pageOverflow).get("totalElements").asLong());
        assertEquals(3, json(pageOverflow).get("totalPages").asInt());

        // SEARCH-22: API tra cứu không thay đổi dữ liệu nghiệp vụ hoặc ghi audit
        assertEquals(historyCountBefore, countTable("lich_su_cu_tru"));
        assertEquals(tempCountBefore, countTable("dang_ky_tam_tru_tam_vang"));
        assertEquals(auditCountBefore, countTable("audit_logs"));
    }

    private void assertEvent(
        JsonNode node,
        Long expectedEventId,
        String expectedType,
        Long expectedHouseholdId,
        String expectedHouseholdCode,
        String expectedEffectiveDate,
        String expectedEndDate
    ) {
        assertEquals(expectedEventId.longValue(), node.get("eventId").asLong());
        assertEquals(expectedType, node.get("eventType").asText());
        assertEquals(expectedHouseholdId.longValue(), node.get("householdId").asLong());
        assertEquals(expectedHouseholdCode, node.get("householdCode").asText());
        assertEquals(expectedEffectiveDate, node.get("effectiveDate").asText());
        if (expectedEndDate == null) {
            assertTrue(node.get("endDate").isNull());
        } else {
            assertEquals(expectedEndDate, node.get("endDate").asText());
        }
    }

    private long countTable(String table) {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
        return count != null ? count : 0L;
    }

    private HttpClient newClient() {
        return HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();
    }

    private String fetchCsrf(HttpClient client) throws Exception {
        HttpResponse<String> resp = get(client, "/api/auth/csrf");
        assertEquals(200, resp.statusCode());
        return json(resp).get("token").asText();
    }

    private String loginAndRefreshCsrf(HttpClient client, String username, String password) throws Exception {
        String csrf = fetchCsrf(client);
        HttpResponse<String> loginResp = postJson(
            client,
            "/api/auth/login",
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}",
            csrf
        );
        assertEquals(200, loginResp.statusCode());
        return fetchCsrf(client);
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .GET()
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(HttpClient client, String path, String body, String csrfToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            builder.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return objectMapper.readTree(response.body());
    }
}
