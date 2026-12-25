package com.bluemoon.backend;

import com.bluemoon.backend.controller.VoluntaryContributionController;
import com.bluemoon.backend.dto.CreatePaymentRequest;
import com.bluemoon.backend.dto.CreateVoluntaryContributionRequest;
import com.bluemoon.backend.entity.*;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.PaymentTransactionRepository;
import com.bluemoon.backend.service.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Test logic thuần Java: không giả định đây là test transaction/MySQL thật. */
public class VoluntaryContributionSmoke {
    private static int passed;
    private static final ObjectMapper MAPPER = JsonMapper.builder().build();
    private static final ObjectReader READER = MAPPER.readerFor(JsonNode.class)
        .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final String UUID_KEY = "ABCDEFAB-1234-1234-1234-ABCDEFABCDEF";
    private static final String BASE = """
        {"householdId":1,"feeId":2,"periodId":3,"amount":%s,"paymentMethod":"CASH","note":"  test  "}
        """;

    public static void main(String[] args) {
        run();
        System.out.println("PASS: " + passed + " assertions / scenarios (logic only)");
    }

    public static void run() {
        passed = 0;
        var r = request("100000.00");
        check(r.amount().equals(new BigDecimal("100000")), "decimal zeros normalize");
        check(r.note().equals("test"), "trim");
        check(request("9999999999999").amount().longValueExact() == 9999999999999L, "upper bound");
        for (String amount : List.of("0","-1","100000.5","9999999999999.001","10000000000000","\"1000\"","null")) {
            expect("VALIDATION_ERROR", () -> request(amount));
        }
        expect("VALIDATION_ERROR", () -> parse(BASE.formatted("1000").replace("\"householdId\":1", "\"householdId\":1.1")));
        expect("VALIDATION_ERROR", () -> parse(BASE.formatted("1000").replace("\"note\":", "\"requestId\":")));
        expect("VALIDATION_ERROR", () -> parse(BASE.formatted("1000").replace("\"note\":", "\"collectedBy\":")));
        var controller = new VoluntaryContributionController(null, null, MAPPER);
        expect("VALIDATION_ERROR", () -> controller.record("abc", BASE.formatted("1000") + " {}", null));
        expect("VALIDATION_ERROR", () -> controller.record("abc", BASE.formatted("1000").replace("\"amount\":", "\"amount\":1,\"amount\":"), null));
        check(VoluntaryContributionService.normalizeKey(UUID_KEY).equals(UUID_KEY.toLowerCase(Locale.ROOT)), "UUID canonical");
        check(VoluntaryContributionService.normalizeKey("Abc_12-x").equals("Abc_12-x"), "non UUID case");
        expect("IDEMPOTENCY_KEY_REQUIRED", () -> VoluntaryContributionService.normalizeKey(null));
        expect("VALIDATION_ERROR", () -> VoluntaryContributionService.normalizeKey(" bad"));
        expect("VALIDATION_ERROR", () -> VoluntaryContributionService.normalizeKey("a".repeat(81)));

        Fixture f = new Fixture();
        check(f.service.record(r, 1L, UUID_KEY).created(), "new contribution");
        check(f.rows.size() == 1 && f.auditCount == 1, "one payment and audit");
        var first = f.rows.get(UUID_KEY.toLowerCase(Locale.ROOT));
        check(first.getReceivable() == null && first.getAmount().intValueExact() == 100000, "no receivable");
        check(!f.service.record(request("100000"), 1L, UUID_KEY).created(), "replay");
        check(f.rows.size() == 1 && f.auditCount == 1, "no duplicate/audit");
        expect("IDEMPOTENCY_KEY_CONFLICT", () -> f.service.record(request("100001"), 1L, UUID_KEY));
        expect("IDEMPOTENCY_KEY_CONFLICT", () -> f.service.record(r, 2L, UUID_KEY));
        f.closed = true;
        expect("CONTRIBUTION_PERIOD_NOT_OPEN", () -> f.service.record(r, 1L, "closed"));
        f.cancelled = true;
        check(f.service.record(r, 1L, UUID_KEY).response().get("status").equals("CANCELLED"), "cancel replay after close");
        f.closed = false;
        check(f.service.record(r, 1L, "new").created(), "new key same household/fee/period");
        check(f.rows.size() == 2 && f.auditCount == 2, "two contributions");
        String mandatoryKey = "12345678-1234-1234-1234-123456789abc";
        var mandatory = new PaymentTransaction();
        mandatory.setReceivable(new Receivable());
        f.rows.put(mandatoryKey, mandatory);
        expect("IDEMPOTENCY_KEY_CONFLICT", () -> f.service.record(r, 1L, mandatoryKey));
        var mandatoryService = new PaymentService(f.repo, null, f.audit, f.jdbc, f.manager);
        expect("IDEMPOTENCY_CONFLICT", () -> mandatoryService.recordPayment(
            new CreatePaymentRequest(2L, r.amount(), "CASH", null, "test", UUID_KEY), 1L));

        f.auditFails = true;
        int rollbacks = f.rollbacks;
        try {
            f.service.record(r, 1L, "audit-fail");
            throw new AssertionError("expected audit failure");
        } catch (IllegalStateException ex) {
            check(f.rollbacks == rollbacks + 1, "rollback callback on audit failure (fake transaction)");
        }
    }

