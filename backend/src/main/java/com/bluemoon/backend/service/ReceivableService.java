package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreateReceivableRequest;
import com.bluemoon.backend.dto.ReceivableResponse;
import com.bluemoon.backend.entity.Apartment;
import com.bluemoon.backend.entity.Fee;
import com.bluemoon.backend.entity.FeePeriod;
import com.bluemoon.backend.entity.Household;
import com.bluemoon.backend.entity.Receivable;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.FeePeriodRepository;
import com.bluemoon.backend.repository.FeeRepository;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ReceivableRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ReceivableService {

    private static final BigDecimal MAX_AMOUNT =
        new BigDecimal("9999999999999.99");

    private static final ZoneId VIETNAM_ZONE =
        ZoneId.of("Asia/Ho_Chi_Minh");

    private final HouseholdRepository householdRepository;
    private final FeeRepository feeRepository;
    private final FeePeriodRepository feePeriodRepository;
    private final ReceivableRepository receivableRepository;
    private final AuditLogService auditLogService;

    public ReceivableService(
        HouseholdRepository householdRepository,
        FeeRepository feeRepository,
        FeePeriodRepository feePeriodRepository,
        ReceivableRepository receivableRepository,
        AuditLogService auditLogService
    ) {
        this.householdRepository = householdRepository;
        this.feeRepository = feeRepository;
        this.feePeriodRepository = feePeriodRepository;
        this.receivableRepository = receivableRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ReceivableResponse createReceivable(
        CreateReceivableRequest request,
        Long actorId
    ) {
        // 1. Lấy và kiểm tra hộ gia đình.
        Household household = householdRepository
            .findById(request.householdId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "HOUSEHOLD_NOT_FOUND",
                "Không tìm thấy hộ gia đình."
            ));

        if (!"DANG_HOAT_DONG".equals(household.getStatus())) {
            throw notAllowed("Hộ gia đình đã ngừng hoạt động.");
        }

        // 2. Lấy và kiểm tra khoản thu.
        Fee fee = feeRepository
            .findById(request.feeId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "FEE_NOT_FOUND",
                "Không tìm thấy khoản thu."
            ));

        if (!fee.isActive()) {
            throw notAllowed("Khoản thu đã ngừng hoạt động.");
        }

        if (!"BAT_BUOC".equals(fee.getType())) {
            throw notAllowed(
                "Chỉ lập khoản phải thu cho khoản thu bắt buộc."
            );
        }

        // 3. Lấy và kiểm tra kỳ thu.
        FeePeriod period = feePeriodRepository
            .findById(request.periodId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "PERIOD_NOT_FOUND",
                "Không tìm thấy kỳ thu."
            ));

        if (!period.getFee().getId().equals(fee.getId())) {
            throw ApiException.validation(
                "Dữ liệu không hợp lệ.",
                Map.of(
                    "periodId",
                    "Kỳ thu không thuộc khoản thu đã chọn."
                )
            );
        }

        boolean allowedStatus =
            "CHUAN_BI".equals(period.getStatus())
                || "DANG_THU".equals(period.getStatus());

        if (!allowedStatus) {
            throw notAllowed(
                "Chỉ lập khoản phải thu khi kỳ đang chuẩn bị hoặc đang thu."
            );
        }

        BigDecimal unitPrice = period.getUnitPrice();

        if (unitPrice == null || unitPrice.signum() <= 0) {
            throw notAllowed("Đơn giá của kỳ thu phải lớn hơn 0.");
        }

        // 4. Kiểm tra trùng hộ + khoản thu + kỳ thu.
        boolean alreadyExists = receivableRepository
            .existsByHousehold_IdAndFee_IdAndPeriod_Id(
                household.getId(),
                fee.getId(),
                period.getId()
            );

        if (alreadyExists) {
            throw alreadyExists();
        }

        // 5. Lấy căn hộ và tính số tiền.
        Apartment apartment = household.getApartment();

        if (apartment == null) {
            throw notAllowed("Hộ gia đình chưa có căn hộ hợp lệ.");
        }

        BigDecimal areaApplied = null;
        BigDecimal amountDue;
        String calculationMethod;

        switch (fee.getCalculationMethod()) {
            case "THEO_DIEN_TICH" -> {
                areaApplied = apartment.getArea();

                if (areaApplied == null || areaApplied.signum() <= 0) {
                    throw notAllowed(
                        "Diện tích căn hộ phải lớn hơn 0."
                    );
                }

                amountDue = areaApplied
                    .multiply(unitPrice)
                    .setScale(2, RoundingMode.HALF_UP);

                calculationMethod = "AREA_BASED";
            }

            case "CO_DINH_MOI_HO" -> {
                amountDue = unitPrice
                    .setScale(2, RoundingMode.HALF_UP);

                calculationMethod = "FIXED_PER_HOUSEHOLD";
            }

            default -> throw notAllowed(
                "Cách tính của khoản thu không hợp lệ."
            );
        }

        if (amountDue.signum() <= 0
                || amountDue.compareTo(MAX_AMOUNT) > 0) {
            throw notAllowed(
                "Số tiền phải thu phải lớn hơn 0 và không vượt giới hạn lưu trữ."
            );
        }

        // 6. Tạo Entity và lưu các giá trị tại thời điểm lập.
        String note = request.note() == null
            ? null
            : request.note().strip();

        if (note != null && note.isEmpty()) {
            note = null;
        }

        Receivable receivable = new Receivable();

        receivable.setHousehold(household);
        receivable.setFee(fee);
        receivable.setPeriod(period);

        receivable.setAreaApplied(areaApplied);
        receivable.setUnitPriceApplied(unitPrice);
        receivable.setAmountDue(amountDue);
        receivable.setDueDate(period.getDueDate());

        receivable.setNote(note);
        receivable.setCreatedById(actorId);

        // Không gán paidAmount:
        // database mặc định bằng 0 và trigger quản lý cột này.

        // 7. Lưu database, xử lý trường hợp hai request cùng tạo.
        try {
            receivable = receivableRepository
                .saveAndFlush(receivable);
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicateReceivable(exception)) {
                throw alreadyExists();
            }

            throw exception;
        }

        // 8. Ghi audit trong cùng transaction.
        Map<String, Object> details = new LinkedHashMap<>();

        details.put("householdId", household.getId());
        details.put("feeId", fee.getId());
        details.put("periodId", period.getId());
        details.put("calculationMethod", calculationMethod);
        details.put("areaApplied", areaApplied);
        details.put("unitPriceApplied", unitPrice);
        details.put("amountDue", amountDue);
        details.put("dueDate", period.getDueDate().toString());

        auditLogService.record(
            "RECEIVABLE_CREATE",
            "RECEIVABLE",
            receivable.getId().toString(),
            "Lập khoản phải thu cho hộ " + household.getCode(),
            details
        );

        // 9. Tạo dữ liệu trả về.
        boolean overdue = LocalDate
            .now(VIETNAM_ZONE)
            .isAfter(receivable.getDueDate());

        return new ReceivableResponse(
            receivable.getId(),

            household.getId(),
            household.getCode(),
            apartment.getCode(),

            fee.getId(),
            fee.getName(),

            period.getId(),
            period.getName(),

            calculationMethod,

            areaApplied,
            unitPrice,

            amountDue,
            BigDecimal.ZERO,
            amountDue,

            receivable.getDueDate(),
            "UNPAID",
            overdue,

            "VND",
            note
        );
    }

    private ApiException notAllowed(String message) {
        return ApiException.conflict(
            "RECEIVABLE_NOT_ALLOWED",
            message,
            Map.of()
        );
    }

    private ApiException alreadyExists() {
        return ApiException.conflict(
            "RECEIVABLE_ALREADY_EXISTS",
            "Hộ đã có khoản phải thu cho khoản thu và kỳ thu này.",
            Map.of()
        );
    }

    private boolean isDuplicateReceivable(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof SQLException sqlException) {
                String message = sqlException.getMessage();

                if (sqlException.getErrorCode() == 1062
                        && message != null
                        && message.contains(
                            "uq_khoan_phai_thu_theo_ho_khoan_ky"
                        )) {
                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }
}