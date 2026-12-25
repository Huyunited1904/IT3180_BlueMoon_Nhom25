package com.bluemoon.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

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
class ResidenceMovementIntegrationTest {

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
        String tag = UUID.randomUUID().toString().substring(0, 8);
        aptA = "IT-A-" + tag;
        aptB = "IT-B-" + tag;
        hhA = "HD-IT-A-" + tag;
        hhB = "HD-IT-B-" + tag;
        res1 = "CD-IT-1-" + tag;
        res2 = "CD-IT-2-" + tag;
        res3 = "CD-IT-3-" + tag;

        jdbcTemplate.update(
            "INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'T', 1, 60.00)",
            aptA
        );
        jdbcTemplate.update(
            "INSERT INTO can_ho (ma_can_ho, toa_nha, tang, dien_tich) VALUES (?, 'T', 1, 75.00)",
            aptB
        );
        Long aptAId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptA);
        Long aptBId = jdbcTemplate.queryForObject("SELECT id_can_ho FROM can_ho WHERE ma_can_ho = ?", Long.class, aptB);

        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0999000001', 'DANG_HOAT_DONG')",
            hhA, aptAId
        );
        jdbcTemplate.update(
            "INSERT INTO ho_gia_dinh (ma_ho, id_can_ho, sdt_lien_he, trang_thai) VALUES (?, ?, '0999000002', 'DANG_HOAT_DONG')",
            hhB, aptBId
        );
        householdAId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhA);
        householdBId = jdbcTemplate.queryForObject("SELECT id_ho FROM ho_gia_dinh WHERE ma_ho = ?", Long.class, hhB);

        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Cư dân test 1', 'NAM')", res1);
        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Cư dân test 2', 'NU')", res2);
        jdbcTemplate.update("INSERT INTO cu_dan (ma_cu_dan, ho_ten, gioi_tinh) VALUES (?, 'Cư dân test 3', 'NAM')", res3);

        resident1Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res1);
        resident2Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res2);
        resident3Id = jdbcTemplate.queryForObject("SELECT id_cu_dan FROM cu_dan WHERE ma_cu_dan = ?", Long.class, res3);
    }

    @AfterEach
    void tearDown() {
        // Không DROP/CREATE trigger vì trigger trg_cu_tru_bd bảo vệ lịch sử cư trú
        // và tài khoản ứng dụng không cần quyền SUPER. Chỉ dọn các bảng cho phép xóa.
        if (resident1Id == null) {
            return;
        }
        List<Long> residentIds = List.of(resident1Id, resident2Id, resident3Id);
        String placeholders = "?,?,?";
        Object[] args = residentIds.toArray();
        List<Long> historyIds = jdbcTemplate.queryForList(
            "SELECT id_lich_su FROM lich_su_cu_tru WHERE id_cu_dan IN (" + placeholders + ")",
            Long.class, args
        );
        jdbcTemplate.update(
            "DELETE FROM dang_ky_tam_tru_tam_vang WHERE id_cu_dan IN (" + placeholders + ")",
            args
        );
        if (!historyIds.isEmpty()) {
            String hPlaceholders = String.join(",", historyIds.stream().map(id -> "?").toList());
            jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE entity_type = 'RESIDENCE' AND entity_id IN (" + hPlaceholders + ")",
                historyIds.stream().map(String::valueOf).toArray()
            );
        } else {
            // Nếu chưa có dòng lich_su_cu_tru nào (ví dụ test rollback), dọn sạch cả cư dân/hộ/căn hộ.
            jdbcTemplate.update("DELETE FROM cu_dan WHERE id_cu_dan IN (" + placeholders + ")", args);
            jdbcTemplate.update("DELETE FROM ho_gia_dinh WHERE id_ho IN (?, ?)", householdAId, householdBId);
            jdbcTemplate.update("DELETE FROM can_ho WHERE ma_can_ho IN (?, ?)", aptA, aptB);
        }
    }

    @Test
    void fullMoveInMoveOutContractAndEdgeCases() throws Exception {
        LocalDate today = LocalDate.now(VN_ZONE);
        String d1 = today.minusDays(20).toString();
        String d2 = today.minusDays(10).toString();
        String dBeforeD2 = today.minusDays(11).toString();
        String dFuture = today.plusDays(1).toString();

        // MOVE-16: Chưa đăng nhập -> 401 UNAUTHENTICATED (kèm CSRF để đi qua CSRF filter)
        HttpClient anon = newClient();
        String anonCsrf = fetchCsrf(anon);
        HttpResponse<String> unauth = postJson(
            anon, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            anonCsrf
        );
        assertEquals(401, unauth.statusCode());
        assertEquals("UNAUTHENTICATED", json(unauth).get("code").asText());

        // MOVE-16: Thiếu quyền RESIDENT_CHANGE_WRITE (thuphi01) -> 403 FORBIDDEN
        HttpClient collector = newClient();
        String collectorCsrf = loginAndRefreshCsrf(collector, "thuphi01", "BlueMoon@123");
        HttpResponse<String> forbidden = postJson(
            collector, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            collectorCsrf
        );
        assertEquals(403, forbidden.statusCode());
        assertEquals("FORBIDDEN", json(forbidden).get("code").asText());

        // Đăng nhập admin và qlcudan01
        HttpClient admin = newClient();
        String adminCsrf = loginAndRefreshCsrf(admin, "admin", "BlueMoon@123");
        HttpClient manager = newClient();
        String managerCsrf = loginAndRefreshCsrf(manager, "qlcudan01", "BlueMoon@123");

        // MOVE-17: Thiếu CSRF -> 403 CSRF_INVALID
        HttpResponse<String> noCsrf = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            null
        );
        assertEquals(403, noCsrf.statusCode());
        assertEquals("CSRF_INVALID", json(noCsrf).get("code").asText());

        // MOVE-08 & MOVE-24: Ngày sai định dạng, ngày tương lai, enum sai, note > 255
        HttpResponse<String> badDate = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"2026-02-30\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(400, badDate.statusCode());
        assertEquals("VALIDATION_ERROR", json(badDate).get("code").asText());
        assertTrue(json(badDate).get("fieldErrors").has("effectiveDate"));

        HttpResponse<String> futureDate = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + dFuture + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(400, futureDate.statusCode());
        assertEquals("VALIDATION_ERROR", json(futureDate).get("code").asText());

        String longNote = "a".repeat(256);
        HttpResponse<String> badEnumAndNote = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"Con\",\"note\":\"" + longNote + "\"}",
            adminCsrf
        );
        assertEquals(400, badEnumAndNote.statusCode());
        assertEquals("VALIDATION_ERROR", json(badEnumAndNote).get("code").asText());
        assertTrue(json(badEnumAndNote).get("fieldErrors").has("relationshipToHead"));
        assertTrue(json(badEnumAndNote).get("fieldErrors").has("note"));

        // residentId không phải số -> 400 VALIDATION_ERROR (không 500)
        HttpResponse<String> badPathId = postJson(
            admin, "/api/residents/abc/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(400, badPathId.statusCode());
        assertEquals("VALIDATION_ERROR", json(badPathId).get("code").asText());

        // MOVE-03: Cư dân không tồn tại -> 404 RESIDENT_NOT_FOUND
        HttpResponse<String> notFoundRes = postJson(
            admin, "/api/residents/999999999/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(404, notFoundRes.statusCode());
        assertEquals("RESIDENT_NOT_FOUND", json(notFoundRes).get("code").asText());

        // MOVE-04: Hộ đích không tồn tại -> 400 INVALID_HOUSEHOLD_REFERENCE
        HttpResponse<String> badHousehold = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":999999999,\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(400, badHousehold.statusCode());
        assertEquals("INVALID_HOUSEHOLD_REFERENCE", json(badHousehold).get("code").asText());

        // MOVE-06: Chuyển đi khi chưa có hộ -> 409 RESIDENT_NOT_ASSIGNED
        HttpResponse<String> notAssigned = postJson(
            admin, "/api/residents/" + resident1Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\"}",
            adminCsrf
        );
        assertEquals(409, notAssigned.statusCode());
        assertEquals("RESIDENT_NOT_ASSIGNED", json(notAssigned).get("code").asText());

        // MOVE-01 & MOVE-25: admin ghi nhận resident1 chuyển đến hộ A (CHU_HO) kèm note
        HttpResponse<String> moveInHead = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CHU_HO\",\"note\":\"  Chủ hộ mới chuyển đến  \"}",
            adminCsrf
        );
        assertEquals(201, moveInHead.statusCode());
        JsonNode headJson = json(moveInHead);
        Long headEventId = headJson.get("eventId").asLong();
        assertEquals("MOVE_IN", headJson.get("eventType").asText());
        assertEquals("Chủ hộ mới chuyển đến", headJson.get("note").asText());

        // Kiểm tra audit chứa note của move-in
        String auditDetails = jdbcTemplate.queryForObject(
            "SELECT details_json FROM audit_logs WHERE action = 'MOVE_IN' AND entity_type = 'RESIDENCE' AND entity_id = ?",
            String.class, String.valueOf(headEventId)
        );
        assertNotNull(auditDetails);
        assertTrue(auditDetails.contains("Chủ hộ mới chuyển đến"));

        // MOVE-05: Chuyển đến khi đã có hộ -> 409 RESIDENT_ALREADY_ASSIGNED
        HttpResponse<String> alreadyAssigned = postJson(
            admin, "/api/residents/" + resident1Id + "/move-ins",
            "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + d2 + "\",\"relationshipToHead\":\"CON\"}",
            adminCsrf
        );
        assertEquals(409, alreadyAssigned.statusCode());
        assertEquals("RESIDENT_ALREADY_ASSIGNED", json(alreadyAssigned).get("code").asText());

        // MOVE-19: resident2 chuyển đến hộ A với CHU_HO khi đã có chủ hộ -> 409 HOUSEHOLD_HEAD_CONFLICT
        HttpResponse<String> headConflict = postJson(
            admin, "/api/residents/" + resident2Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CHU_HO\"}",
            adminCsrf
        );
        assertEquals(409, headConflict.statusCode());
        assertEquals("HOUSEHOLD_HEAD_CONFLICT", json(headConflict).get("code").asText());

        // MOVE-11: Chủ hộ (resident1) chuyển đi -> 409 HOUSEHOLD_HEAD_CHANGE_REQUIRED (kể cả khi chỉ có 1 người)
        HttpResponse<String> headMoveOut = postJson(
            admin, "/api/residents/" + resident1Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d2 + "\"}",
            adminCsrf
        );
        assertEquals(409, headMoveOut.statusCode());
        assertEquals("HOUSEHOLD_HEAD_CHANGE_REQUIRED", json(headMoveOut).get("code").asText());

        // Cho resident2 chuyển đến hộ A với vai trò CON (bởi admin), note khoảng trắng -> null
        HttpResponse<String> moveIn2 = postJson(
            admin, "/api/residents/" + resident2Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\",\"note\":\"   \"}",
            adminCsrf
        );
        assertEquals(201, moveIn2.statusCode());
        JsonNode m2Json = json(moveIn2);
        Long res2EventId = m2Json.get("eventId").asLong();
        assertTrue(m2Json.get("note").isNull());

        Map<String, Object> beforeMoveOutRow = jdbcTemplate.queryForMap(
            "SELECT nguoi_ghi_nhan_id, tao_luc FROM lich_su_cu_tru WHERE id_lich_su = ?",
            res2EventId
        );
        long originalRecorderId = ((Number) beforeMoveOutRow.get("nguoi_ghi_nhan_id")).longValue();
        Object originalCreatedAt = beforeMoveOutRow.get("tao_luc");

        // MOVE-07: Hộ nguồn không khớp -> 409 HOUSEHOLD_ASSIGNMENT_CHANGED
        HttpResponse<String> wrongHousehold = postJson(
            manager, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + d2 + "\"}",
            managerCsrf
        );
        assertEquals(409, wrongHousehold.statusCode());
        assertEquals("HOUSEHOLD_ASSIGNMENT_CHANGED", json(wrongHousehold).get("code").asText());

        // MOVE-10: Chuyển đi cùng ngày chuyển đến của cùng lượt -> 409 RESIDENCE_DATE_CONFLICT
        HttpResponse<String> sameDayOut = postJson(
            manager, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\"}",
            managerCsrf
        );
        assertEquals(409, sameDayOut.statusCode());
        assertEquals("RESIDENCE_DATE_CONFLICT", json(sameDayOut).get("code").asText());

        // MOVE-20: Tạm vắng không có ngày kết thúc -> 409 TEMPORARY_ABSENCE_CONFLICT
        jdbcTemplate.update(
            "INSERT INTO dang_ky_tam_tru_tam_vang (id_cu_dan, id_ho, loai_dang_ky, ngay_bat_dau, ngay_ket_thuc, nguoi_ghi_nhan_id) " +
            "VALUES (?, ?, 'TAM_VANG', ?, NULL, 1)",
            resident2Id, householdAId, today.minusDays(15)
        );
        assertEquals("TEMPORARY_ABSENCE_CONFLICT", json(postJson(
            manager, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d2 + "\"}",
            managerCsrf
        )).get("code").asText());

        // MOVE-21: Tạm vắng kết thúc đúng ngày chuyển đi -> 409 TEMPORARY_ABSENCE_CONFLICT
        jdbcTemplate.update("UPDATE dang_ky_tam_tru_tam_vang SET ngay_ket_thuc = ? WHERE id_cu_dan = ?", d2, resident2Id);
        assertEquals("TEMPORARY_ABSENCE_CONFLICT", json(postJson(
            manager, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d2 + "\"}",
            managerCsrf
        )).get("code").asText());

        // MOVE-22: Tạm vắng bắt đầu sau ngày chuyển đi -> 409 TEMPORARY_ABSENCE_CONFLICT
        jdbcTemplate.update(
            "UPDATE dang_ky_tam_tru_tam_vang SET ngay_bat_dau = ?, ngay_ket_thuc = ? WHERE id_cu_dan = ?",
            today.minusDays(5), today.minusDays(2), resident2Id
        );
        assertEquals("TEMPORARY_ABSENCE_CONFLICT", json(postJson(
            manager, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d2 + "\"}",
            managerCsrf
        )).get("code").asText());

        // MOVE-23: Tạm vắng kết thúc TRƯỚC ngày chuyển đi -> hợp lệ!
        jdbcTemplate.update(
            "UPDATE dang_ky_tam_tru_tam_vang SET ngay_bat_dau = ?, ngay_ket_thuc = ? WHERE id_cu_dan = ?",
            today.minusDays(15), dBeforeD2, resident2Id
        );

        // MOVE-02 & MOVE-26: qlcudan01 ghi nhận resident2 rời hộ A ngày d2
        HttpResponse<String> moveOut2 = postJson(
            manager, "/api/residents/" + resident2Id + "/move-outs",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d2 + "\",\"note\":\"Chuyển sang hộ B\"}",
            managerCsrf
        );
        assertEquals(201, moveOut2.statusCode());
        JsonNode mo2Json = json(moveOut2);
        assertEquals(res2EventId, mo2Json.get("eventId").asLong());
        assertEquals("MOVE_OUT", mo2Json.get("eventType").asText());
        assertEquals(householdAId, mo2Json.get("householdId").asLong());
        assertEquals("Chuyển sang hộ B", mo2Json.get("note").asText());

        // MOVE-26: nguoi_ghi_nhan_id & tao_luc KHÔNG bị ghi đè; audit MOVE_OUT ghi bởi qlcudan01
        Map<String, Object> afterMoveOutRow = jdbcTemplate.queryForMap(
            "SELECT nguoi_ghi_nhan_id, tao_luc, ly_do_chuyen_di FROM lich_su_cu_tru WHERE id_lich_su = ?",
            res2EventId
        );
        assertEquals(originalRecorderId, ((Number) afterMoveOutRow.get("nguoi_ghi_nhan_id")).longValue());
        assertEquals(originalCreatedAt, afterMoveOutRow.get("tao_luc"));
        assertEquals("Chuyển sang hộ B", afterMoveOutRow.get("ly_do_chuyen_di"));

        String moveOutActor = jdbcTemplate.queryForObject(
            "SELECT actor_username FROM audit_logs WHERE action = 'MOVE_OUT' AND entity_type = 'RESIDENCE' AND entity_id = ?",
            String.class, String.valueOf(res2EventId)
        );
        assertEquals("qlcudan01", moveOutActor);

        // MOVE-14: Hồ sơ còn tồn tại, không còn trong v_cu_dan_hien_tai
        Integer currentCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM v_cu_dan_hien_tai WHERE id_cu_dan = ?", Integer.class, resident2Id
        );
        assertEquals(0, currentCount);

        // MOVE-09: Chuyển đến hộ B trước ngày rời hộ A (dBeforeD2) -> 409 RESIDENCE_DATE_CONFLICT
        HttpResponse<String> beforeLast = postJson(
            manager, "/api/residents/" + resident2Id + "/move-ins",
            "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + dBeforeD2 + "\",\"relationshipToHead\":\"CHU_HO\"}",
            managerCsrf
        );
        assertEquals(409, beforeLast.statusCode());
        assertEquals("RESIDENCE_DATE_CONFLICT", json(beforeLast).get("code").asText());

        // MOVE-18: Rời A và đến B CÙNG NGÀY d2 -> 201 Created!
        HttpResponse<String> sameDayToB = postJson(
            manager, "/api/residents/" + resident2Id + "/move-ins",
            "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + d2 + "\",\"relationshipToHead\":\"CHU_HO\"}",
            managerCsrf
        );
        assertEquals(201, sameDayToB.statusCode());
        assertNotEquals(res2EventId, json(sameDayToB).get("eventId").asLong());
    }

    @Test
    void concurrentMoveInsAllowOnlyOne() throws Exception {
        // MOVE-12: Hai request chuyển đến cùng cư dân đồng thời -> 1 cái 201, 1 cái 409
        String d1 = LocalDate.now(VN_ZONE).minusDays(5).toString();
        HttpClient c1 = newClient();
        String csrf1 = loginAndRefreshCsrf(c1, "admin", "BlueMoon@123");
        HttpClient c2 = newClient();
        String csrf2 = loginAndRefreshCsrf(c2, "qlcudan01", "BlueMoon@123");

        String bodyA = "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}";
        String bodyB = "{\"householdId\":" + householdBId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}";

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return postJson(c1, "/api/residents/" + resident3Id + "/move-ins", bodyA, csrf1).statusCode();
            }));
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return postJson(c2, "/api/residents/" + resident3Id + "/move-ins", bodyB, csrf2).statusCode();
            }));
            ready.await();
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : futures) {
                statuses.add(f.get());
            }
            statuses.sort(Integer::compareTo);
            assertEquals(List.of(201, 409), statuses);

            Integer openRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM lich_su_cu_tru WHERE id_cu_dan = ? AND ngay_chuyen_di IS NULL",
                Integer.class, resident3Id
            );
            assertEquals(1, openRows);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void auditFailureRollsBackMoveIn() throws Exception {
        // MOVE-13: Lỗi khi ghi audit -> rollback toàn bộ request
        HttpClient admin = newClient();
        String csrf = loginAndRefreshCsrf(admin, "admin", "BlueMoon@123");
        String d1 = LocalDate.now(VN_ZONE).minusDays(3).toString();

        doThrow(new RuntimeException("Simulated audit failure"))
            .when(auditLogRepository)
            .saveAndFlush(any());

        HttpResponse<String> resp = postJson(
            admin, "/api/residents/" + resident3Id + "/move-ins",
            "{\"householdId\":" + householdAId + ",\"effectiveDate\":\"" + d1 + "\",\"relationshipToHead\":\"CON\"}",
            csrf
        );
        assertEquals(500, resp.statusCode());
        assertEquals("INTERNAL_ERROR", json(resp).get("code").asText());

        Integer rows = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM lich_su_cu_tru WHERE id_cu_dan = ?",
            Integer.class, resident3Id
        );
        assertEquals(0, rows);
    }

    private HttpClient newClient() {
        return HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();
    }

    private String fetchCsrf(HttpClient client) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/csrf"))
            .GET()
            .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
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
