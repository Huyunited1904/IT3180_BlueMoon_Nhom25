package com.bluemoon.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HouseholdAndResidentIntegrationTest {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void fullHouseholdResidentSearchValidationAuthAndDatabaseChecks() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String aptCode = "IT-A-" + suffix;
        String hhCode = "IT-HO-" + suffix;
        String headCode = "IT-CD1-" + suffix;
        String memberCode = "IT-CD2-" + suffix;
        String unlinkedCode = "IT-CD3-" + suffix;
        String moveInDate = LocalDate.now(VIETNAM_ZONE).minusDays(15).toString();

        // 1. Chưa đăng nhập gọi GET /api/households -> 401 UNAUTHENTICATED
        HttpClient anon = newClient();
        HttpResponse<String> unauthGet = get(anon, "/api/households");
        assertEquals(401, unauthGet.statusCode());
        assertEquals("UNAUTHENTICATED", json(unauthGet).get("code").asString());

        // 2. Tài khoản thuphi01 (FEE_COLLECTOR: có HOUSEHOLD_READ, không có HOUSEHOLD_WRITE)
        HttpClient feeCollector = login("thuphi01", "BlueMoon@123");
        String feeCsrf = fetchCsrfToken(feeCollector);

        HttpResponse<String> collectorRead = get(feeCollector, "/api/households?status=DANG_HOAT_DONG&page=0&size=20");
        assertEquals(200, collectorRead.statusCode());
        assertTrue(json(collectorRead).get("items").isArray());

        HttpResponse<String> collectorWrite = postJson(
            feeCollector,
            "/api/households",
            """
            {
              "householdCode": "%s",
              "apartmentCode": "%s",
              "contactPhone": "0909123456",
              "area": 75.5
            }
            """.formatted(hhCode, aptCode),
            feeCsrf
        );
        assertEquals(403, collectorWrite.statusCode());
        assertEquals("FORBIDDEN", json(collectorWrite).get("code").asString());

        // 3. Tài khoản qlcudan01 (RESIDENT_MANAGER: có HOUSEHOLD_READ & HOUSEHOLD_WRITE)
        HttpClient manager = login("qlcudan01", "BlueMoon@123");
        String managerCsrf = fetchCsrfToken(manager);

        // Thiếu CSRF token khi POST -> 403 CSRF_INVALID
        HttpResponse<String> noCsrfPost = postJson(
            manager,
            "/api/households",
            """
            {
              "householdCode": "%s",
              "apartmentCode": "%s",
              "contactPhone": "0909123456",
              "area": 75.5
            }
            """.formatted(hhCode, aptCode),
            null
        );
        assertEquals(403, noCsrfPost.statusCode());
        assertEquals("CSRF_INVALID", json(noCsrfPost).get("code").asString());

        // 4. Tạo hộ với diện tích <= 0 -> 400 VALIDATION_ERROR
        HttpResponse<String> invalidArea = postJson(
            manager,
            "/api/households",
            """
            {
              "householdCode": "%s",
              "apartmentCode": "%s",
              "contactPhone": "0909123456",
              "area": 0
            }
            """.formatted(hhCode, aptCode),
            managerCsrf
        );
        assertEquals(400, invalidArea.statusCode());
        assertEquals("VALIDATION_ERROR", json(invalidArea).get("code").asString());
        assertNotNull(json(invalidArea).get("fieldErrors").get("area"));

        // 5. Tạo hộ hợp lệ -> 201 Created + có audit_logs CREATE_HOUSEHOLD
        HttpResponse<String> createdHhResp = postJson(
            manager,
            "/api/households",
            """
            {
              "householdCode": "%s",
              "apartmentCode": "%s",
              "contactPhone": "0909123456",
              "area": 75.5
            }
            """.formatted(hhCode, aptCode),
            managerCsrf
        );
        assertEquals(201, createdHhResp.statusCode());
        long householdId = json(createdHhResp).get("id").asLong();
        assertEquals(hhCode, json(createdHhResp).get("householdCode").asString());

        Integer createHhAuditCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM audit_logs WHERE action = 'CREATE_HOUSEHOLD' AND entity_id = ?",
            Integer.class,
            String.valueOf(householdId)
        );
        assertEquals(1, createHhAuditCount);

        // Trùng mã hộ -> 409 HOUSEHOLD_CODE_ALREADY_EXISTS
        HttpResponse<String> dupHhResp = postJson(
            manager,
            "/api/households",
            """
            {
              "householdCode": "%s",
              "apartmentCode": "OTHER-%s",
              "contactPhone": "0909123456",
              "area": 60
            }
            """.formatted(hhCode, suffix),
            managerCsrf
        );
        assertEquals(409, dupHhResp.statusCode());
        assertEquals("HOUSEHOLD_CODE_ALREADY_EXISTS", json(dupHhResp).get("code").asString());

        // 6. PUT hộ cố tình gửi householdCode -> 400 VALIDATION_ERROR
        HttpResponse<String> forbiddenHhCodeUpdate = putJson(
            manager,
            "/api/households/" + householdId,
            """
            {
              "householdCode": "NEW-CODE",
              "apartmentCode": "%s",
              "contactPhone": "0911222333",
              "area": 80.0
            }
            """.formatted(aptCode),
            managerCsrf
        );
        assertEquals(400, forbiddenHhCodeUpdate.statusCode());

        // Tạo khoản thu, kỳ thu và khoản phải thu test riêng cho hộ vừa tạo (không chạm dữ liệu seed)
        String feeCode = "IT-FEE-" + suffix;
        String periodCode = "IT-KY-" + suffix;
        jdbcTemplate.update(
            "INSERT INTO khoan_thu (ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, cach_tinh) VALUES (?, 'Phí QL Test', 'BAT_BUOC', 'THEO_DIEN_TICH')",
            feeCode
        );
        Long testFeeId = jdbcTemplate.queryForObject(
            "SELECT id_khoan_thu FROM khoan_thu WHERE ma_khoan_thu = ?",
            Long.class,
            feeCode
        );
        jdbcTemplate.update(
            "INSERT INTO ky_thu (id_khoan_thu, ma_ky_thu, ten_ky_thu, ngay_bat_dau, ngay_ket_thuc, han_dong, don_gia_ap_dung, trang_thai) VALUES (?, ?, 'Kỳ Test', '2026-11-01', '2026-11-30', '2026-11-15', 10000.00, 'DANG_THU')",
            testFeeId,
            periodCode
        );
        Long testPeriodId = jdbcTemplate.queryForObject(
            "SELECT id_ky_thu FROM ky_thu WHERE id_khoan_thu = ? AND ma_ky_thu = ?",
            Long.class,
            testFeeId,
            periodCode
        );
        jdbcTemplate.update(
            "INSERT INTO khoan_phai_thu (id_ho, id_khoan_thu, id_ky_thu, dien_tich_ap_dung, don_gia_ap_dung, so_tien_phai_thu, han_dong_ap_dung, nguoi_lap_id) VALUES (?, ?, ?, 75.50, 10000.00, 755000.00, '2026-11-15', 1)",
            householdId,
            testFeeId,
            testPeriodId
        );
        Long testReceivableId = jdbcTemplate.queryForObject(
            "SELECT id_khoan_phai_thu FROM khoan_phai_thu WHERE id_ho = ? AND id_khoan_thu = ? AND id_ky_thu = ?",
            Long.class,
            householdId,
            testFeeId,
            testPeriodId
        );

        // Đổi diện tích hộ test sang 82.50 -> khoản phải thu kỳ cũ của hộ test phải giữ nguyên 75.50 và 755000.00
        HttpResponse<String> updateTestHh = putJson(
            manager,
            "/api/households/" + householdId,
            """
            {
              "apartmentCode": "%s",
              "contactPhone": "0901000099",
              "area": 82.5
            }
            """.formatted(aptCode),
            managerCsrf
        );
        assertEquals(200, updateTestHh.statusCode());
        assertEquals(0, new BigDecimal("82.5").compareTo(json(updateTestHh).get("area").decimalValue()));

        BigDecimal afterReceivableAmount = jdbcTemplate.queryForObject(
            "SELECT so_tien_phai_thu FROM khoan_phai_thu WHERE id_khoan_phai_thu = ?",
            BigDecimal.class,
            testReceivableId
        );
        BigDecimal afterSnapshotArea = jdbcTemplate.queryForObject(
            "SELECT dien_tich_ap_dung FROM khoan_phai_thu WHERE id_khoan_phai_thu = ?",
            BigDecimal.class,
            testReceivableId
        );
        assertEquals(0, new BigDecimal("755000.00").compareTo(afterReceivableAmount));
        assertEquals(0, new BigDecimal("75.50").compareTo(afterSnapshotArea));

        // 7. Tạo cư dân chưa có hộ cư trú chính (householdId = null, relationshipToHead = null) -> 201
        HttpResponse<String> unlinkedRes = postJson(
            manager,
            "/api/residents",
            """
            {
              "residentCode": "%s",
              "fullName": "Trần Thị Tạm Trú",
              "householdId": null,
              "relationshipToHead": null
            }
            """.formatted(unlinkedCode),
            managerCsrf
        );
        assertEquals(201, unlinkedRes.statusCode());
        long unlinkedId = json(unlinkedRes).get("id").asLong();
        assertTrue(json(unlinkedRes).get("householdId").isNull());

        // Cặp hộ - quan hệ lệch nhau -> 400 VALIDATION_ERROR
        HttpResponse<String> mismatchPair = postJson(
            manager,
            "/api/residents",
            """
            {
              "residentCode": "ERR-%s",
              "fullName": "Nguyễn Lỗi",
              "householdId": null,
              "relationshipToHead": "CON"
            }
            """.formatted(suffix),
            managerCsrf
        );
        assertEquals(400, mismatchPair.statusCode());

        // 8. Tạo chủ hộ và thành viên cho hộ mới tạo -> 201
        HttpResponse<String> headRes = postJson(
            manager,
            "/api/residents",
            """
            {
              "residentCode": "%s",
              "fullName": "Nguyễn Chủ Hộ Test",
              "householdId": %d,
              "relationshipToHead": "CHU_HO",
              "moveInDate": "%s"
            }
            """.formatted(headCode, householdId, moveInDate),
            managerCsrf
        );
        assertEquals(201, headRes.statusCode());

        // Thử thêm chủ hộ thứ 2 vào cùng hộ -> 409 HOUSEHOLD_HEAD_CONFLICT
        HttpResponse<String> secondHead = postJson(
            manager,
            "/api/residents",
            """
            {
              "residentCode": "DUPHEAD-%s",
              "fullName": "Chủ Hộ Thứ Hai",
              "householdId": %d,
              "relationshipToHead": "CHU_HO",
              "moveInDate": "%s"
            }
            """.formatted(suffix, householdId, moveInDate),
            managerCsrf
        );
        assertEquals(409, secondHead.statusCode());
        assertEquals("HOUSEHOLD_HEAD_CONFLICT", json(secondHead).get("code").asString());

        HttpResponse<String> memberRes = postJson(
            manager,
            "/api/residents",
            """
            {
              "residentCode": "%s",
              "fullName": "Nguyễn Thành Viên",
              "householdId": %d,
              "relationshipToHead": "VO_CHONG",
              "moveInDate": "%s"
            }
            """.formatted(memberCode, householdId, moveInDate),
            managerCsrf
        );
        assertEquals(201, memberRes.statusCode());
        long memberId = json(memberRes).get("id").asLong();

        // 9. PUT cư dân cố gửi householdId để chuyển hộ -> 400 VALIDATION_ERROR
        HttpResponse<String> moveViaPut = putJson(
            manager,
            "/api/residents/" + memberId,
            """
            {
              "fullName": "Nguyễn Thành Viên",
              "householdId": 1,
              "relationshipToHead": "CON"
            }
            """,
            managerCsrf
        );
        assertEquals(400, moveViaPut.statusCode());

        // PUT cư dân đổi sang CHU_HO trực tiếp -> 409 HOUSEHOLD_HEAD_CONFLICT
        HttpResponse<String> promoteToHead = putJson(
            manager,
            "/api/residents/" + memberId,
            """
            {
              "fullName": "Nguyễn Thành Viên",
              "relationshipToHead": "CHU_HO"
            }
            """,
            managerCsrf
        );
        assertEquals(409, promoteToHead.statusCode());
        assertEquals("HOUSEHOLD_HEAD_CONFLICT", json(promoteToHead).get("code").asString());

        // PUT cư dân đổi quan hệ thường VO_CHONG -> KHAC -> 200 OK, trigger ghi đúng 1 dòng lịch sử & 1 dòng audit
        HttpResponse<String> updateRel = putJson(
            manager,
            "/api/residents/" + memberId,
            """
            {
              "fullName": "Nguyễn Thành Viên",
              "relationshipToHead": "KHAC"
            }
            """,
            managerCsrf
        );
        assertEquals(200, updateRel.statusCode());
        assertEquals("KHAC", json(updateRel).get("relationshipToHead").asString());

        Long residenceHistoryId = jdbcTemplate.queryForObject(
            "SELECT id_lich_su FROM lich_su_cu_tru WHERE id_cu_dan = ? AND ngay_chuyen_di IS NULL",
            Long.class,
            memberId
        );
        Integer relHistoryCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM lich_su_doi_quan_he WHERE id_lich_su = ? AND quan_he_cu = 'VO_CHONG' AND quan_he_moi = 'KHAC'",
            Integer.class,
            residenceHistoryId
        );
        Integer relAuditCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM audit_logs WHERE action = 'UPDATE_RELATIONSHIP' AND entity_id = ?",
            Integer.class,
            String.valueOf(residenceHistoryId)
        );
        assertEquals(1, relHistoryCount);
        assertEquals(1, relAuditCount);

        // 10. Kiểm tra tra cứu danh sách & chi tiết (US-15)
        HttpResponse<String> searchEmpty = get(manager, "/api/households?keyword=KHONG_TON_TAI_999999");
        assertEquals(200, searchEmpty.statusCode());
        assertEquals(0, json(searchEmpty).get("items").size());

        HttpResponse<String> hhDetail = get(manager, "/api/households/" + householdId);
        assertEquals(200, hhDetail.statusCode());
        assertEquals("Nguyễn Chủ Hộ Test", json(hhDetail).get("headOfHouseholdName").asString());
        assertEquals(2, json(hhDetail).get("members").size());

        HttpResponse<String> hhNotFound = get(manager, "/api/households/99999999");
        assertEquals(404, hhNotFound.statusCode());
        assertEquals("HOUSEHOLD_NOT_FOUND", json(hhNotFound).get("code").asString());

        HttpResponse<String> unlinkedSearch = get(manager, "/api/residents?keyword=" + unlinkedCode);
        assertEquals(200, unlinkedSearch.statusCode());
        assertEquals(1, json(unlinkedSearch).get("items").size());
        assertTrue(json(unlinkedSearch).get("items").get(0).get("householdId").isNull());

        HttpResponse<String> unlinkedDetail = get(manager, "/api/residents/" + unlinkedId);
        assertEquals(200, unlinkedDetail.statusCode());
        assertTrue(json(unlinkedDetail).get("household").isNull());

        HttpResponse<String> resNotFound = get(manager, "/api/residents/99999999");
        assertEquals(404, resNotFound.statusCode());
        assertEquals("RESIDENT_NOT_FOUND", json(resNotFound).get("code").asString());
    }

    private HttpClient login(String username, String password) throws Exception {
        HttpClient client = newClient();
        String csrf = fetchCsrfToken(client);
        HttpResponse<String> resp = postJson(
            client,
            "/api/auth/login",
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}",
            csrf
        );
        assertEquals(200, resp.statusCode());
        return client;
    }

    private HttpClient newClient() {
        return HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private String fetchCsrfToken(HttpClient client) throws Exception {
        HttpResponse<String> response = get(client, "/api/auth/csrf");
        assertEquals(200, response.statusCode());
        return json(response).get("token").asString();
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path)).GET().build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(HttpClient client, String path, String body, String csrfToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            builder.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> putJson(HttpClient client, String path, String body, String csrfToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            builder.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) {
        return objectMapper.readTree(response.body());
    }
}