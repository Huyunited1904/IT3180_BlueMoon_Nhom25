package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreateFeeRequest;
import com.bluemoon.backend.dto.FeeResponse;
import com.bluemoon.backend.entity.Fee;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.FeeRepository;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeeService {

    private final FeeRepository feeRepository;
    private final AuditLogService auditLogService;

    public FeeService(
        FeeRepository feeRepository,
        AuditLogService auditLogService
    ) {
        this.feeRepository = feeRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public FeeResponse createFee(CreateFeeRequest request) {

        // 1. Chuẩn hóa dữ liệu.
        String code = trim(request.code());
        String name = trim(request.name());
        String type = request.type();
        String calculationMethod = request.calculationMethod();
        String description = trim(request.description());

        if (description.isEmpty()) {
            description = null;
        }

        // 2. Kiểm tra dữ liệu và quy tắc loại khoản thu.
        Map<String, String> errors = new LinkedHashMap<>();

        if (code.isEmpty() || code.length() > 30) {
            errors.put("code", "Mã khoản thu phải có từ 1 đến 30 ký tự.");
        }

        if (name.isEmpty() || name.length() > 120) {
            errors.put("name", "Tên khoản thu phải có từ 1 đến 120 ký tự.");
        }

        if (description != null && description.length() > 255) {
            errors.put("description", "Mô tả không được vượt quá 255 ký tự.");
        }

        if ("MANDATORY".equals(type)) {
            if (!"AREA_BASED".equals(calculationMethod)
                && !"FIXED_PER_HOUSEHOLD".equals(calculationMethod)) {

                errors.put(
                    "calculationMethod",
                    "Khoản bắt buộc phải tính theo diện tích hoặc cố định theo hộ."
                );
            }
        } else if ("VOLUNTARY".equals(type)) {
            if (!"ACTUAL_AMOUNT".equals(calculationMethod)) {
                errors.put(
                    "calculationMethod",
                    "Khoản tự nguyện phải sử dụng cách tính ACTUAL_AMOUNT."
                );
            }
        } else {
            errors.put(
                "type",
                "Loại khoản thu phải là MANDATORY hoặc VOLUNTARY."
            );
        }

        if (!errors.isEmpty()) {
            throw ApiException.validation(
                "Vui lòng kiểm tra thông tin khoản thu.",
                errors
            );
        }

        // 3. Kiểm tra mã đã tồn tại.
        if (feeRepository.existsByCode(code)) {
            throw duplicateCode();
        }

        // 4. Tạo Entity và chuyển giá trị API sang giá trị database.
        Fee fee = new Fee();
        fee.setCode(code);
        fee.setName(name);
        fee.setDescription(description);
        fee.setActive(true);

        fee.setType(
            "MANDATORY".equals(type) ? "BAT_BUOC" : "TU_NGUYEN"
        );

        fee.setCalculationMethod(switch (calculationMethod) {
            case "AREA_BASED" -> "THEO_DIEN_TICH";
            case "FIXED_PER_HOUSEHOLD" -> "CO_DINH_MOI_HO";
            case "ACTUAL_AMOUNT" -> "THEO_SO_TIEN_THUC_TE";
            default -> throw new IllegalStateException("Cách tính chưa được kiểm tra.");
        });

        // 5. Lưu và phát hiện lỗi ràng buộc ngay tại đây.
        Fee saved;

        try {
            saved = feeRepository.saveAndFlush(fee);
        } catch (DataIntegrityViolationException ex) {
            // Chỉ chuyển đúng lỗi UNIQUE mã khoản thu thành lỗi trùng mã.
            if (isDuplicateCode(ex)) {
                throw duplicateCode();
            }
            throw ex;
        }

        // 6. Ghi audit trong cùng transaction.
        auditLogService.record(
            "FEE_CREATE",
            "FEE",
            String.valueOf(saved.getId()),
            "Tạo khoản thu: " + saved.getCode(),
            Map.of(
                "code", saved.getCode(),
                "name", saved.getName(),
                "type", type,
                "calculationMethod", calculationMethod
            )
        );

        // 7. Trả DTO dùng giá trị tiếng Anh theo hợp đồng API.
        return new FeeResponse(
            saved.getId(),
            saved.getCode(),
            saved.getName(),
            type,
            calculationMethod,
            saved.isActive(),
            saved.getDescription()
        );
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private ApiException duplicateCode() {
        return ApiException.conflict(
            "FEE_CODE_ALREADY_EXISTS",
            "Mã khoản thu đã tồn tại. Vui lòng sử dụng mã khác.",
            Map.of("code", "Mã khoản thu đã được sử dụng.")
        );
    }

    private boolean isDuplicateCode(Throwable error) {
        Throwable current = error;

        while (current != null) {
            if (current instanceof java.sql.SQLException sqlException
                && sqlException.getErrorCode() == 1062
                && sqlException.getMessage() != null
                && sqlException.getMessage().contains("uq_khoan_thu_ma")) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}