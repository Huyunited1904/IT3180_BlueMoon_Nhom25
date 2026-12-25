package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CancelPaymentRequest;
import com.bluemoon.backend.dto.PaymentCancellationResponse;
import com.bluemoon.backend.dto.PaymentTransactionResponse.ActorResponse;
import com.bluemoon.backend.dto.PaymentTransactionResponse.CancellationResponse;

import com.bluemoon.backend.entity.PaymentCancellation;
import com.bluemoon.backend.entity.PaymentTransaction;
import com.bluemoon.backend.entity.User;

import com.bluemoon.backend.exception.ApiException;

import com.bluemoon.backend.repository.PaymentCancellationRepository;
import com.bluemoon.backend.repository.PaymentTransactionRepository;
import com.bluemoon.backend.repository.ReceivableRepository;
import com.bluemoon.backend.repository.UserRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class PaymentCancellationService {

    private static final ZoneId VIETNAM_ZONE =
        ZoneId.of("Asia/Ho_Chi_Minh");

    private final PaymentTransactionRepository paymentRepository;
    private final PaymentCancellationRepository cancellationRepository;
    private final ReceivableRepository receivableRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public PaymentCancellationService(
        PaymentTransactionRepository paymentRepository,
        PaymentCancellationRepository cancellationRepository,
        ReceivableRepository receivableRepository,
        UserRepository userRepository,
        AuditLogService auditLogService
    ) {
        this.paymentRepository = paymentRepository;
        this.cancellationRepository = cancellationRepository;
        this.receivableRepository = receivableRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentCancellationResponse cancelPayment(
        Long transactionId,
        CancelPaymentRequest request,
        Long actorId
    ) {
        // 1. Kiểm tra dữ liệu đầu vào.
        if (transactionId == null || transactionId <= 0) {
            throw ApiException.validation(
                "Dữ liệu hủy giao dịch chưa hợp lệ.",
                Map.of(
                    "transactionId",
                    "ID giao dịch phải lớn hơn 0."
                )
            );
        }

        if (request == null || request.reason() == null) {
            throw invalidReason();
        }

        String reason = request.reason().strip();

        if (reason.isEmpty() || reason.length() > 500) {
            throw invalidReason();
        }

        if (actorId == null || actorId <= 0) {
            throw unauthenticated();
        }

        // 2. Tìm giao dịch để xác định khoản phải thu liên quan.
        PaymentTransaction initial = paymentRepository
            .findById(transactionId)
            .orElseThrow(this::transactionNotFound);

        /*
         * Chỉ đọc liên kết tại đây, chưa khóa giao dịch.
         * Liên kết khoản phải thu của giao dịch gốc không được sửa.
         */
        Long receivableId = initial.getReceivable() == null
            ? null
            : initial.getReceivable().getId();

        // 3. Nếu là thu bắt buộc, khóa khoản phải thu trước.
        if (receivableId != null) {
            receivableRepository
                .findByIdForUpdate(receivableId)
                .orElseThrow(() -> new IllegalStateException(
                    "Không tìm thấy khoản phải thu của giao dịch."
                ));
        }

        // 4. Khóa giao dịch sau khoản phải thu.
        PaymentTransaction payment = paymentRepository
            .findByIdForUpdate(transactionId)
            .orElseThrow(this::transactionNotFound);

        // 5. Sau khi giữ khóa, kiểm tra giao dịch đã hủy chưa.
        if (cancellationRepository
                .existsByTransaction_Id(transactionId)) {
            throw alreadyCancelled();
        }

        LocalDateTime cancelledAt =
            LocalDateTime.now(VIETNAM_ZONE).withNano(0);

        if (cancelledAt.isBefore(payment.getCollectedAt())) {
            throw ApiException.conflict(
                "CANCELLATION_NOT_ALLOWED",
                "Thời điểm hủy không được trước thời điểm thu.",
                Map.of()
            );
        }

        User actor = userRepository.findById(actorId)
            .orElseThrow(this::unauthenticated);

        // 6. Tạo bản ghi hủy.
        PaymentCancellation cancellation =
            new PaymentCancellation();

        cancellation.setTransaction(payment);
        cancellation.setCancelledById(actorId);
        cancellation.setCancelledAt(cancelledAt);
        cancellation.setReason(reason);

        /*
         * Trigger tự trừ số đã thu nếu có khoản phải thu.
         * Không sửa số tiền giao dịch gốc.
         * Không tự trừ bộ đếm bằng Java.
         */
        try {
            cancellationRepository.saveAndFlush(cancellation);
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicateCancellation(exception)) {
                throw alreadyCancelled();
            }

            throw exception;
        }

        // 7. Ghi audit trong cùng transaction.
        Map<String, Object> details = new LinkedHashMap<>();

        details.put("transactionId", payment.getId());
        details.put(
            "transactionCode",
            payment.getTransactionCode()
        );
        details.put("receivableId", receivableId);
        details.put("householdId", payment.getHouseholdId());
        details.put("feeId", payment.getFeeId());
        details.put("periodId", payment.getPeriodId());
        details.put("amount", payment.getAmount());
        details.put("beforeStatus", "VALID");
        details.put("afterStatus", "CANCELLED");
        details.put("cancelledAt", cancelledAt.toString());
        details.put("reason", reason);

        auditLogService.record(
            "PAYMENT_CANCEL",
            "TRANSACTION",
            payment.getId().toString(),
            "Hủy giao dịch: " + payment.getTransactionCode(),
            reason,
            details
        );

        // 8. Tạo response.
        ActorResponse cancelledBy = new ActorResponse(
            actor.getId(),
            actor.getUsername(),
            actor.getFullName()
        );

        CancellationResponse cancellationResponse =
            new CancellationResponse(
                cancelledAt
                    .atZone(VIETNAM_ZONE)
                    .toOffsetDateTime(),
                cancelledBy,
                reason
            );

        return new PaymentCancellationResponse(
            payment.getId(),
            payment.getTransactionCode(),
            "CANCELLED",
            cancellationResponse
        );
    }

    private ApiException invalidReason() {
        return ApiException.validation(
            "Dữ liệu hủy giao dịch chưa hợp lệ.",
            Map.of(
                "reason",
                "Lý do hủy phải có từ 1 đến 500 ký tự sau khi loại bỏ khoảng trắng đầu/cuối."
            )
        );
    }

    private ApiException transactionNotFound() {
        return new ApiException(
            HttpStatus.NOT_FOUND,
            "TRANSACTION_NOT_FOUND",
            "Không tìm thấy giao dịch thu tiền."
        );
    }

    private ApiException alreadyCancelled() {
        return ApiException.conflict(
            "TRANSACTION_ALREADY_CANCELLED",
            "Giao dịch đã được hủy.",
            Map.of()
        );
    }

    private ApiException unauthenticated() {
        return new ApiException(
            HttpStatus.UNAUTHORIZED,
            "UNAUTHENTICATED",
            "Phiên đăng nhập không hợp lệ."
        );
    }

    private boolean isDuplicateCancellation(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof SQLException sqlException) {
                String message = sqlException.getMessage();

                if (sqlException.getErrorCode() == 1062
                        && message != null
                        && message.contains(
                            "uq_huy_moi_giao_dich_mot_lan"
                        )) {
                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }
}