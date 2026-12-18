package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.FeePage;
import com.bluemoon.backend.dto.FeePeriodResponse;
import com.bluemoon.backend.dto.FeeResponse;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.FeePeriodRepository;
import com.bluemoon.backend.repository.FeeRepository;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FeeQueryService {
    private static final Map<String, String> TYPES = Map.of(
        "MANDATORY", "BAT_BUOC", "VOLUNTARY", "TU_NGUYEN");
    private static final Map<String, String> STATUSES = Map.of(
        "DRAFT", "CHUAN_BI", "OPEN", "DANG_THU", "CLOSED", "DA_KET_THUC");
    private static final Map<String, String> METHODS = Map.of(
        "AREA_BASED", "THEO_DIEN_TICH",
        "FIXED_PER_HOUSEHOLD", "CO_DINH_MOI_HO",
        "ACTUAL_AMOUNT", "THEO_SO_TIEN_THUC_TE");

    private final FeeRepository fees;
    private final FeePeriodRepository periods;

    public FeeQueryService(FeeRepository fees, FeePeriodRepository periods) {
        this.fees = fees;
        this.periods = periods;
    }

    public FeePage<FeeResponse> fees(String keyword, String type, String active,
                                     String page, String size) {
        if (active != null && !"true".equals(active) && !"false".equals(active)) {
            throw invalid("active", "Chỉ nhận true hoặc false.");
        }
        Boolean enabled = active == null ? null : Boolean.valueOf(active);
        return FeePage.from(fees.search(keyword(keyword), filter(TYPES, "type", type),
            enabled, pagination(page, size)).map(fee -> new FeeResponse(
                fee.getId(), fee.getCode(), fee.getName(), apiValue(TYPES, fee.getType()),
                apiValue(METHODS, fee.getCalculationMethod()), fee.isActive(), fee.getDescription())));
    }

    public FeePage<FeePeriodResponse> periods(String feeId, String keyword, String status,
                                              String page, String size) {
        long id = number("feeId", feeId, 1, Long.MAX_VALUE);
        String term = keyword(keyword);
        String state = filter(STATUSES, "status", status);
        PageRequest request = pagination(page, size);
        if (!fees.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "FEE_NOT_FOUND", "Khoản thu không tồn tại.");
        }
        return FeePage.from(periods.search(id, term, state, request).map(period ->
            new FeePeriodResponse(period.getId(), id, period.getCode(), period.getName(),
                period.getStartDate(), period.getEndDate(), period.getDueDate(),
                period.getUnitPrice(), period.getUnit(), apiValue(STATUSES, period.getStatus()))));
    }

    private static String keyword(String raw) {
        String term = raw == null ? "" : raw.strip();
        if (term.codePointCount(0, term.length()) > 120) {
            throw invalid("keyword", "Từ khóa tối đa 120 ký tự.");
        }
        return term;
    }

    private static PageRequest pagination(String page, String size) {
        int index = page == null ? 0 : (int) number("page", page, 0, Integer.MAX_VALUE);
        int limit = size == null ? 20 : (int) number("size", size, 1, 100);
        return PageRequest.of(index, limit);
    }

    private static long number(String field, String raw, long min, long max) {
        long value;
        try {
            value = Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            throw invalid(field, "Cần nhập số nguyên hợp lệ.");
        }
        if (value < min || value > max) {
            throw invalid(field, "Giá trị phải từ " + min + " đến " + max + ".");
        }
        return value;
    }

    private static String filter(Map<String, String> values, String field, String input) {
        if (input == null) {
            return null;
        }
        if (!values.containsKey(input)) {
            throw invalid(field, "Giá trị không hợp lệ.");
        }
        return values.get(input);
    }

    private static String apiValue(Map<String, String> values, String stored) {
        for (var entry : values.entrySet()) {
            if (entry.getValue().equals(stored)) {
                return entry.getKey();
            }
        }
        throw new IllegalStateException("Giá trị chưa có ánh xạ API.");
    }

    private static ApiException invalid(String field, String message) {
        return ApiException.validation("Tham số tra cứu chưa hợp lệ.", Map.of(field, message));
    }
}
