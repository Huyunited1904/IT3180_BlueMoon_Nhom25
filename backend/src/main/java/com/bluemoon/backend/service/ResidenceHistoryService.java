package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.ResidenceEventType;
import com.bluemoon.backend.dto.ResidenceHistoryListResponse;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ResidenceHistoryQueryRepository;
import com.bluemoon.backend.repository.ResidentRepository;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidenceHistoryService {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;
    private static final DateTimeFormatter STRICT_DATE_FORMAT =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final ResidenceHistoryQueryRepository residenceHistoryQueryRepository;

    public ResidenceHistoryService(
        ResidentRepository residentRepository,
        HouseholdRepository householdRepository,
        ResidenceHistoryQueryRepository residenceHistoryQueryRepository
    ) {
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.residenceHistoryQueryRepository = residenceHistoryQueryRepository;
    }

    @Transactional(readOnly = true)
    public ResidenceHistoryListResponse getByResident(
        Long residentId,
        String rawEventType,
        String rawFromDate,
        String rawToDate,
        Integer page,
        Integer size
    ) {
        if (residentId == null || residentId <= 0) {
            throw ApiException.validation(
                "ID cư dân không hợp lệ.",
                Map.of("residentId", "ID cư dân phải là số nguyên lớn hơn 0.")
            );
        }
        if (!residentRepository.existsById(residentId)) {
            throw ApiException.notFound("RESIDENT_NOT_FOUND", "Không tìm thấy hồ sơ cư dân.");
        }
        return queryHistory(residentId, null, rawEventType, rawFromDate, rawToDate, page, size);
    }

    @Transactional(readOnly = true)
    public ResidenceHistoryListResponse getByHousehold(
        Long householdId,
        String rawEventType,
        String rawFromDate,
        String rawToDate,
        Integer page,
        Integer size
    ) {
        if (householdId == null || householdId <= 0) {
            throw ApiException.validation(
                "ID hộ gia đình không hợp lệ.",
                Map.of("householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.")
            );
        }
        if (!householdRepository.existsById(householdId)) {
            throw ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình.");
        }
        return queryHistory(null, householdId, rawEventType, rawFromDate, rawToDate, page, size);
    }

    private ResidenceHistoryListResponse queryHistory(
        Long residentId,
        Long householdId,
        String rawEventType,
        String rawFromDate,
        String rawToDate,
        Integer page,
        Integer size
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        ResidenceEventType eventType = null;
        if (rawEventType != null && !rawEventType.isBlank()) {
            eventType = ResidenceEventType.fromApiValue(rawEventType).orElse(null);
            if (eventType == null) {
                fieldErrors.put(
                    "eventType",
                    "Loại biến động phải là MOVE_IN, MOVE_OUT, TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE."
                );
            }
        }

        LocalDate fromDate = parseQueryDate(rawFromDate, "fromDate", "Ngày bắt đầu khoảng tra cứu", fieldErrors);
        LocalDate toDate = parseQueryDate(rawToDate, "toDate", "Ngày kết thúc khoảng tra cứu", fieldErrors);

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            fieldErrors.put("toDate", "Ngày kết thúc khoảng tra cứu không được trước ngày bắt đầu.");
        }

        int effectivePage = page != null ? page : DEFAULT_PAGE;
        int effectiveSize = size != null ? size : DEFAULT_SIZE;

        if (effectivePage < 0) {
            fieldErrors.put("page", "Số trang phải lớn hơn hoặc bằng 0.");
        }
        if (effectiveSize < 1 || effectiveSize > MAX_SIZE) {
            fieldErrors.put("size", "Số bản ghi mỗi trang phải từ 1 đến 100.");
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.", fieldErrors);
        }

        return residenceHistoryQueryRepository.search(
            residentId,
            householdId,
            eventType,
            fromDate,
            toDate,
            effectivePage,
            effectiveSize
        );
    }

    private LocalDate parseQueryDate(
        String raw,
        String field,
        String label,
        Map<String, String> fieldErrors
    ) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim(), STRICT_DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            fieldErrors.put(field, label + " phải đúng định dạng YYYY-MM-DD.");
            return null;
        }
    }
}
