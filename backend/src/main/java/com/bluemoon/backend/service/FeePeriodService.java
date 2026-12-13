package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreateFeePeriodRequest;
import com.bluemoon.backend.dto.FeePeriodResponse;
import com.bluemoon.backend.entity.Fee;
import com.bluemoon.backend.entity.FeePeriod;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.FeePeriodRepository;
import com.bluemoon.backend.repository.FeeRepository;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeePeriodService {

    private final FeeRepository feeRepository;
    private final FeePeriodRepository feePeriodRepository;
    private final AuditLogService auditLogService;

    public FeePeriodService(
        FeeRepository feeRepository,
        FeePeriodRepository feePeriodRepository,
        AuditLogService auditLogService
    ) {
        this.feeRepository = feeRepository;
        this.feePeriodRepository = feePeriodRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public FeePeriodResponse createPeriod(
        Long feeId,
        CreateFeePeriodRequest request
    ) {
        // 1. Kiểm tra khoản thu cha.
        if (feeId == null || feeId <= 0) {
            throw ApiException.validation(
                "Vui lòng kiểm tra khoản thu.",
                Map.of("feeId", "ID khoản thu phải là số nguyên dương.")
            );
        }

        Fee fee = feeRepository.findById(feeId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "FEE_NOT_FOUND",
                "Khoản thu không tồn tại."
            ));

        if (!fee.isActive()) {
            throw ApiException.conflict(
                "FEE_INACTIVE",
                "Khoản thu đã ngừng hoạt động.",
                Map.of()
            );
        }

        // 2. Chuẩn hóa dữ liệu.
        String code = trim(request.code());
        String name = trim(request.name());
        String unit = trim(request.unit());

        if (unit.isEmpty()) {
            unit = null;
        }

        String status = request.status() == null
            ? "DRAFT"
            : request.status();

        BigDecimal unitPrice = request.unitPrice();

        // 3. Kiểm tra dữ liệu.
        Map<String, String> errors = new LinkedHashMap<>();

        if (code.isEmpty() || code.length() > 30) {
            errors.put("code", "Mã kỳ phải có từ 1 đến 30 ký tự.");
        }

        if (name.isEmpty() || name.length() > 120) {
            errors.put("name", "Tên kỳ phải có từ 1 đến 120 ký tự.");
        }

        if (request.startDate() == null) {
            errors.put("startDate", "Ngày bắt đầu không được để trống.");
        }

        if (request.endDate() == null) {
            errors.put("endDate", "Ngày kết thúc không được để trống.");
        } else if (request.startDate() != null
            && request.endDate().isBefore(request.startDate())) {

            errors.put(
                "endDate",
                "Ngày kết thúc không được trước ngày bắt đầu."
            );
        }

        if (request.dueDate() == null) {
            errors.put("dueDate", "Hạn đóng không được để trống.");
        } else if (request.startDate() != null
            && request.dueDate().isBefore(request.startDate())) {

            errors.put(
                "dueDate",
                "Hạn đóng không được trước ngày bắt đầu."
            );
        }

        if (unit != null && unit.length() > 30) {
            errors.put("unit", "Đơn vị tính không được vượt quá 30 ký tự.");
        }

        if (!"DRAFT".equals(status) && !"OPEN".equals(status)) {
            errors.put(
                "status",
                "Khi tạo kỳ, trạng thái phải là DRAFT hoặc OPEN."
            );
        }

        // Entity Fee lưu loại khoản thu theo giá trị database.
        if ("BAT_BUOC".equals(fee.getType())) {
            if (unitPrice == null || unitPrice.signum() <= 0) {
                errors.put(
                    "unitPrice",
                    "Kỳ thu bắt buộc phải có đơn giá lớn hơn 0."
                );
            }
        } else if ("TU_NGUYEN".equals(fee.getType())) {
            if (unitPrice != null) {
                errors.put(
                    "unitPrice",
                    "Đợt tự nguyện phải để đơn giá là null."
                );
            }

            if (unit != null) {
                errors.put(
                    "unit",
                    "Đợt tự nguyện phải để đơn vị tính là null."
                );
            }
        } else {
            throw new IllegalStateException(
                "Loại khoản thu trong database không hợp lệ."
            );
        }

        if (unitPrice != null) {
            if (unitPrice.compareTo(
                new BigDecimal("9999999999999.99")
            ) > 0 || unitPrice.scale() > 2) {

                errors.put(
                    "unitPrice",
                    "Đơn giá tối đa 13 chữ số phần nguyên và 2 chữ số thập phân."
                );
            }
        }

        if (!errors.isEmpty()) {
            throw ApiException.validation(
                "Vui lòng kiểm tra thông tin kỳ thu.",
                errors
            );
        }

        // 4. Kiểm tra mã kỳ trong cùng khoản thu.
        if (feePeriodRepository.existsByFee_IdAndCode(feeId, code)) {
            throw duplicateCode();
        }

        // 5. Tạo Entity và lưu.
        FeePeriod period = new FeePeriod();
        period.setFee(fee);
        period.setCode(code);
        period.setName(name);
        period.setStartDate(request.startDate());
        period.setEndDate(request.endDate());
        period.setDueDate(request.dueDate());
        period.setUnitPrice(unitPrice);
        period.setUnit(unit);
        period.setStatus(
            "OPEN".equals(status) ? "DANG_THU" : "CHUAN_BI"
        );

        FeePeriod saved;

        try {
            saved = feePeriodRepository.saveAndFlush(period);
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateCode(ex)) {
                throw duplicateCode();
            }
            throw ex;
        }

        // 6. Ghi audit trong cùng transaction.
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("feeId", feeId);
        details.put("code", saved.getCode());
        details.put("name", saved.getName());
        details.put("startDate", saved.getStartDate().toString());
        details.put("endDate", saved.getEndDate().toString());
        details.put("dueDate", saved.getDueDate().toString());
        details.put("unitPrice", saved.getUnitPrice());
        details.put("unit", saved.getUnit());
        details.put("status", status);

        auditLogService.record(
            "FEE_PERIOD_CREATE",
            "FEE_PERIOD",
            String.valueOf(saved.getId()),
            "Tạo kỳ thu: " + saved.getCode()
                + " cho khoản thu " + fee.getCode(),
            details
        );

        // 7. Trả kết quả theo hợp đồng API.
        return new FeePeriodResponse(
            saved.getId(),
            feeId,
            saved.getCode(),
            saved.getName(),
            saved.getStartDate(),
            saved.getEndDate(),
            saved.getDueDate(),
            saved.getUnitPrice(),
            saved.getUnit(),
            status
        );
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private ApiException duplicateCode() {
        return ApiException.conflict(
            "PERIOD_CODE_ALREADY_EXISTS",
            "Mã kỳ đã tồn tại trong khoản thu này.",
            Map.of("code", "Vui lòng sử dụng mã kỳ khác.")
        );
    }

    private boolean isDuplicateCode(Throwable error) {
        Throwable current = error;

        while (current != null) {
            if (current instanceof SQLException sqlException
                && sqlException.getErrorCode() == 1062
                && sqlException.getMessage() != null
                && sqlException.getMessage().contains("uq_ky_thu_ma")) {

                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}