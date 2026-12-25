package com.bluemoon.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import com.bluemoon.backend.repository.AuditLogRepository;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TemporaryResidenceIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private AuditLogRepository auditLogRepository;

    private String aptA;
    private String aptB;
    private String hhA;
    private String hhB;
    private String res1;
    private String res2;
    private String res3;

    private Long householdAId;
    private Long householdBId;
    private Long resident1Id;
    private Long resident2Id;
    private Long resident3Id;

    @BeforeEach
    void setupFixtures() {
        reset(auditLogRepository);
        String tag = UUID.randomUUID().toString().substring(0, 8);
        aptA = "TT-A-" + tag;
        aptB = "TT-B-" + tag;
        hhA = "HD-TT-A-" + tag;
        hhB = "HD-TT-B-" + tag;
        res1 = "CD-TT-1-" + tag;
        res2 = "CD-TT-2-" + tag;
        res3 = "CD-TT-3-" + tag;

        jdbcTemplate.update(
            "INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'T', 2, 65.00)",
            aptA
        );
        jdbcTemplate.update(
            "INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'T', 2, 80.00)",
            aptB
        );
        Long aptAId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptA);
        Long aptBId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptB);

        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0988000001', 'DANG_HOAT_DONG')",
            hhA, aptAId
        );
        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0988000002', 'DANG_HOAT_DONG')",
            hhB, aptBId
        );
        householdAId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhA);
        householdBId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhB);

        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Nguyễn Tạm Trú 1', 'NAM')", res1);
        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Trần Tạm Vắng 2', 'NU')", res2);
        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Lê Đồng Thời 3', 'NAM')", res3);

        resident1Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res1);
        resident2Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res2);
        resident3Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res3);
    }

    @AfterEach
    void tearDown() {
        reset(auditLogRepository);
        if (resident1Id == null) {
            return;
        }
        List<Long> residentIds = List.of(resident1Id, resident2Id, resident3Id);
        String placeholders = "?,?,?";
        Object[] args = residentIds.toArray();

        List<Long> tempIds = jdbcTemplate.queryForList(
            "SELECT id_dang_ky FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan IN (" + placeholders + ")",
            Long.class, args
        );
        if (!tempIds.isEmpty()) {
            String tPlaceholders = String.join(",", tempIds.stream().map(id -> "?").toList());
            jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE entity_type = 'TEMPORARY_RESIDENCE' AND entity_id IN (" + tPlaceholders + ")",
                tempIds.stream().map(String::valueOf).toArray()
            );
            jdbcTemplate.update(
                "DELETE FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan IN (" + placeholders + ")",
                args
            );
        }

        List<Long> historyIds = jdbcTemplate.queryForList(
            "SELECT id_lich_su FROM lich_su_cu_tru WHERE id_cu_dan IN (" + placeholders + ")",
            Long.class, args
        );
        if (!historyIds.isEmpty()) {
            String hPlaceholders = String.join(",", historyIds.stream().map(id -> "?").toList());
            jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE entity_type = 'RESIDENCE' AND entity_id IN (" + hPlaceholders + ")",
                historyIds.stream().map(String::valueOf).toArray()
            );
        } else {
            jdbcTemplate.update("DELETE FROM cu_dan WHERE id_cu_dan IN (" + placeholders + ")", args);
            jdbcTemplate.update("DELETE FROM ho_gia_dinh WHERE id_ho IN (?, ?)", householdAId, householdBId);
            jdbcTemplate.update("DELETE FROM can_ho WHERE ma_can_ho IN (?, ?)", aptA, aptB);
        }
    }

    @Test
    void fullTemporaryResidenceContractValidationSearchAndMoveRetention() throws Exception {
        LocalDate today = LocalDate.now(VN_ZONE);
        String moveInDate = today.minusDays(30).toString();
        String moveOutDate = today.minusDays(10).toString();
        String beforeMoveOut = today.minusDays(11).toString();

        // Chưa đăng nhập -> 401 UNAUTHENTICATED
        HttpClient anon = newClient();
        String anonCsrf = fetchCsrf(anon);
        HttpResponse<String> unauthGet = get(anon, "/api/temporary-residences");
        assertEquals(401, unauthGet.statusCode());
        assertEquals("UNAUTHENTICATED", json(unauthGet).get("code").asText());

        HttpResponse<String> unauthPost = postJson(
            anon, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"" + today + "\"}",
            anonCsrf
        );
        assertEquals(401, unauthPost.statusCode());

        // TEMP-17: thuphi01 có HOUSEHOLD_READ (xem được) nhưng thiếu RESIDENT_CHANGE_WRITE (tạo/sửa bị 403)
        HttpClient collector = newClient();
        String collectorCsrf = loginAndRefreshCsrf(collector, "thuphi01", "BlueMoon@123");
        HttpResponse<String> collectorList = get(collector, "/api/temporary-residences?residentId=" + resident1Id);
        assertEquals(200, collectorList.statusCode());
        assertEquals(0, json(collectorList).get("items").size());

        HttpResponse<String> collectorCreate = postJson(
            collector, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"" + today + "\"}",
            collectorCsrf
        );
        assertEquals(403, collectorCreate.statusCode());
        assertEquals("FORBIDDEN", json(collectorCreate).get("code").asText());

        // Đăng nhập admin và qlcudan01
        HttpClient admin = newClient();
        String adminCsrf = loginAndRefreshCsrf(admin, "admin", "BlueMoon@123");
        HttpClient manager = newClient();
        String managerCsrf = loginAndRefreshCsrf(manager, "qlcudan01", "BlueMoon@123");

        // TEMP-18: Thiếu CSRF -> 403 CSRF_INVALID
        HttpResponse<String> noCsrfCreate = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"" + today + "\"}",
            null
        );
        assertEquals(403, noCsrfCreate.statusCode());
        assertEquals("CSRF_INVALID", json(noCsrfCreate).get("code").asText());

        // TEMP-05, TEMP-06, TEMP-08: Validation đầu vào (endDate < startDate, thiếu residentId/householdId, reason > 255, trường cấm)
        HttpResponse<String> badOrder = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-15\",\"endDate\":\"2026-12-14\"}",
            adminCsrf
        );
        assertEquals(400, badOrder.statusCode());
        assertEquals("VALIDATION_ERROR", json(badOrder).get("code").asText());
        assertTrue(json(badOrder).get("fieldErrors").has("endDate"));

        HttpResponse<String> missingRefs = postJson(
            admin, "/api/temporary-residences",
            "{\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-15\"}",
            adminCsrf
        );
        assertEquals(400, missingRefs.statusCode());
        assertTrue(json(missingRefs).get("fieldErrors").has("residentId"));
        assertTrue(json(missingRefs).get("fieldErrors").has("householdId"));

        String longText = "x".repeat(256);
        HttpResponse<String> tooLong = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-15\",\"reason\":\"" + longText + "\",\"locationAddress\":\"" + longText + "\"}",
            adminCsrf
        );
        assertEquals(400, tooLong.statusCode());
        assertTrue(json(tooLong).get("fieldErrors").has("reason"));
        assertTrue(json(tooLong).get("fieldErrors").has("locationAddress"));

        // Gửi trường cấm khi POST (id, version) và gửi enum DB TAM_TRU -> 400
        HttpResponse<String> forbiddenPostFields = postJson(
            admin, "/api/temporary-residences",
            "{\"id\":1,\"version\":0,\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId + ",\"recordType\":\"TAM_TRU\",\"startDate\":\"2026-12-15\"}",
            adminCsrf
        );
        assertEquals(400, forbiddenPostFields.statusCode());
        assertTrue(json(forbiddenPostFields).get("fieldErrors").has("id"));
        assertTrue(json(forbiddenPostFields).get("fieldErrors").has("version"));
        assertTrue(json(forbiddenPostFields).get("fieldErrors").has("recordType"));

        // TEMP-07: Đối tượng tham chiếu không tồn tại
        HttpResponse<String> missingRes = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":999999999,\"householdId\":" + householdAId + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-15\"}",
            adminCsrf
        );
        assertEquals(400, missingRes.statusCode());
        assertEquals("INVALID_RESIDENT_REFERENCE", json(missingRes).get("code").asText());

        HttpResponse<String> missingHh = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":999999999,\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-15\"}",
            adminCsrf
        );
        assertEquals(400, missingHh.statusCode());
        assertEquals("INVALID_HOUSEHOLD_REFERENCE", json(missingHh).get("code").asText());

        // TEMP-01 & TEMP-04: Tạo tạm trú hợp lệ cùng ngày (resident1 không cần là thành viên cư trú chính của householdA)
        HttpResponse<String> createTempRes = postJson(
            manager, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-10\",\"endDate\":\"2026-12-10\""
                + ",\"locationAddress\":\"  Hà Nội  \",\"reason\":\"  Thăm thân  \"}",
            managerCsrf
        );
        assertEquals(201, createTempRes.statusCode());
        JsonNode tr1 = json(createTempRes);
        Long tr1Id = tr1.get("id").asLong();
        assertEquals(resident1Id, tr1.get("residentId").asLong());
        assertEquals(res1, tr1.get("residentCode").asText());
        assertEquals("Nguyễn Tạm Trú 1", tr1.get("residentFullName").asText());
        assertEquals(householdAId, tr1.get("householdId").asLong());
        assertEquals(hhA, tr1.get("householdCode").asText());
        assertEquals(aptA, tr1.get("apartmentCode").asText());
        assertEquals("TEMPORARY_RESIDENCE", tr1.get("recordType").asText());
        assertEquals("2026-12-10", tr1.get("startDate").asText());
        assertEquals("2026-12-10", tr1.get("endDate").asText());
        assertEquals("Hà Nội", tr1.get("locationAddress").asText());
        assertEquals("Thăm thân", tr1.get("reason").asText());
        assertEquals(0L, tr1.get("version").asLong());

        // TEMP-10: Chồng lấn (chung đầu mút 2026-12-10) -> 409 TEMPORARY_REGISTRATION_OVERLAP
        HttpResponse<String> overlapTouching = postJson(
            manager, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-10\",\"endDate\":\"2026-12-15\"}",
            managerCsrf
        );
        assertEquals(409, overlapTouching.statusCode());
        assertEquals("TEMPORARY_REGISTRATION_OVERLAP", json(overlapTouching).get("code").asText());

        // TEMP-03: Liền kề ngày sau (2026-12-11, endDate = null) -> 201 Created
        HttpResponse<String> createOpenTempRes = postJson(
            manager, "/api/temporary-residences",
            "{\"residentId\":" + resident1Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-11\",\"endDate\":null,\"locationAddress\":\"   \",\"reason\":null}",
            managerCsrf
        );
        assertEquals(201, createOpenTempRes.statusCode());
        JsonNode trOpen = json(createOpenTempRes);
        Long trOpenId = trOpen.get("id").asLong();
        assertTrue(trOpen.get("endDate").isNull());
        assertTrue(trOpen.get("locationAddress").isNull());

        // TEMP-11 & TEMP-17: GET chi tiết bởi thuphi01 (chỉ có HOUSEHOLD_READ) -> 200 OK
        HttpResponse<String> detailResp = get(collector, "/api/temporary-residences/" + tr1Id);
        assertEquals(200, detailResp.statusCode());
        assertEquals(aptA, json(detailResp).get("apartmentCode").asText());
        assertEquals(0L, json(detailResp).get("version").asLong());

        // thuphi01 gọi PUT -> 403 FORBIDDEN
        HttpResponse<String> collectorPut = putJson(
            collector, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-10\",\"locationAddress\":\"Huế\",\"reason\":\"Sửa\",\"version\":0}",
            collectorCsrf
        );
        assertEquals(403, collectorPut.statusCode());
        assertEquals("FORBIDDEN", json(collectorPut).get("code").asText());

        // TEMP-18: PUT thiếu CSRF -> 403 CSRF_INVALID
        HttpResponse<String> noCsrfPut = putJson(
            manager, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-10\",\"locationAddress\":\"Huế\",\"reason\":\"Sửa\",\"version\":0}",
            null
        );
        assertEquals(403, noCsrfPut.statusCode());
        assertEquals("CSRF_INVALID", json(noCsrfPut).get("code").asText());

        // TEMP-16: GET/PUT ID không tồn tại -> 404 TEMPORARY_REGISTRATION_NOT_FOUND; ID <= 0 -> 400
        assertEquals("TEMPORARY_REGISTRATION_NOT_FOUND", json(get(admin, "/api/temporary-residences/999999999")).get("code").asText());
        assertEquals(404, get(admin, "/api/temporary-residences/999999999").statusCode());
        HttpResponse<String> putNotFound = putJson(
            admin, "/api/temporary-residences/999999999",
            "{\"endDate\":null,\"locationAddress\":null,\"reason\":null,\"version\":0}",
            adminCsrf
        );
        assertEquals(404, putNotFound.statusCode());
        assertEquals("TEMPORARY_REGISTRATION_NOT_FOUND", json(putNotFound).get("code").asText());
        assertEquals(400, get(admin, "/api/temporary-residences/0").statusCode());

        // TEMP-13: PUT thiếu version hoặc thiếu trường bắt buộc -> 400
        HttpResponse<String> putNoVersion = putJson(
            manager, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-10\",\"locationAddress\":\"Huế\",\"reason\":\"Sửa\"}",
            managerCsrf
        );
        assertEquals(400, putNoVersion.statusCode());
        assertTrue(json(putNoVersion).get("fieldErrors").has("version"));

        HttpResponse<String> putMissingReasonKey = putJson(
            manager, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-10\",\"locationAddress\":\"Huế\",\"version\":0}",
            managerCsrf
        );
        assertEquals(400, putMissingReasonKey.statusCode());
        assertTrue(json(putMissingReasonKey).get("fieldErrors").has("reason"));

        // TEMP-15: PUT sửa trường không được phép (residentId, householdId, recordType, startDate) -> 400
        HttpResponse<String> putForbidden = putJson(
            manager, "/api/temporary-residences/" + tr1Id,
            "{\"residentId\":" + resident2Id + ",\"householdId\":" + householdBId
                + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"2026-12-09\""
                + ",\"endDate\":\"2026-12-10\",\"locationAddress\":\"Huế\",\"reason\":\"Sửa\",\"version\":0}",
            managerCsrf
        );
        assertEquals(400, putForbidden.statusCode());
        JsonNode putForbiddenErrors = json(putForbidden).get("fieldErrors");
        assertTrue(putForbiddenErrors.has("residentId"));
        assertTrue(putForbiddenErrors.has("householdId"));
        assertTrue(putForbiddenErrors.has("recordType"));
        assertTrue(putForbiddenErrors.has("startDate"));

        // PUT mở rộng ngày kết thúc của tr1 sang 2026-12-11 (đụng trOpen) -> 409 TEMPORARY_REGISTRATION_OVERLAP
        HttpResponse<String> putOverlap = putJson(
            manager, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-11\",\"locationAddress\":\"Huế\",\"reason\":\"Kéo dài\",\"version\":0}",
            managerCsrf
        );
        assertEquals(409, putOverlap.statusCode());
        assertEquals("TEMPORARY_REGISTRATION_OVERLAP", json(putOverlap).get("code").asText());

        // TEMP-12: PUT đúng phiên bản -> 200 OK, version tăng lên 1, ghi audit before/after
        HttpResponse<String> putOk = putJson(
            manager, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-10\",\"locationAddress\":\"Đà Nẵng\",\"reason\":\"Cập nhật địa chỉ\",\"version\":0}",
            managerCsrf
        );
        assertEquals(200, putOk.statusCode());
        JsonNode updatedTr1 = json(putOk);
        assertEquals(1L, updatedTr1.get("version").asLong());
        assertEquals("Đà Nẵng", updatedTr1.get("locationAddress").asText());
        assertEquals("Cập nhật địa chỉ", updatedTr1.get("reason").asText());

        String updateAudit = jdbcTemplate.queryForObject(
            "SELECT details_json FROM audit_logs WHERE action = 'TEMPORARY_RESIDENCE_UPDATE' AND entity_type = 'TEMPORARY_RESIDENCE' AND entity_id = ?",
            String.class, String.valueOf(tr1Id)
        );
        assertNotNull(updateAudit);
        assertTrue(updateAudit.contains("before"));
        assertTrue(updateAudit.contains("after"));
        assertTrue(updateAudit.contains("Hà Nội"));
        assertTrue(updateAudit.contains("Đà Nẵng"));

        // Gửi lại PUT với version cũ 0 -> 409 CONCURRENT_MODIFICATION
        HttpResponse<String> stalePut = putJson(
            admin, "/api/temporary-residences/" + tr1Id,
            "{\"endDate\":\"2026-12-10\",\"locationAddress\":\"Cần Thơ\",\"reason\":\"Ghi đè\",\"version\":0}",
            adminCsrf
        );
        assertEquals(409, stalePut.statusCode());
        assertEquals("CONCURRENT_MODIFICATION", json(stalePut).get("code").asText());

        // TEMP-09: resident2 chưa thuộc hộ A -> tạo tạm vắng tại hộ A bị 409 RESIDENCE_CONTEXT_CONFLICT
        HttpResponse<String> absenceNoResidence = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident2Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"" + today.minusDays(20) + "\",\"endDate\":\"" + today.minusDays(15) + "\"}",
            adminCsrf
        );
        assertEquals(409, absenceNoResidence.statusCode());
        assertEquals("RESIDENCE_CONTEXT_CONFLICT", json(absenceNoResidence).get("code").asText());

        // Chuyển resident2 vào hộ A ngày moveInDate (CON)
        HttpResponse<String> moveInRes2 = postJson(
            admin, "/api/residents/" + resident2Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + moveInDate + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(201, moveInRes2.statusCode());

        // TEMP-09: Tạm vắng bắt đầu trước moveInDate -> 409 RESIDENCE_CONTEXT_CONFLICT
        HttpResponse<String> absenceBeforeMoveIn = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident2Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"" + today.minusDays(31) + "\",\"endDate\":\"" + today.minusDays(25) + "\"}",
            adminCsrf
        );
        assertEquals(409, absenceBeforeMoveIn.statusCode());
        assertEquals("RESIDENCE_CONTEXT_CONFLICT", json(absenceBeforeMoveIn).get("code").asText());

        // TEMP-02: Tạo tạm vắng hợp lệ trong giai đoạn cư trú tại hộ A (kết thúc trước moveOutDate)
        HttpResponse<String> createAbsence = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident2Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"" + today.minusDays(20) + "\",\"endDate\":\"" + beforeMoveOut
                + "\",\"locationAddress\":\"TP.HCM\",\"reason\":\"Công tác\"}",
            adminCsrf
        );
        assertEquals(201, createAbsence.statusCode());
        Long absenceId = json(createAbsence).get("id").asLong();

        // TEMP-24: Cho resident2 rời hộ A ngày moveOutDate và chuyển sang hộ B cùng ngày
        assertEquals(201, postJson(
            admin, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + moveOutDate + "\"}",
            adminCsrf
        ).statusCode());
        assertEquals(201, postJson(
            admin, "/api/residents/" + resident2Id + "/move-ins",
            "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + moveOutDate + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        ).statusCode());

        // TEMP-24: Đăng ký tạm vắng cũ vẫn giữ householdA
        HttpResponse<String> absenceAfterMove = get(admin, "/api/temporary-residences/" + absenceId);
        assertEquals(200, absenceAfterMove.statusCode());
        assertEquals(householdAId, json(absenceAfterMove).get("householdId").asLong());
        assertEquals(hhA, json(absenceAfterMove).get("householdCode").asText());
        assertEquals(aptA, json(absenceAfterMove).get("apartmentCode").asText());

        // TEMP-09 trên giai đoạn cư trú đã đóng tại hộ A:
        // - Mở không có endDate -> 409 RESIDENCE_CONTEXT_CONFLICT
        HttpResponse<String> openOnClosedPeriod = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident2Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_ABSENCE\",\"startDate\":\"" + today.minusDays(25) + "\",\"endDate\":null}",
            adminCsrf
        );
        assertEquals(409, openOnClosedPeriod.statusCode());
        assertEquals("RESIDENCE_CONTEXT_CONFLICT", json(openOnClosedPeriod).get("code").asText());

        // - Cập nhật endDate = moveOutDate hoặc null trên absenceId -> 409 RESIDENCE_CONTEXT_CONFLICT
        HttpResponse<String> putEndEqualsMoveOut = putJson(
            admin, "/api/temporary-residences/" + absenceId,
            "{\"endDate\":\"" + moveOutDate + "\",\"locationAddress\":\"TP.HCM\",\"reason\":\"Kéo dài sai\",\"version\":0}",
            adminCsrf
        );
        assertEquals(409, putEndEqualsMoveOut.statusCode());
        assertEquals("RESIDENCE_CONTEXT_CONFLICT", json(putEndEqualsMoveOut).get("code").asText());

        HttpResponse<String> putClearEndOnClosed = putJson(
            admin, "/api/temporary-residences/" + absenceId,
            "{\"endDate\":null,\"locationAddress\":\"TP.HCM\",\"reason\":\"Bỏ ngày kết thúc\",\"version\":0}",
            adminCsrf
        );
        assertEquals(409, putClearEndOnClosed.statusCode());
        assertEquals("RESIDENCE_CONTEXT_CONFLICT", json(putClearEndOnClosed).get("code").asText());

        // TEMP-21: Lọc danh sách theo khoảng ngày (giao nhau) & sắp xếp startDate DESC, id DESC
        HttpResponse<String> listAllRes1 = get(
            admin, "/api/temporary-residences?residentId=" + resident1Id + "&recordType=TEMPORARY_RESIDENCE&fromDate=2026-12-10&toDate=2026-12-10&page=0&size=20"
        );
        assertEquals(200, listAllRes1.statusCode());
        JsonNode list1Json = json(listAllRes1);
        assertEquals(1, list1Json.get("totalElements").asLong());
        assertEquals(tr1Id, list1Json.get("items").get(0).get("id").asLong());

        // Khoảng [2026-12-12, 2026-12-31] phải trả về trOpen (startDate=2026-12-11, endDate=NULL)
        HttpResponse<String> listOpenOverlap = get(
            admin, "/api/temporary-residences?residentId=" + resident1Id + "&fromDate=2026-12-12&toDate=2026-12-31"
        );
        assertEquals(200, listOpenOverlap.statusCode());
        assertEquals(1, json(listOpenOverlap).get("totalElements").asLong());
        assertEquals(trOpenId, json(listOpenOverlap).get("items").get(0).get("id").asLong());

        // Cả 2 bản ghi của resident1 sắp xếp startDate DESC -> trOpen (12-11) trước tr1 (12-10)
        HttpResponse<String> listOrdered = get(
            admin, "/api/temporary-residences?residentId=" + resident1Id + "&page=0&size=1"
        );
        assertEquals(200, listOrdered.statusCode());
        JsonNode orderedJson = json(listOrdered);
        assertEquals(2, orderedJson.get("totalElements").asLong());
        assertEquals(2, orderedJson.get("totalPages").asInt());
        assertEquals(trOpenId, orderedJson.get("items").get(0).get("id").asLong());

        // TEMP-22: Trang vượt quá dữ liệu & không có kết quả -> 200, items: []
        HttpResponse<String> pageBeyond = get(
            admin, "/api/temporary-residences?residentId=" + resident1Id + "&page=5&size=10"
        );
        assertEquals(200, pageBeyond.statusCode());
        assertEquals(0, json(pageBeyond).get("items").size());
        assertEquals(2, json(pageBeyond).get("totalElements").asLong());

        HttpResponse<String> emptyFilter = get(
            admin, "/api/temporary-residences?residentId=999999999"
        );
        assertEquals(200, emptyFilter.statusCode());
        assertEquals(0, json(emptyFilter).get("items").size());
        assertEquals(0, json(emptyFilter).get("totalElements").asLong());

        // Bộ lọc sai định dạng -> 400 VALIDATION_ERROR
        assertEquals(400, get(admin, "/api/temporary-residences?fromDate=2026-12-20&toDate=2026-12-10").statusCode());
        assertEquals(400, get(admin, "/api/temporary-residences?recordType=TAM_TRU").statusCode());
        assertEquals(400, get(admin, "/api/temporary-residences?page=-1&size=101").statusCode());
    }

    @Test
    void concurrentCreateOverlapAndConcurrentUpdateVersionLocking() throws Exception {
        HttpClient c1 = newClient();
        String csrf1 = loginAndRefreshCsrf(c1, "admin", "BlueMoon@123");
        HttpClient c2 = newClient();
        String csrf2 = loginAndRefreshCsrf(c2, "qlcudan01", "BlueMoon@123");

        // TEMP-20: Hai request POST chồng lấn đồng thời -> 1 cái 201, 1 cái 409
        String createBody1 = "{\"residentId\":" + resident3Id + ",\"householdId\":" + householdAId
            + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-01\",\"endDate\":\"2026-12-10\"}";
        String createBody2 = "{\"residentId\":" + resident3Id + ",\"householdId\":" + householdAId
            + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-05\",\"endDate\":\"2026-12-15\"}";

        List<HttpResponse<String>> createResponses = runConcurrently(
            () -> postJson(c1, "/api/temporary-residences", createBody1, csrf1),
            () -> postJson(c2, "/api/temporary-residences", createBody2, csrf2)
        );
        List<Integer> createStatuses = createResponses.stream().map(HttpResponse::statusCode).sorted().toList();
        assertEquals(List.of(201, 409), createStatuses);

        Integer createdCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan = ?",
            Integer.class, resident3Id
        );
        assertEquals(1, createdCount);

        Long winnerId = jdbcTemplate.queryForObject(
            "SELECT id_dang_ky FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan = ?",
            Long.class, resident3Id
        );

        // TEMP-14: Hai request PUT đồng thời cùng version = 0 -> 1 cái 200 (version=1), 1 cái 409 CONCURRENT_MODIFICATION
        String putBody1 = "{\"endDate\":\"2026-12-20\",\"locationAddress\":\"Cập nhật A\",\"reason\":\"Lý do A\",\"version\":0}";
        String putBody2 = "{\"endDate\":\"2026-12-21\",\"locationAddress\":\"Cập nhật B\",\"reason\":\"Lý do B\",\"version\":0}";

        List<HttpResponse<String>> putResponses = runConcurrently(
            () -> putJson(c1, "/api/temporary-residences/" + winnerId, putBody1, csrf1),
            () -> putJson(c2, "/api/temporary-residences/" + winnerId, putBody2, csrf2)
        );
        List<Integer> putStatuses = putResponses.stream().map(HttpResponse::statusCode).sorted().toList();
        assertEquals(List.of(200, 409), putStatuses);

        for (HttpResponse<String> resp : putResponses) {
            JsonNode node = json(resp);
            if (resp.statusCode() == 200) {
                assertEquals(1L, node.get("version").asLong());
            } else {
                assertEquals("CONCURRENT_MODIFICATION", node.get("code").asText());
            }
        }

        Long dbVersion = jdbcTemplate.queryForObject(
            "SELECT version FROM dang_ky_tam_tru_tam_vang WHERE id_dang_ky = ?",
            Long.class, winnerId
        );
        assertEquals(1L, dbVersion);
    }

    @Test
    void auditFailureRollsBackCreateAndUpdateIncludingVersion() throws Exception {
        HttpClient admin = newClient();
        String csrf = loginAndRefreshCsrf(admin, "admin", "BlueMoon@123");

        // TEMP-19 (POST): Lỗi ghi audit -> rollback không tạo bản ghi
        doThrow(new RuntimeException("Simulated audit failure on create"))
            .when(auditLogRepository)
            .saveAndFlush(any());

        HttpResponse<String> failedCreate = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident3Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-01\",\"endDate\":\"2026-12-05\"}",
            csrf
        );
        assertEquals(500, failedCreate.statusCode());
        assertEquals("INTERNAL_ERROR", json(failedCreate).get("code").asText());
        assertEquals(
            0,
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan = ?",
                Integer.class, resident3Id
            )
        );

        // Tạo bản ghi thành công rồi giả lập lỗi audit khi PUT -> rollback cả dữ liệu và version
        reset(auditLogRepository);
        HttpResponse<String> okCreate = postJson(
            admin, "/api/temporary-residences",
            "{\"residentId\":" + resident3Id + ",\"householdId\":" + householdAId
                + ",\"recordType\":\"TEMPORARY_RESIDENCE\",\"startDate\":\"2026-12-01\",\"endDate\":\"2026-12-05\""
                + ",\"locationAddress\":\"Địa chỉ cũ\",\"reason\":\"Lý do cũ\"}",
            csrf
        );
        assertEquals(201, okCreate.statusCode());
        Long regId = json(okCreate).get("id").asLong();

        doThrow(new RuntimeException("Simulated audit failure on update"))
            .when(auditLogRepository)
            .saveAndFlush(any());

        HttpResponse<String> failedUpdate = putJson(
            admin, "/api/temporary-residences/" + regId,
            "{\"endDate\":\"2026-12-09\",\"locationAddress\":\"Địa chỉ mới\",\"reason\":\"Lý do mới\",\"version\":0}",
            csrf
        );
        assertEquals(500, failedUpdate.statusCode());

        Map<String, Object> row = jdbcTemplate.queryForMap(
            "SELECT ngay_ket_thuc, dia_chi_lien_quan, ly_do, version FROM dang_ky_tam_tru_tam_vang WHERE id_dang_ky = ?",
            regId
        );
        assertEquals("2026-12-05", row.get("ngay_ket_thuc").toString());
        assertEquals("Địa chỉ cũ", row.get("dia_chi_lien_quan"));
        assertEquals("Lý do cũ", row.get("ly_do"));
        assertEquals(0L, ((Number) row.get("version")).longValue());
    }

    @FunctionalInterface
    private interface HttpTask {
        HttpResponse<String> run() throws Exception;
    }

    private List<HttpResponse<String>> runConcurrently(HttpTask t1, HttpTask t2) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<HttpResponse<String>> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return t1.run();
            });
            Future<HttpResponse<String>> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return t2.run();
            });
            ready.await();
            start.countDown();
            List<HttpResponse<String>> results = new ArrayList<>();
            results.add(f1.get());
            results.add(f2.get());
            return results;
        } finally {
            pool.shutdownNow();
        }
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
            client, "/api/auth/login",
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

    private HttpResponse<String> putJson(HttpClient client, String path, String body, String csrfToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            builder.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return objectMapper.readTree(response.body());
    }
}
