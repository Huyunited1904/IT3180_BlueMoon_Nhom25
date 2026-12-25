package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreateVoluntaryContributionRequest;
import com.bluemoon.backend.entity.PaymentTransaction;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.PaymentTransactionRepository;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class VoluntaryContributionService {
    private final PaymentTransactionRepository payments;
    private final AuditLogService audit;
    private final JdbcTemplate jdbc;
    private final VoluntaryContributionQueries queries;
    private final TransactionTemplate tx;

    public VoluntaryContributionService(PaymentTransactionRepository payments, AuditLogService audit,
            JdbcTemplate jdbc, VoluntaryContributionQueries queries, PlatformTransactionManager manager) {
        this.payments = payments;
        this.audit = audit;
        this.jdbc = jdbc;
        this.queries = queries;
        tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record Result(Map<String,Object> response, boolean created) {}

    public static String normalizeKey(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_REQUIRED", "Thiếu khóa Idempotency-Key.");
        }
        if (!raw.matches("[A-Za-z0-9_-]{1,80}")) {
            throw ApiException.validation("Khóa yêu cầu chưa hợp lệ.",
                Map.of("Idempotency-Key", "Khóa dài 1–80 ký tự ASCII chữ, số, dấu - hoặc _."));
        }
        // POST bắt buộc chuẩn hóa UUID thành chữ thường. Dùng cùng quy ước với
        // khóa dạng UUID để không thể dùng một UUID viết hoa ở API tự nguyện.
        if (raw.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")) {
            return UUID.fromString(raw).toString();
        }
        return raw;
    }

    public Result record(CreateVoluntaryContributionRequest request, Long actorId, String rawKey) {
        if (actorId == null || actorId <= 0) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ.");
        }
        String key = normalizeKey(rawKey);
        try {
            return Objects.requireNonNull(tx.execute(status -> createOrReplay(request, actorId, key)));
        } catch (RuntimeException ex) {
            boolean duplicate = ex instanceof DataIntegrityViolationException && duplicateKey(ex);
            boolean contention = sqlError(ex, 1205) || sqlError(ex, 1213);
            if (!duplicate && !contention) throw ex;
            // Transaction bị lỗi đã thoát và rollback trước lần đọc này.
            return Objects.requireNonNull(tx.execute(status -> payments.findByRequestId(key)
                .map(existing -> replay(existing, request, actorId))
                .orElseThrow(() -> conflict("REQUEST_IN_PROGRESS",
                    "Chưa xác định được kết quả. Vui lòng thử lại cùng khóa và dữ liệu."))));
        }
    }

    private Result createOrReplay(CreateVoluntaryContributionRequest r, Long actorId, String key) {
        var existing = payments.findByRequestId(key);
        if (existing.isPresent()) return replay(existing.get(), r, actorId);

        // Lock bản ghi cha đến lúc commit để UPDATE trạng thái không xen vào.
        // Thứ tự lock cố định: khoản -> đợt -> hộ. FOR SHARE cho phép nhiều lần đóng đồng thời.
        var fee = one("select loai_khoan_thu, dang_hoat_dong from khoan_thu where id_khoan_thu=? for share",
            r.feeId(), "INVALID_FEE_REFERENCE", "Khoản thu không tồn tại.");
        var period = one("select id_khoan_thu,trang_thai from ky_thu where id_ky_thu=? for share",
            r.periodId(), "INVALID_PERIOD_REFERENCE", "Đợt không tồn tại.");
        var household = one("select trang_thai from ho_gia_dinh where id_ho=? for share",
            r.householdId(), "INVALID_HOUSEHOLD_REFERENCE", "Hộ không tồn tại.");

        // Khi chờ khóa cha, một request khác có thể đã commit, kể cả khi đợt vừa đóng.
        existing = payments.findByRequestId(key);
        if (existing.isPresent()) return replay(existing.get(), r, actorId);

        if (!"DANG_HOAT_DONG".equals(household.get("trang_thai"))) {
            throw conflict("HOUSEHOLD_INACTIVE", "Hộ không còn hoạt động.");
        }
        if (!"TU_NGUYEN".equals(fee.get("loai_khoan_thu"))) {
            throw ApiException.badRequest("FEE_NOT_VOLUNTARY", "Khoản thu không phải khoản tự nguyện.");
        }
        Object active = fee.get("dang_hoat_dong");
        if (!(Boolean.TRUE.equals(active) || active instanceof Number n && n.intValue() == 1)) {
            throw conflict("FEE_INACTIVE", "Khoản thu không còn hoạt động.");
        }
        if (((Number) period.get("id_khoan_thu")).longValue() != r.feeId()) {
            throw ApiException.badRequest("INVALID_PERIOD_REFERENCE", "Đợt không thuộc khoản thu đã chọn.");
        }
        if (!"DANG_THU".equals(period.get("trang_thai"))) {
            throw conflict("CONTRIBUTION_PERIOD_NOT_OPEN", "Đợt đóng góp không ở trạng thái OPEN.");
        }

        PaymentTransaction payment = new PaymentTransaction();
        payment.setTransactionCode("GD-TN-" + UUID.randomUUID().toString().replace("-", ""));
        payment.setReceivable(null);
        payment.setHouseholdId(r.householdId());
        payment.setFeeId(r.feeId());
        payment.setPeriodId(r.periodId());
        payment.setAmount(r.amount());
        payment.setPaymentMethod(dbMethod(r.paymentMethod()));
        payment.setReferenceCode(r.referenceCode());
        payment.setNote(r.note());
        payment.setRequestId(key);
        payment.setCollectedById(actorId);
        payment.setCollectedAt(LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).withNano(0));
        var saved = payments.saveAndFlush(payment);

        audit.record("PAYMENT_RECORD", "TRANSACTION", saved.getId().toString(),
            "Ghi nhận đóng góp tự nguyện: " + saved.getTransactionCode(),
            Map.of("feeType", "VOLUNTARY", "householdId", r.householdId(), "feeId", r.feeId(),
                   "periodId", r.periodId(), "amount", r.amount(), "paymentMethod", r.paymentMethod()));

        return new Result(queries.detail(saved.getId()), true);
    }

    private Result replay(PaymentTransaction p, CreateVoluntaryContributionRequest r, Long actorId) {
        boolean matches = p.getReceivable() == null
            && Objects.equals(p.getHouseholdId(), r.householdId())
            && Objects.equals(p.getFeeId(), r.feeId())
            && Objects.equals(p.getPeriodId(), r.periodId())
            && p.getAmount().compareTo(r.amount()) == 0
            && Objects.equals(p.getPaymentMethod(), dbMethod(r.paymentMethod()))
            && Objects.equals(p.getReferenceCode(), r.referenceCode())
            && Objects.equals(p.getNote(), r.note())
            && Objects.equals(p.getCollectedById(), actorId);
        if (!matches) throw conflict("IDEMPOTENCY_KEY_CONFLICT",
            "Khóa yêu cầu đã được sử dụng cho một thao tác khác. Vui lòng kiểm tra giao dịch.");
        // Detail còn kiểm tra loại khoản, lấy trạng thái hủy hiện thời.
        return new Result(queries.detail(p.getId()), false);
    }

    private Map<String,Object> one(String sql, long id, String code, String message) {
        var rows = jdbc.queryForList(sql, id);
        if (rows.isEmpty()) throw ApiException.badRequest(code, message);
        return rows.get(0);
    }

    private static String dbMethod(String method) {
        return switch (method) {
            case "CASH" -> "TIEN_MAT";
            case "BANK_TRANSFER" -> "CHUYEN_KHOAN";
            case "OTHER" -> "KHAC";
            default -> throw new IllegalArgumentException("Hình thức thu không hợp lệ.");
        };
    }

    private static ApiException conflict(String code, String message) {
        return ApiException.conflict(code, message, Map.of());
    }

    private static boolean duplicateKey(Throwable error) {
        for (Throwable e = error; e != null; e = e.getCause()) {
            if (e instanceof SQLException s && s.getErrorCode() == 1062
                    && s.getMessage() != null && s.getMessage().contains("uq_giao_dich_request")) return true;
        }
        return false;
    }

    private static boolean sqlError(Throwable error, int code) {
        for (Throwable e = error; e != null; e = e.getCause()) {
            if (e instanceof SQLException s && s.getErrorCode() == code) return true;
        }
        return false;
    }
}