    private static CreateVoluntaryContributionRequest request(String amount) { return parse(BASE.formatted(amount)); }
    private static CreateVoluntaryContributionRequest parse(String json) {
        JsonNode node = READER.readValue(json);
        return CreateVoluntaryContributionRequest.from(node);
    }
    private static void check(boolean yes, String name) {
        if (!yes) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }
    private static void expect(String code, Runnable call) {
        try {
            call.run();
            throw new AssertionError("expected " + code);
        } catch (ApiException ex) {
            check(code.equals(ex.getCode()), "expected " + code + ", got " + ex.getCode());
        }
    }

    private static class Fixture {
        Map<String,PaymentTransaction> rows = new HashMap<>();
        int auditCount, rollbacks;
        boolean closed, cancelled, auditFails;

        final PlatformTransactionManager manager = new PlatformTransactionManager() {
            public TransactionStatus getTransaction(TransactionDefinition definition) { return new SimpleTransactionStatus(); }
            public void commit(TransactionStatus status) {}
            public void rollback(TransactionStatus status) { rollbacks++; }
        };
        final PaymentTransactionRepository repo = (PaymentTransactionRepository) Proxy.newProxyInstance(
            PaymentTransactionRepository.class.getClassLoader(), new Class<?>[]{PaymentTransactionRepository.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "findByRequestId" -> Optional.ofNullable(rows.get((String) args[0]));
                case "saveAndFlush" -> {
                    PaymentTransaction p = (PaymentTransaction) args[0];
                    var field = PaymentTransaction.class.getDeclaredField("id");
                    field.setAccessible(true);
                    field.set(p, (long) rows.size()+1);
                    rows.put(p.getRequestId(), p);
                    yield p;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            });
        final JdbcTemplate jdbc = new JdbcTemplate() {
            @Override
            public List<Map<String,Object>> queryForList(String sql, Object... args) {
                if (sql.contains("from khoan_thu")) return List.of(Map.of("loai_khoan_thu", "TU_NGUYEN", "dang_hoat_dong", true));
                if (sql.contains("from ky_thu")) return List.of(Map.of("id_khoan_thu", 2L, "trang_thai", closed ? "DA_KET_THUC" : "DANG_THU"));
                return List.of(Map.of("trang_thai", "DANG_HOAT_DONG"));
            }
        };
        final AuditLogService audit = new AuditLogService(null, null) {
            @Override
            public AuditLog record(String action, String entityType, String id, String summary, Map<String,Object> details) {
                if (auditFails) throw new IllegalStateException("audit failed");
                auditCount++;
                return null;
            }
        };
        final VoluntaryContributionQueries queries = new VoluntaryContributionQueries(null) {
            @Override
            public Map<String,Object> detail(long id) { return Map.of("id", id, "status", cancelled ? "CANCELLED" : "VALID"); }
        };
        final VoluntaryContributionService service = new VoluntaryContributionService(repo, audit, jdbc, queries, manager);
    }
}
