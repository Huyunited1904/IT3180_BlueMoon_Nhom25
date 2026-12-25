package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreatePaymentRequest;
import com.bluemoon.backend.dto.PaymentTransactionResponse;
import com.bluemoon.backend.entity.PaymentTransaction;
import com.bluemoon.backend.entity.Receivable;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.PaymentTransactionRepository;
import com.bluemoon.backend.repository.ReceivableRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class PaymentService {

    private static final ZoneId VIETNAM_ZONE =
        ZoneId.of("Asia/Ho_Chi_Minh");

    private final PaymentTransactionRepository paymentRepository;
    private final ReceivableRepository receivableRepository;
    private final AuditLogService auditLogService;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public PaymentService(
        PaymentTransactionRepository paymentRepository,
        ReceivableRepository receivableRepository,
        AuditLogService auditLogService,
        JdbcTemplate jdbcTemplate,
        PlatformTransactionManager transactionManager
    ) {
        this.paymentRepository = paymentRepository;
        this.receivableRepository = receivableRepository;
        this.auditLogService = auditLogService;
        this.jdbcTemplate = jdbcTemplate;

        this.transactionTemplate =
            new TransactionTemplate(transactionManager);

        this.transactionTemplate.setIsolationLevel(
            TransactionDefinition.ISOLATION_READ_COMMITTED
        );

        this.transactionTemplate.setPropagationBehavior(
            TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
    }

    /*
     * created = true  -> Controller trả 201.
     * created = false -> Controller trả 200 vì là request gửi lại.
     */
    public record PaymentResult(
        PaymentTransactionResponse response,
        boolean created
    ) {
    }

    public PaymentResult recordPayment(
        CreatePaymentRequest request,
        Long actorId
    ) {
        if (actorId == null || actorId <= 0) {
            throw new ApiException(
                HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED",
                "Phiên đăng nhập không hợp lệ."
            );
        }

        String requestId = normalizeRequestId(request.requestId());
        String referenceCode = normalizeText(request.referenceCode());
        String note = normalizeText(request.note());
        String databaseMethod = toDatabaseMethod(
            request.paymentMethod()
        );

        try {
            return Objects.requireNonNull(
                transactionTemplate.execute(status ->
                    createOrReplay(
                        request,
                        actorId,
                        requestId,
                        databaseMethod,
                        referenceCode,
                        note
                    )
                )
            );
        } catch (DataIntegrityViolationException exception) {
            if (!isDuplicateRequestId(exception)) {
                throw exception;
            }

            /*
             * Transaction trước đã rollback.
             * Đọc giao dịch của request thắng trong transaction mới.
             */
            return Objects.requireNonNull(
                transactionTemplate.execute(status -> {
                    PaymentTransaction existing = paymentRepository
                        .findByRequestId(requestId)
                        .orElseThrow(() -> exception);

                    return replay(
                        existing,
                        request,
                        actorId,
                        databaseMethod,
                        referenceCode,
                        note
                    );
                })
            );
        }
    }

    private PaymentResult createOrReplay(
        CreatePaymentRequest request,
        Long actorId,
        String requestId,
        String databaseMethod,
        String referenceCode,
        String note
    ) {
        // 1. Kiểm tra khóa trước khi kiểm tra số dư hiện tại.
        PaymentTransaction existing = paymentRepository
            .findByRequestId(requestId)
            .orElse(null);

        if (existing != null) {
            return replay(
                existing,
                request,
                actorId,
                databaseMethod,
                referenceCode,
                note
            );
        }

        // 2. Lấy và khóa khoản phải thu.
        Receivable receivable = receivableRepository
            .findByIdForUpdate(request.receivableId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "RECEIVABLE_NOT_FOUND",
                "Không tìm thấy khoản phải thu."
            ));

        /*
         * Request khác có thể đã lưu trong lúc mình chờ khóa.
         * READ_COMMITTED giúp lần đọc này thấy dữ liệu đã commit.
         */
        existing = paymentRepository
            .findByRequestId(requestId)
            .orElse(null);

        if (existing != null) {
            return replay(
                existing,
                request,
                actorId,
                databaseMethod,
                referenceCode,
                note
            );
        }

        // 3. Kiểm tra khoản thu bắt buộc.
        if (!"BAT_BUOC".equals(receivable.getFee().getType())) {
            throw conflict(
                "PAYMENT_NOT_ALLOWED",
                "Chỉ ghi thu bắt buộc cho khoản phải thu bắt buộc."
            );
        }

        BigDecimal remaining = receivable.getAmountDue()
            .subtract(receivable.getPaidAmount());

        if (remaining.signum() <= 0) {
            throw conflict(
                "PAYMENT_NOT_ALLOWED",
                "Khoản phải thu đã được đóng đủ."
            );
        }

        if (request.amount().compareTo(remaining) > 0) {
            throw conflict(
                "PAYMENT_EXCEEDS_REMAINING",
                "Số tiền thu vượt quá số tiền còn thiếu."
            );
        }

        // 4. Tạo giao dịch mới.
        PaymentTransaction payment = new PaymentTransaction();

        payment.setTransactionCode(
            "GD-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
        );

        payment.setReceivable(receivable);

        payment.setHouseholdId(
            receivable.getHousehold().getId()
        );
        payment.setFeeId(receivable.getFee().getId());
        payment.setPeriodId(receivable.getPeriod().getId());

        payment.setAmount(request.amount());
        payment.setPaymentMethod(databaseMethod);
        payment.setReferenceCode(referenceCode);
        payment.setNote(note);
        payment.setRequestId(requestId);

        payment.setCollectedById(actorId);
        payment.setCollectedAt(
            LocalDateTime.now(VIETNAM_ZONE).withNano(0)
        );

        /*
         * Trigger tự cập nhật số đã thu.
         * Không gọi receivable.setPaidAmount().
         */
        PaymentTransaction saved =
            paymentRepository.saveAndFlush(payment);

        // 5. Ghi audit trong cùng transaction.
        Map<String, Object> details = new LinkedHashMap<>();

        details.put("receivableId", receivable.getId());
        details.put("householdId", saved.getHouseholdId());
        details.put("feeId", saved.getFeeId());
        details.put("periodId", saved.getPeriodId());
        details.put("amount", saved.getAmount());
        details.put("paymentMethod", request.paymentMethod());

        auditLogService.record(
            "PAYMENT_RECORD",
            "TRANSACTION",
            saved.getId().toString(),
            "Ghi nhận thu tiền: " + saved.getTransactionCode(),
            details
        );

        // Đọc response từ DB để khớp cả dữ liệu người thu.
        return new PaymentResult(
            loadResponse(saved.getId()),
            true
        );
    }

    private PaymentResult replay(
        PaymentTransaction existing,
        CreatePaymentRequest request,
        Long actorId,
        String databaseMethod,
        String referenceCode,
        String note
    ) {
        Long existingReceivableId =
            existing.getReceivable() == null
                ? null
                : existing.getReceivable().getId();

        boolean matches =
            existingReceivableId != null
            && Objects.equals(
                existingReceivableId,
                request.receivableId()
            )
            && existing.getAmount().compareTo(request.amount()) == 0
            && Objects.equals(
                existing.getPaymentMethod(),
                databaseMethod
            )
            && Objects.equals(
                existing.getReferenceCode(),
                referenceCode
            )
            && Objects.equals(existing.getNote(), note)
            && Objects.equals(existing.getCollectedById(), actorId);

        if (!matches) {
            throw conflict(
                "IDEMPOTENCY_CONFLICT",
                "Khóa yêu cầu đã được sử dụng với dữ liệu hoặc người thu khác."
            );
        }

        /*
         * Không tạo giao dịch và không ghi audit lần nữa.
         * Nếu đã hủy, loadResponse sẽ trả CANCELLED.
         */
        return new PaymentResult(
            loadResponse(existing.getId()),
            false
        );
    }

    private PaymentTransactionResponse loadResponse(Long id) {
        String sql = """
            SELECT
                g.id_giao_dich,
                g.ma_giao_dich,
                g.id_khoan_phai_thu,
                g.id_ho,
                h.ma_ho,
                a.ma_can_ho,
                g.id_khoan_thu,
                f.ten_khoan_thu,
                g.id_ky_thu,
                p.ten_ky_thu,
                g.so_tien,
                g.hinh_thuc_thu,
                g.ma_tham_chieu,
                g.ghi_chu,
                g.ngay_thu,
                u.id AS collector_id,
                u.username AS collector_username,
                u.full_name AS collector_full_name,
                c.id_giao_dich AS cancelled_transaction_id,
                c.thoi_diem_huy,
                c.ly_do_huy,
                v.id AS canceller_id,
                v.username AS canceller_username,
                v.full_name AS canceller_full_name
            FROM giao_dich_thu g
            JOIN ho_gia_dinh h ON h.id_ho = g.id_ho
            JOIN can_ho a ON a.id_can_ho = h.id_can_ho
            JOIN khoan_thu f
                ON f.id_khoan_thu = g.id_khoan_thu
            JOIN ky_thu p ON p.id_ky_thu = g.id_ky_thu
            JOIN users u ON u.id = g.nguoi_thu_id
            LEFT JOIN huy_giao_dich c
                ON c.id_giao_dich = g.id_giao_dich
            LEFT JOIN users v ON v.id = c.nguoi_huy_id
            WHERE g.id_giao_dich = ?
            """;

        return jdbcTemplate.queryForObject(
            sql,
            (rs, rowNum) -> mapResponse(rs),
            id
        );
    }

    private PaymentTransactionResponse mapResponse(
        ResultSet rs
    ) throws SQLException {
        boolean cancelled =
            rs.getObject("cancelled_transaction_id") != null;

        PaymentTransactionResponse.ActorResponse collector =
            new PaymentTransactionResponse.ActorResponse(
                rs.getLong("collector_id"),
                rs.getString("collector_username"),
                rs.getString("collector_full_name")
            );

        PaymentTransactionResponse.CancellationResponse cancellation =
            null;

        if (cancelled) {
            var canceller =
                new PaymentTransactionResponse.ActorResponse(
                    rs.getLong("canceller_id"),
                    rs.getString("canceller_username"),
                    rs.getString("canceller_full_name")
                );

            cancellation =
                new PaymentTransactionResponse.CancellationResponse(
                    rs.getTimestamp("thoi_diem_huy")
                        .toLocalDateTime()
                        .atZone(VIETNAM_ZONE)
                        .toOffsetDateTime(),
                    canceller,
                    rs.getString("ly_do_huy")
                );
        }

        return new PaymentTransactionResponse(
            rs.getLong("id_giao_dich"),
            rs.getString("ma_giao_dich"),
            rs.getLong("id_khoan_phai_thu"),

            rs.getLong("id_ho"),
            rs.getString("ma_ho"),
            rs.getString("ma_can_ho"),

            rs.getLong("id_khoan_thu"),
            rs.getString("ten_khoan_thu"),
            "MANDATORY",

            rs.getLong("id_ky_thu"),
            rs.getString("ten_ky_thu"),

            rs.getBigDecimal("so_tien"),
            "VND",

            toApiMethod(rs.getString("hinh_thuc_thu")),
            rs.getString("ma_tham_chieu"),
            rs.getString("ghi_chu"),

            rs.getTimestamp("ngay_thu")
                .toLocalDateTime()
                .atZone(VIETNAM_ZONE)
                .toOffsetDateTime(),

            collector,
            cancelled ? "CANCELLED" : "VALID",
            cancellation
        );
    }

    private String normalizeRequestId(String raw) {
        try {
            return UUID.fromString(raw).toString();
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw ApiException.validation(
                "Dữ liệu ghi thu chưa hợp lệ.",
                Map.of(
                    "requestId",
                    "Khóa yêu cầu ghi thu phải đúng định dạng UUID."
                )
            );
        }
    }

    private String normalizeText(String raw) {
        if (raw == null) {
            return null;
        }

        String value = raw.strip();
        return value.isEmpty() ? null : value;
    }

    private String toDatabaseMethod(String method) {
        if (method == null) {
            throw invalidPaymentMethod();
        }

        return switch (method) {
            case "CASH" -> "TIEN_MAT";
            case "BANK_TRANSFER" -> "CHUYEN_KHOAN";
            case "OTHER" -> "KHAC";
            default -> throw invalidPaymentMethod();
        };
    }

    private String toApiMethod(String method) {
        return switch (method) {
            case "TIEN_MAT" -> "CASH";
            case "CHUYEN_KHOAN" -> "BANK_TRANSFER";
            case "KHAC" -> "OTHER";
            default -> throw new IllegalStateException(
                "Hình thức thanh toán trong database không hợp lệ."
            );
        };
    }

    private ApiException invalidPaymentMethod() {
        return ApiException.validation(
            "Dữ liệu ghi thu chưa hợp lệ.",
            Map.of(
                "paymentMethod",
                "Hình thức thanh toán không hợp lệ."
            )
        );
    }

    private ApiException conflict(String code, String message) {
        return ApiException.conflict(code, message, Map.of());
    }

    private boolean isDuplicateRequestId(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof SQLException sqlException) {
                String message = sqlException.getMessage();

                if (sqlException.getErrorCode() == 1062
                        && message != null
                        && message.contains(
                            "uq_giao_dich_request"
                        )) {
                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }
}