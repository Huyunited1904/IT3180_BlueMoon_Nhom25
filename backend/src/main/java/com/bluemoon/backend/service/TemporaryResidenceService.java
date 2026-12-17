package com.bluemoon.backend.service;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.TemporaryResidenceListResponse;
import com.bluemoon.backend.dto.TemporaryResidenceResponse;
import com.bluemoon.backend.dto.TemporaryResidenceView;
import com.bluemoon.backend.entity.Apartment;
import com.bluemoon.backend.entity.Household;
import com.bluemoon.backend.entity.Resident;
import com.bluemoon.backend.entity.TemporaryRecordType;
import com.bluemoon.backend.entity.TemporaryResidence;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.ApartmentRepository;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ResidenceHistoryRepository;
import com.bluemoon.backend.repository.ResidentRepository;
import com.bluemoon.backend.repository.TemporaryResidenceRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TemporaryResidenceService {

    private static final DateTimeFormatter STRICT_DATE_FORMAT =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_TEXT_LENGTH = 255;
    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;
    private static final long NO_EXCLUDE_ID = 0L;

    private static final Set<String> CREATE_ALLOWED_FIELDS = Set.of(
        "residentId",
        "householdId",
        "recordType",
        "startDate",
        "endDate",
        "locationAddress",
        "reason"
    );

    private static final Set<String> UPDATE_ALLOWED_FIELDS = Set.of(
        "endDate",
        "locationAddress",
        "reason",
        "version"
    );

    private final TemporaryResidenceRepository temporaryResidenceRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidenceHistoryRepository residenceHistoryRepository;
    private final AuditLogService auditLogService;

    @PersistenceContext
    private EntityManager entityManager;

    public TemporaryResidenceService(
        TemporaryResidenceRepository temporaryResidenceRepository,
        ResidentRepository residentRepository,
        HouseholdRepository householdRepository,
        ApartmentRepository apartmentRepository,
        ResidenceHistoryRepository residenceHistoryRepository,
        AuditLogService auditLogService
    ) {
        this.temporaryResidenceRepository = temporaryResidenceRepository;
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.apartmentRepository = apartmentRepository;
        this.residenceHistoryRepository = residenceHistoryRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TemporaryResidenceResponse create(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Dữ liệu đăng ký tạm trú/tạm vắng không được để trống.", Map.of());
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if (!CREATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường này không được phép gửi khi tạo đăng ký.");
            }
        }

        Long residentId = parseRequiredPositiveLong(
            rawBody, "residentId", "ID cư dân là bắt buộc và phải là số nguyên lớn hơn 0.", fieldErrors
        );
        Long householdId = parseRequiredPositiveLong(
            rawBody, "householdId", "ID hộ gia đình là bắt buộc và phải là số nguyên lớn hơn 0.", fieldErrors
        );
        TemporaryRecordType recordType = parseRequiredRecordType(rawBody, fieldErrors);
        LocalDate startDate = parseRequiredDate(rawBody, "startDate", "Ngày bắt đầu", fieldErrors);
        LocalDate endDate = parseOptionalDate(rawBody, "endDate", "Ngày kết thúc", fieldErrors);
        String locationAddress = parseOptionalText(rawBody, "locationAddress", "Địa chỉ bổ sung", fieldErrors);
        String reason = parseOptionalText(rawBody, "reason", "Lý do", fieldErrors);

        boolean dateRangeError = false;
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            fieldErrors.put("endDate", "Ngày kết thúc không được trước ngày bắt đầu.");
            dateRangeError = true;
        }

        if (!fieldErrors.isEmpty()) {
            String message = dateRangeError && fieldErrors.size() == 1
                ? "Khoảng thời gian đăng ký chưa hợp lệ."
                : "Dữ liệu đăng ký tạm trú/tạm vắng chưa hợp lệ.";
            throw ApiException.validation(message, fieldErrors);
        }

        BlueMoonUserPrincipal actor = requireAuthenticatedActor();

        // Khóa theo thứ tự cố định: cư dân -> hộ gia đình để tránh deadlock và ngăn tạo chồng lấn đồng thời.
        Resident resident = residentRepository.findByIdForUpdate(residentId)
            .orElseThrow(() -> ApiException.badRequest("INVALID_RESIDENT_REFERENCE", "Cư dân tham chiếu không tồn tại."));

        Household household = householdRepository.findByIdForUpdate(householdId)
            .orElseThrow(() -> ApiException.badRequest("INVALID_HOUSEHOLD_REFERENCE", "Hộ gia đình tham chiếu không tồn tại."));

        String apartmentCode = resolveApartmentCode(household.getApartmentId());

        if (recordType == TemporaryRecordType.TAM_VANG) {
            validateAbsenceResidenceContext(resident.getId(), household.getId(), startDate, endDate);
        }

        validateNoOverlap(resident.getId(), household.getId(), recordType, startDate, endDate, NO_EXCLUDE_ID);

        TemporaryResidence entity = new TemporaryResidence();
        entity.setResidentId(resident.getId());
        entity.setHouseholdId(household.getId());
        entity.setRecordType(recordType);
        entity.setStartDate(startDate);
        entity.setEndDate(endDate);
        entity.setLocationAddress(locationAddress);
        entity.setReason(reason);
        entity.setRecordedByUserId(actor.getUserId());
        entity.setVersion(0L);

        TemporaryResidence saved = temporaryResidenceRepository.saveAndFlush(entity);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("residentId", resident.getId());
        details.put("residentCode", resident.getResidentCode());
        details.put("householdId", household.getId());
        details.put("householdCode", household.getHouseholdCode());
        details.put("apartmentCode", apartmentCode);
        details.put("recordType", recordType.getApiValue());
        details.put("startDate", startDate.toString());
        details.put("endDate", endDate != null ? endDate.toString() : null);
        details.put("locationAddress", locationAddress);
        details.put("reason", reason);
        details.put("version", saved.getVersion());

        String label = recordType == TemporaryRecordType.TAM_TRU ? "tạm trú" : "tạm vắng";
        auditLogService.record(
            "TEMPORARY_RESIDENCE_CREATE",
            "TEMPORARY_RESIDENCE",
            String.valueOf(saved.getId()),
            "Tạo đăng ký " + label + " cho cư dân " + resident.getResidentCode() + " tại hộ " + household.getHouseholdCode(),
            details
        );

        return new TemporaryResidenceResponse(
            saved.getId(),
            resident.getId(),
            resident.getResidentCode(),
            resident.getFullName(),
            household.getId(),
            household.getHouseholdCode(),
            apartmentCode,
            recordType.getApiValue(),
            saved.getStartDate().toString(),
            saved.getEndDate() != null ? saved.getEndDate().toString() : null,
            saved.getLocationAddress(),
            saved.getReason(),
            saved.getVersion()
        );
    }

    @Transactional(readOnly = true)
    public TemporaryResidenceResponse getDetail(Long registrationId) {
        if (registrationId == null || registrationId <= 0) {
            throw ApiException.validation(
                "ID đăng ký không hợp lệ.",
                Map.of("registrationId", "ID đăng ký phải là số nguyên lớn hơn 0.")
            );
        }

        TemporaryResidenceView view = temporaryResidenceRepository.findDetailViewById(registrationId)
            .orElseThrow(() -> ApiException.notFound(
                "TEMPORARY_REGISTRATION_NOT_FOUND",
                "Không tìm thấy đăng ký tạm trú/tạm vắng."
            ));

        return view.toResponse();
    }

    @Transactional(readOnly = true)
    public TemporaryResidenceListResponse list(
        Long residentId,
        Long householdId,
        String rawRecordType,
        String rawFromDate,
        String rawToDate,
        Integer page,
        Integer size
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        if (residentId != null && residentId <= 0) {
            fieldErrors.put("residentId", "ID cư dân phải là số nguyên lớn hơn 0.");
        }
        if (householdId != null && householdId <= 0) {
            fieldErrors.put("householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.");
        }

        TemporaryRecordType recordType = null;
        if (rawRecordType != null && !rawRecordType.isBlank()) {
            recordType = TemporaryRecordType.fromApiValue(rawRecordType).orElse(null);
            if (recordType == null) {
                fieldErrors.put("recordType", "Loại đăng ký phải là TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE.");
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
            fieldErrors.put("size", "Kích thước trang phải từ 1 đến 100.");
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Tham số tra cứu đăng ký tạm trú/tạm vắng chưa hợp lệ.", fieldErrors);
        }

        Page<TemporaryResidenceView> resultPage = temporaryResidenceRepository.search(
            residentId,
            householdId,
            recordType,
            fromDate,
            toDate,
            PageRequest.of(effectivePage, effectiveSize)
        );

        List<TemporaryResidenceResponse> items = resultPage.getContent().stream()
            .map(TemporaryResidenceView::toResponse)
            .toList();

        return new TemporaryResidenceListResponse(
            items,
            resultPage.getNumber(),
            resultPage.getSize(),
            resultPage.getTotalElements(),
            resultPage.getTotalPages()
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TemporaryResidenceResponse update(Long registrationId, Map<String, Object> rawBody) {
        if (registrationId == null || registrationId <= 0) {
            throw ApiException.validation(
                "ID đăng ký không hợp lệ.",
                Map.of("registrationId", "ID đăng ký phải là số nguyên lớn hơn 0.")
            );
        }
        if (rawBody == null) {
            throw ApiException.validation("Dữ liệu cập nhật đăng ký không được để trống.", Map.of());
        }

        requireAuthenticatedActor();

        TemporaryResidence existing = temporaryResidenceRepository.findById(registrationId)
            .orElseThrow(() -> ApiException.notFound(
                "TEMPORARY_REGISTRATION_NOT_FOUND",
                "Không tìm thấy đăng ký tạm trú/tạm vắng."
            ));

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if (!UPDATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường này không được phép cập nhật.");
            }
        }

        if (!rawBody.containsKey("endDate")) {
            fieldErrors.put("endDate", "Trường endDate là bắt buộc khi cập nhật (dùng null nếu bỏ trống).");
        }
        if (!rawBody.containsKey("locationAddress")) {
            fieldErrors.put("locationAddress", "Trường locationAddress là bắt buộc khi cập nhật (dùng null nếu bỏ trống).");
        }
        if (!rawBody.containsKey("reason")) {
            fieldErrors.put("reason", "Trường reason là bắt buộc khi cập nhật (dùng null nếu bỏ trống).");
        }

        Long expectedVersion = parseRequiredNonNegativeLong(
            rawBody, "version", "Phiên bản cập nhật là bắt buộc và phải là số nguyên không âm.", fieldErrors
        );

        LocalDate endDate = rawBody.containsKey("endDate")
            ? parseOptionalDate(rawBody, "endDate", "Ngày kết thúc", fieldErrors)
            : null;
        String locationAddress = rawBody.containsKey("locationAddress")
            ? parseOptionalText(rawBody, "locationAddress", "Địa chỉ bổ sung", fieldErrors)
            : null;
        String reason = rawBody.containsKey("reason")
            ? parseOptionalText(rawBody, "reason", "Lý do", fieldErrors)
            : null;

        boolean dateRangeError = false;
        if (endDate != null && endDate.isBefore(existing.getStartDate())) {
            fieldErrors.put("endDate", "Ngày kết thúc không được trước ngày bắt đầu.");
            dateRangeError = true;
        }

        if (!fieldErrors.isEmpty()) {
            String message = dateRangeError && fieldErrors.size() == 1
                ? "Khoảng thời gian đăng ký chưa hợp lệ."
                : "Dữ liệu cập nhật đăng ký chưa hợp lệ.";
            throw ApiException.validation(message, fieldErrors);
        }

        // Khóa theo thứ tự cố định: cư dân -> hộ gia đình để đồng bộ với tạo mới và chuyển đi.
        Resident resident = residentRepository.findByIdForUpdate(existing.getResidentId())
            .orElseThrow(() -> ApiException.notFound(
                "TEMPORARY_REGISTRATION_NOT_FOUND",
                "Không tìm thấy cư dân gắn với đăng ký."
            ));

        Household household = householdRepository.findByIdForUpdate(existing.getHouseholdId())
            .orElseThrow(() -> ApiException.notFound(
                "TEMPORARY_REGISTRATION_NOT_FOUND",
                "Không tìm thấy hộ gia đình gắn với đăng ký."
            ));

        String apartmentCode = resolveApartmentCode(household.getApartmentId());

        // Làm mới bản ghi từ DB sau khi giữ khóa để đọc đúng phiên bản và giá trị trước mới nhất.
        entityManager.refresh(existing);

        if (!Objects.equals(existing.getVersion(), expectedVersion)) {
            throw concurrentModificationError();
        }

        if (existing.getRecordType() == TemporaryRecordType.TAM_VANG) {
            validateAbsenceResidenceContext(resident.getId(), household.getId(), existing.getStartDate(), endDate);
        }

        validateNoOverlap(
            resident.getId(),
            household.getId(),
            existing.getRecordType(),
            existing.getStartDate(),
            endDate,
            existing.getId()
        );

        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("endDate", existing.getEndDate() != null ? existing.getEndDate().toString() : null);
        beforeState.put("locationAddress", existing.getLocationAddress());
        beforeState.put("reason", existing.getReason());
        beforeState.put("version", existing.getVersion());

        TemporaryRecordType recordType = existing.getRecordType();
        LocalDate startDate = existing.getStartDate();
        Long id = existing.getId();

        // Cập nhật nguyên tử theo điều kiện version tại DB để không thể ghi đè phiên bản cũ.
        int updatedRows = temporaryResidenceRepository.updateEditableFieldsAtomic(
            id,
            expectedVersion,
            endDate,
            locationAddress,
            reason
        );
        if (updatedRows != 1) {
            throw concurrentModificationError();
        }

        long newVersion = expectedVersion + 1;

        Map<String, Object> afterState = new LinkedHashMap<>();
        afterState.put("endDate", endDate != null ? endDate.toString() : null);
        afterState.put("locationAddress", locationAddress);
        afterState.put("reason", reason);
        afterState.put("version", newVersion);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("residentId", resident.getId());
        details.put("residentCode", resident.getResidentCode());
        details.put("householdId", household.getId());
        details.put("householdCode", household.getHouseholdCode());
        details.put("apartmentCode", apartmentCode);
        details.put("recordType", recordType.getApiValue());
        details.put("startDate", startDate.toString());
        details.put("before", beforeState);
        details.put("after", afterState);

        String label = recordType == TemporaryRecordType.TAM_TRU ? "tạm trú" : "tạm vắng";
        auditLogService.record(
            "TEMPORARY_RESIDENCE_UPDATE",
            "TEMPORARY_RESIDENCE",
            String.valueOf(id),
            "Cập nhật đăng ký " + label + " cho cư dân " + resident.getResidentCode() + " tại hộ " + household.getHouseholdCode(),
            details
        );

        return new TemporaryResidenceResponse(
            id,
            resident.getId(),
            resident.getResidentCode(),
            resident.getFullName(),
            household.getId(),
            household.getHouseholdCode(),
            apartmentCode,
            recordType.getApiValue(),
            startDate.toString(),
            endDate != null ? endDate.toString() : null,
            locationAddress,
            reason,
            newVersion
        );
    }

    private void validateAbsenceResidenceContext(
        Long residentId,
        Long householdId,
        LocalDate startDate,
        LocalDate endDate
    ) {
        boolean valid = endDate == null
            ? residenceHistoryRepository.existsOpenResidencePeriodForAbsence(residentId, householdId, startDate)
            : residenceHistoryRepository.existsCoveringResidencePeriodForClosedAbsence(
                residentId, householdId, startDate, endDate
            );
        if (!valid) {
            throw ApiException.conflict(
                "RESIDENCE_CONTEXT_CONFLICT",
                "Khoảng thời gian tạm vắng không phù hợp với giai đoạn cư trú của cư dân tại hộ đã chọn."
            );
        }
    }

    private void validateNoOverlap(
        Long residentId,
        Long householdId,
        TemporaryRecordType recordType,
        LocalDate startDate,
        LocalDate endDate,
        Long excludeId
    ) {
        boolean overlapping = endDate == null
            ? temporaryResidenceRepository.existsOverlappingOpenRegistration(
                residentId, householdId, recordType, startDate, excludeId
            )
            : temporaryResidenceRepository.existsOverlappingClosedRegistration(
                residentId, householdId, recordType, startDate, endDate, excludeId
            );
        if (overlapping) {
            throw ApiException.conflict(
                "TEMPORARY_REGISTRATION_OVERLAP",
                "Khoảng thời gian đăng ký bị chồng lấn với một đăng ký cùng loại đã tồn tại của cư dân tại hộ này."
            );
        }
    }

    private String resolveApartmentCode(Long apartmentId) {
        return apartmentRepository.findById(apartmentId)
            .map(Apartment::getApartmentCode)
            .orElse(null);
    }

    private ApiException concurrentModificationError() {
        return ApiException.conflict(
            "CONCURRENT_MODIFICATION",
            "Đăng ký đã được người khác cập nhật. Vui lòng tải lại dữ liệu trước khi tiếp tục."
        );
    }

    private Long parseRequiredPositiveLong(
        Map<String, Object> body,
        String field,
        String errorMessage,
        Map<String, String> fieldErrors
    ) {
        Long value = extractIntegralLong(body.get(field));
        if (value == null || value <= 0) {
            fieldErrors.put(field, errorMessage);
            return null;
        }
        return value;
    }

    private Long parseRequiredNonNegativeLong(
        Map<String, Object> body,
        String field,
        String errorMessage,
        Map<String, String> fieldErrors
    ) {
        Long value = extractIntegralLong(body.get(field));
        if (value == null || value < 0) {
            fieldErrors.put(field, errorMessage);
            return null;
        }
        return value;
    }

    private Long extractIntegralLong(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Integer i) {
            return i.longValue();
        }
        if (raw instanceof Long l) {
            return l;
        }
        if (raw instanceof Short s) {
            return s.longValue();
        }
        if (raw instanceof Byte b) {
            return b.longValue();
        }
        if (raw instanceof BigInteger bi) {
            try {
                return bi.longValueExact();
            } catch (ArithmeticException ex) {
                return null;
            }
        }
        return null;
    }

    private TemporaryRecordType parseRequiredRecordType(
        Map<String, Object> body,
        Map<String, String> fieldErrors
    ) {
        Object raw = body.get("recordType");
        if (raw == null) {
            fieldErrors.put("recordType", "Loại đăng ký không được để trống.");
            return null;
        }
        if (!(raw instanceof String str) || str.isBlank()) {
            fieldErrors.put("recordType", "Loại đăng ký phải là TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE.");
            return null;
        }
        return TemporaryRecordType.fromApiValue(str).orElseGet(() -> {
            fieldErrors.put("recordType", "Loại đăng ký phải là TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE.");
            return null;
        });
    }

    private LocalDate parseRequiredDate(
        Map<String, Object> body,
        String field,
        String label,
        Map<String, String> fieldErrors
    ) {
        Object raw = body.get(field);
        if (raw == null) {
            fieldErrors.put(field, label + " không được để trống.");
            return null;
        }
        if (!(raw instanceof String str) || str.isBlank()) {
            fieldErrors.put(field, label + " phải đúng định dạng YYYY-MM-DD.");
            return null;
        }
        return parseStrictDate(str, field, label, fieldErrors);
    }

    private LocalDate parseOptionalDate(
        Map<String, Object> body,
        String field,
        String label,
        Map<String, String> fieldErrors
    ) {
        Object raw = body.get(field);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof String str)) {
            fieldErrors.put(field, label + " phải đúng định dạng YYYY-MM-DD.");
            return null;
        }
        if (str.isBlank()) {
            return null;
        }
        return parseStrictDate(str, field, label, fieldErrors);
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
        return parseStrictDate(raw, field, label, fieldErrors);
    }

    private LocalDate parseStrictDate(
        String raw,
        String field,
        String label,
        Map<String, String> fieldErrors
    ) {
        try {
            return LocalDate.parse(raw.trim(), STRICT_DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            fieldErrors.put(field, label + " phải đúng định dạng YYYY-MM-DD.");
            return null;
        }
    }

    private String parseOptionalText(
        Map<String, Object> body,
        String field,
        String label,
        Map<String, String> fieldErrors
    ) {
        Object raw = body.get(field);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof String str)) {
            fieldErrors.put(field, label + " phải là chuỗi ký tự.");
            return null;
        }
        String trimmed = str.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_TEXT_LENGTH) {
            fieldErrors.put(field, label + " không được vượt quá 255 ký tự.");
            return null;
        }
        return trimmed;
    }

    private BlueMoonUserPrincipal requireAuthenticatedActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
            || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof BlueMoonUserPrincipal principal)) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }
        return principal;
    }
}
