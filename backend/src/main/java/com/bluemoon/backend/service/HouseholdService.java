package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreateHouseholdRequest;
import com.bluemoon.backend.dto.HouseholdDetailResponse;
import com.bluemoon.backend.dto.HouseholdResponse;
import com.bluemoon.backend.dto.PageResponse;
import com.bluemoon.backend.dto.UpdateHouseholdRequest;
import com.bluemoon.backend.entity.Apartment;
import com.bluemoon.backend.entity.Household;
import com.bluemoon.backend.entity.HouseholdStatus;
import com.bluemoon.backend.entity.RelationshipToHead;
import com.bluemoon.backend.entity.ResidenceHistory;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.ApartmentRepository;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ResidenceHistoryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HouseholdService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{8,20}$");
    private static final Set<String> CREATE_ALLOWED_FIELDS = Set.of(
        "householdCode",
        "apartmentCode",
        "contactPhone",
        "area"
    );
    private static final Set<String> UPDATE_ALLOWED_FIELDS = Set.of(
        "apartmentCode",
        "contactPhone",
        "area"
    );

    private final HouseholdRepository householdRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidenceHistoryRepository residenceHistoryRepository;
    private final AuditLogService auditLogService;

    public HouseholdService(
        HouseholdRepository householdRepository,
        ApartmentRepository apartmentRepository,
        ResidenceHistoryRepository residenceHistoryRepository,
        AuditLogService auditLogService
    ) {
        this.householdRepository = householdRepository;
        this.apartmentRepository = apartmentRepository;
        this.residenceHistoryRepository = residenceHistoryRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PageResponse<HouseholdResponse> listHouseholds(
        String keyword,
        String apartmentCode,
        String statusParam,
        int page,
        int size
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        if (page < 0) {
            fieldErrors.put("page", "Chỉ số trang phải lớn hơn hoặc bằng 0.");
        }
        if (size < 1 || size > 100) {
            fieldErrors.put("size", "Số bản ghi mỗi trang phải từ 1 đến 100.");
        }

        HouseholdStatus parsedStatus = null;
        if (statusParam != null && !statusParam.trim().isEmpty()) {
            String normalizedStatus = statusParam.trim().toUpperCase(Locale.ROOT);
            try {
                parsedStatus = HouseholdStatus.valueOf(normalizedStatus);
            } catch (IllegalArgumentException ex) {
                fieldErrors.put("status", "Trạng thái hộ chỉ chấp nhận DANG_HOAT_DONG hoặc NGUNG_HOAT_DONG.");
            }
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.", fieldErrors);
        }

        String normalizedKeyword = normalizeOptional(keyword);
        String normalizedApartmentCode = normalizeOptional(apartmentCode);

        Page<HouseholdResponse> result = householdRepository.searchHouseholds(
            normalizedKeyword,
            normalizedApartmentCode,
            parsedStatus,
            LocalDate.now(),
            PageRequest.of(page, size)
        );
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public HouseholdDetailResponse getHouseholdDetail(Long householdId) {
        if (householdId == null || householdId <= 0) {
            throw ApiException.validation(
                "Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.",
                Map.of("householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.")
            );
        }

        Household household = householdRepository.findWithApartmentById(householdId)
            .orElseThrow(() -> ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Không tìm thấy hồ sơ hộ gia đình."));

        List<ResidenceHistory> currentMembers = residenceHistoryRepository.findCurrentMembersByHouseholdId(
            householdId,
            LocalDate.now()
        );

        String headName = currentMembers.stream()
            .filter(rh -> rh.getRelationshipToHead() == RelationshipToHead.CHU_HO)
            .map(rh -> rh.getResident().getFullName())
            .findFirst()
            .orElse(null);

        List<HouseholdDetailResponse.MemberItem> memberItems = currentMembers.stream()
            .map(rh -> new HouseholdDetailResponse.MemberItem(
                rh.getResident().getId(),
                rh.getResident().getResidentCode(),
                rh.getResident().getFullName(),
                rh.getRelationshipToHead().name()
            ))
            .toList();

        return new HouseholdDetailResponse(
            household.getId(),
            household.getHouseholdCode(),
            household.getApartment().getApartmentCode(),
            headName,
            household.getContactPhone(),
            household.getApartment().getArea(),
            household.getStatus().name(),
            memberItems
        );
    }

    @Transactional
    public HouseholdResponse createHousehold(Map<String, Object> rawBody) {
        CreateHouseholdRequest req = parseCreateRequest(rawBody);

        if (householdRepository.existsByHouseholdCode(req.householdCode())) {
            throw ApiException.conflict(
                "HOUSEHOLD_CODE_ALREADY_EXISTS",
                "Mã hộ đã được sử dụng.",
                Map.of("householdCode", "Vui lòng nhập mã hộ khác.")
            );
        }

        Apartment apartment = apartmentRepository.findByApartmentCodeForUpdate(req.apartmentCode())
            .orElse(null);

        if (apartment != null) {
            boolean hasActiveHousehold = householdRepository.existsByApartment_IdAndStatus(
                apartment.getId(),
                HouseholdStatus.DANG_HOAT_DONG
            );
            if (hasActiveHousehold) {
                throw ApiException.conflict(
                    "HOUSEHOLD_UPDATE_CONFLICT",
                    "Căn hộ này đang có một hộ gia đình hoạt động.",
                    Map.of("apartmentCode", "Mỗi căn hộ chỉ được có tối đa một hộ đang hoạt động.")
                );
            }
            apartment.setArea(req.area());
            apartment = apartmentRepository.saveAndFlush(apartment);
        } else {
            Apartment newApartment = new Apartment();
            newApartment.setApartmentCode(req.apartmentCode());
            newApartment.setArea(req.area());
            apartment = apartmentRepository.saveAndFlush(newApartment);
        }

        Household household = new Household();
        household.setHouseholdCode(req.householdCode());
        household.setApartment(apartment);
        household.setContactPhone(req.contactPhone());
        household.setStatus(HouseholdStatus.DANG_HOAT_DONG);

        Household saved;
        try {
            saved = householdRepository.saveAndFlush(household);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict(
                "HOUSEHOLD_CODE_ALREADY_EXISTS",
                "Mã hộ hoặc căn hộ hoạt động đã bị trùng.",
                Map.of("householdCode", "Vui lòng kiểm tra lại mã hộ và mã căn hộ.")
            );
        }

        Map<String, Object> auditDetails = new LinkedHashMap<>();
        auditDetails.put("householdCode", saved.getHouseholdCode());
        auditDetails.put("apartmentCode", apartment.getApartmentCode());
        auditDetails.put("contactPhone", saved.getContactPhone());
        auditDetails.put("area", apartment.getArea());
        auditDetails.put("status", saved.getStatus().name());

        auditLogService.record(
            "CREATE_HOUSEHOLD",
            "HOUSEHOLD",
            String.valueOf(saved.getId()),
            "Tạo hồ sơ hộ gia đình: " + saved.getHouseholdCode(),
            auditDetails
        );

        return new HouseholdResponse(
            saved.getId(),
            saved.getHouseholdCode(),
            apartment.getApartmentCode(),
            null,
            saved.getContactPhone(),
            apartment.getArea(),
            saved.getStatus()
        );
    }

    @Transactional
    public HouseholdResponse updateHousehold(Long householdId, Map<String, Object> rawBody) {
        if (householdId == null || householdId <= 0) {
            throw ApiException.validation(
                "Vui lòng kiểm tra thông tin hồ sơ hộ.",
                Map.of("householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.")
            );
        }

        UpdateHouseholdRequest req = parseUpdateRequest(rawBody);

        Household household = householdRepository.findWithApartmentByIdForUpdate(householdId)
            .orElseThrow(() -> ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Không tìm thấy hồ sơ hộ gia đình."));

        Apartment apartment = household.getApartment();
        if (!apartment.getApartmentCode().equals(req.apartmentCode())) {
            throw ApiException.conflict(
                "HOUSEHOLD_UPDATE_CONFLICT",
                "Không được đổi căn hộ của hồ sơ hộ đã lập.",
                Map.of("apartmentCode", "Hồ sơ hộ đang gắn cố định với căn hộ " + apartment.getApartmentCode() + ".")
            );
        }

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("apartmentCode", apartment.getApartmentCode());
        before.put("contactPhone", household.getContactPhone());
        before.put("area", apartment.getArea());

        household.setContactPhone(req.contactPhone());
        apartment.setArea(req.area());

        try {
            apartmentRepository.saveAndFlush(apartment);
            householdRepository.saveAndFlush(household);
        } catch (DataAccessException ex) {
            throw ApiException.conflict(
                "HOUSEHOLD_UPDATE_CONFLICT",
                "Không thể cập nhật hồ sơ hộ do xung đột ràng buộc dữ liệu.",
                Map.of()
            );
        }

        String headName = residenceHistoryRepository.findCurrentMembersByHouseholdId(householdId, LocalDate.now())
            .stream()
            .filter(rh -> rh.getRelationshipToHead() == RelationshipToHead.CHU_HO)
            .map(rh -> rh.getResident().getFullName())
            .findFirst()
            .orElse(null);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("apartmentCode", apartment.getApartmentCode());
        after.put("contactPhone", household.getContactPhone());
        after.put("area", apartment.getArea());

        Map<String, Object> auditDetails = new LinkedHashMap<>();
        auditDetails.put("householdCode", household.getHouseholdCode());
        auditDetails.put("before", before);
        auditDetails.put("after", after);

        auditLogService.record(
            "UPDATE_HOUSEHOLD",
            "HOUSEHOLD",
            String.valueOf(household.getId()),
            "Cập nhật hồ sơ hộ gia đình: " + household.getHouseholdCode(),
            auditDetails
        );

        return new HouseholdResponse(
            household.getId(),
            household.getHouseholdCode(),
            apartment.getApartmentCode(),
            headName,
            household.getContactPhone(),
            apartment.getArea(),
            household.getStatus()
        );
    }

    private CreateHouseholdRequest parseCreateRequest(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", Map.of("body", "Dữ liệu gửi lên không được để trống."));
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if (!CREATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường '" + key + "' không nằm trong hợp đồng tạo hồ sơ hộ.");
            }
        }

        String householdCode = readRequiredText(rawBody, "householdCode", 30, "Mã hộ", fieldErrors);
        String apartmentCode = readRequiredText(rawBody, "apartmentCode", 30, "Mã căn hộ", fieldErrors);
        String contactPhone = readRequiredPhone(rawBody, "contactPhone", fieldErrors);
        BigDecimal area = readRequiredPositiveArea(rawBody, "area", fieldErrors);

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", fieldErrors);
        }

        return new CreateHouseholdRequest(householdCode, apartmentCode, contactPhone, area);
    }

    private UpdateHouseholdRequest parseUpdateRequest(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", Map.of("body", "Dữ liệu gửi lên không được để trống."));
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if ("householdCode".equals(key)) {
                fieldErrors.put("householdCode", "Không được phép thay đổi mã hộ gia đình.");
            } else if ("id".equals(key)) {
                fieldErrors.put("id", "Không được phép thay đổi ID nội bộ của hộ gia đình.");
            } else if (!UPDATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường '" + key + "' không được phép cập nhật.");
            }
        }

        String apartmentCode = readRequiredText(rawBody, "apartmentCode", 30, "Mã căn hộ", fieldErrors);
        String contactPhone = readRequiredPhone(rawBody, "contactPhone", fieldErrors);
        BigDecimal area = readRequiredPositiveArea(rawBody, "area", fieldErrors);

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", fieldErrors);
        }

        return new UpdateHouseholdRequest(apartmentCode, contactPhone, area);
    }

    private String readRequiredText(
        Map<String, Object> rawBody,
        String field,
        int maxLength,
        String label,
        Map<String, String> fieldErrors
    ) {
        Object val = rawBody.get(field);
        if (val == null) {
            fieldErrors.put(field, label + " không được để trống.");
            return null;
        }
        if (!(val instanceof String strVal)) {
            fieldErrors.put(field, label + " phải là chuỗi ký tự.");
            return null;
        }
        String trimmed = strVal.trim();
        if (trimmed.isEmpty()) {
            fieldErrors.put(field, label + " không được để trống.");
            return null;
        }
        if (trimmed.length() > maxLength) {
            fieldErrors.put(field, label + " không được vượt quá " + maxLength + " ký tự.");
            return null;
        }
        return trimmed;
    }

    private String readRequiredPhone(
        Map<String, Object> rawBody,
        String field,
        Map<String, String> fieldErrors
    ) {
        String phone = readRequiredText(rawBody, field, 20, "Số điện thoại liên hệ", fieldErrors);
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            fieldErrors.put(field, "Số điện thoại liên hệ không đúng định dạng (8–20 ký tự số).");
            return null;
        }
        return phone;
    }

    private BigDecimal readRequiredPositiveArea(
        Map<String, Object> rawBody,
        String field,
        Map<String, String> fieldErrors
    ) {
        Object val = rawBody.get(field);
        if (val == null) {
            fieldErrors.put(field, "Diện tích không được để trống.");
            return null;
        }
        if (!(val instanceof Number)) {
            fieldErrors.put(field, "Diện tích phải là số hợp lệ.");
            return null;
        }
        BigDecimal bd;
        try {
            bd = new BigDecimal(val.toString());
        } catch (NumberFormatException ex) {
            fieldErrors.put(field, "Diện tích phải là số hợp lệ.");
            return null;
        }
        if (bd.compareTo(BigDecimal.ZERO) <= 0) {
            fieldErrors.put(field, "Diện tích phải lớn hơn 0 m².");
            return null;
        }
        if (bd.scale() > 2 || (bd.precision() - bd.scale()) > 7) {
            fieldErrors.put(field, "Diện tích tối đa 7 chữ số phần nguyên và 2 chữ số thập phân.");
            return null;
        }
        return bd;
    }

    private String normalizeOptional(String input) {
        if (input == null) {
            return null;
        }
        String trimmed = input.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}